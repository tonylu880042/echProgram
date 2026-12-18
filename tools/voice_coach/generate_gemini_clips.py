#!/usr/bin/env python3
"""Audition and generate Echelon voice-coach clips via Gemini 3.8 Flash TTS.

Reads GEMINI_API_KEY strictly from the environment (never logs or persists it),
calls the official Gemini Interactions API (`gemini-3.8-flash-tts`), canonicalizes
outputs to 24 kHz mono PCM16 WAV, calibrates loudness (-13.0 LUFS / <= -1.0 dBTP),
and exports compact AAC-LC M4A clips for Android 8/9+ assets.

Examples:
  1. Audition 4 energetic male coach voices:
       GEMINI_API_KEY="..." python3 tools/voice_coach/generate_gemini_clips.py --audition
  2. Record the full 22-program Fenrir voice pack and install into Android assets:
       GEMINI_API_KEY="..." python3 tools/voice_coach/generate_gemini_clips.py --pack full --voice Fenrir --install-android
  3. Re-record only specific clips:
       GEMINI_API_KEY="..." python3 tools/voice_coach/generate_gemini_clips.py --pack full --voice Fenrir --only common_paused --force --install-android
"""

from __future__ import annotations

import argparse
import base64
from concurrent.futures import ThreadPoolExecutor, as_completed
import http.client
import json
import os
from pathlib import Path
import random
import re
import shutil
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
from typing import Any

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))

import audio_calibration  # noqa: E402
import clip_catalog  # noqa: E402

ORIGINALS_DIR = HERE / "originals"
MANIFEST_PATH = ORIGINALS_DIR / "manifest.json"
CALIBRATED_WAV_DIR = HERE / "calibrated" / "wav"
CALIBRATED_M4A_DIR = HERE / "calibrated" / "m4a"
ANDROID_VOICE_ASSETS_DIR = ROOT / "app/src/main/assets/voice_fenrir"
AUDITION_OUT_DIR = Path("/tmp/echelon-gemini-audition")

GEMINI_INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
GEMINI_VOICES_URL = "https://generativelanguage.googleapis.com/v1beta/voices"


def build_tts_payload(
    *,
    text: str,
    model: str,
    voice: str,
    style: str,
    sample_rate: int = audio_calibration.REQUIRED_SAMPLE_RATE,
) -> dict[str, Any]:
    return {
        "model": model,
        "input": [
            {
                "type": "user_input",
                "content": [
                    {
                        "type": "text",
                        "text": text,
                        "annotations": [
                            {
                                "type": "speech_metadata",
                                "style": style,
                            }
                        ],
                    }
                ],
            }
        ],
        "response_format": {
            "type": "audio",
            "mime_type": "audio/wav",
            "sample_rate": sample_rate,
        },
        "generation_config": {
            "speech_config": [{"voice": voice}],
        },
    }


def extract_audio_bytes(body: dict[str, Any]) -> bytes:
    audio_b64: str | None = None
    for step in body.get("steps", []):
        if step.get("type") != "model_output":
            continue
        for block in step.get("content", []):
            if block.get("type") == "audio" and block.get("data"):
                audio_b64 = block["data"]
    if not audio_b64 and isinstance(body.get("output_audio"), dict):
        audio_b64 = body["output_audio"].get("data")
    if not audio_b64:
        raise RuntimeError(
            f"Gemini TTS response did not contain audio data: {json.dumps(body)[:300]}"
        )
    return base64.b64decode(audio_b64)


class RateLimiter:
    """Thread-safe RPM pacer with shared cooldown when any worker receives HTTP 429."""

    def __init__(self, rpm: float) -> None:
        self._interval = 60.0 / rpm if rpm > 0 else 0.0
        self._lock = threading.Lock()
        self._next_allowed = 0.0

    def acquire(self) -> None:
        if self._interval <= 0:
            return
        while True:
            with self._lock:
                now = time.monotonic()
                if now >= self._next_allowed:
                    self._next_allowed = now + self._interval
                    return
                wait_s = self._next_allowed - now
            time.sleep(wait_s)

    def backoff(self, seconds: float) -> None:
        with self._lock:
            target = time.monotonic() + max(0.0, seconds)
            if target > self._next_allowed:
                self._next_allowed = target


def _retry_after_seconds(headers: Any) -> float | None:
    if not headers:
        return None
    raw = headers.get("Retry-After")
    if not raw:
        return None
    try:
        return max(1.0, float(raw.strip()))
    except ValueError:
        return None


MAX_WAIT_SECONDS = 120.0
BATCH_SEPARATOR = " <long pause> <long pause> "


class DailyQuotaExceededError(RuntimeError):
    """Raised immediately when Gemini API returns a long Retry-After (daily RPD quota)."""

    def __init__(self, retry_after_seconds: float, detail: str = "") -> None:
        self.retry_after_seconds = retry_after_seconds
        hours = retry_after_seconds / 3600.0
        super().__init__(
            f"Daily Gemini TTS quota (RPD) exhausted (Retry-After: {retry_after_seconds:.0f}s ≈ {hours:.1f}h). "
            f"{detail}".strip()
        )


def _post_json(
    url: str,
    api_key: str,
    payload: dict[str, Any],
    *,
    rate_limiter: RateLimiter | None = None,
) -> dict[str, Any]:
    raw_payload = json.dumps(payload).encode("utf-8")
    request = urllib.request.Request(
        url,
        data=raw_payload,
        method="POST",
        headers={
            "x-goog-api-key": api_key,
            "Content-Type": "application/json",
            "Connection": "close",
        },
    )
    backoff_schedule = (10, 20, 35, 60, 65, 65, 65)
    last_error: Exception | None = None
    max_attempts = len(backoff_schedule) + 1
    for attempt in range(1, max_attempts + 1):
        if rate_limiter is not None:
            rate_limiter.acquire()
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                return json.loads(response.read().decode("utf-8"))
        except urllib.error.HTTPError as error:
            detail = error.read().decode("utf-8", errors="replace").strip()
            if error.code == 429:
                retry_after = _retry_after_seconds(error.headers)
                if retry_after is not None and retry_after > MAX_WAIT_SECONDS:
                    raise DailyQuotaExceededError(retry_after, detail[:250]) from error
            if error.code in (429, 500, 502, 503, 504) and attempt < max_attempts:
                retry_after = _retry_after_seconds(error.headers)
                wait_s = retry_after if retry_after is not None else backoff_schedule[attempt - 1]
                wait_s += random.uniform(0.5, 2.0)
                if rate_limiter is not None and error.code == 429:
                    rate_limiter.backoff(wait_s)
                print(
                    f"  [retry {attempt}/{max_attempts - 1}] HTTP {error.code}, waiting {wait_s:.1f}s...",
                    file=sys.stderr,
                )
                time.sleep(wait_s)
                continue
            raise RuntimeError(
                f"Gemini API request failed (HTTP {error.code}): {detail[:400]}"
            ) from error
        except (
            http.client.RemoteDisconnected,
            http.client.HTTPException,
            urllib.error.URLError,
            TimeoutError,
            OSError,
        ) as error:
            last_error = error
            if attempt < max_attempts:
                wait_s = min(30, 3 * attempt)
                print(
                    f"  [retry {attempt}/{max_attempts - 1}] {type(error).__name__}: {error}",
                    file=sys.stderr,
                )
                time.sleep(wait_s)
                continue
            raise RuntimeError(
                f"Gemini API request failed after {max_attempts} attempts: {error}"
            ) from error
    raise RuntimeError(f"Gemini API request failed: {last_error}")


def synthesize_wav(
    api_key: str,
    *,
    text: str,
    model: str,
    voice: str,
    style: str,
    rate_limiter: RateLimiter | None = None,
) -> bytes:
    payload = build_tts_payload(text=text, model=model, voice=voice, style=style)
    body = _post_json(GEMINI_INTERACTIONS_URL, api_key, payload, rate_limiter=rate_limiter)
    return extract_audio_bytes(body)


def create_designed_voice(
    api_key: str,
    *,
    model: str,
    display_name: str,
    description: str,
) -> tuple[str, bytes | None]:
    payload = {
        "store": True,
        "voice": {
            "model": model,
            "type": "prompted",
            "display_name": display_name,
            "gender": "male",
            "language_code": "en-US",
            "prompted": {"input": description},
        },
    }
    body = _post_json(GEMINI_VOICES_URL, api_key, payload)
    voice_id = body.get("id")
    if not isinstance(voice_id, str) or not voice_id:
        raise RuntimeError(f"Voice design did not return a voice id: {json.dumps(body)[:300]}")
    sample = body.get("sample_audio")
    preview_bytes = (
        base64.b64decode(sample["data"])
        if isinstance(sample, dict) and sample.get("data")
        else None
    )
    return voice_id, preview_bytes


def canonicalize_wav(raw_wav: Path, destination: Path) -> None:
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise RuntimeError("ffmpeg is required on PATH")
    destination.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            ffmpeg,
            "-hide_banner",
            "-loglevel",
            "error",
            "-y",
            "-i",
            str(raw_wav),
            "-af",
            "silenceremove=start_periods=1:start_silence=0.04:start_threshold=-50dB,"
            "areverse,silenceremove=start_periods=1:start_silence=0.08:start_threshold=-50dB,areverse",
            "-ar",
            str(audio_calibration.REQUIRED_SAMPLE_RATE),
            "-ac",
            str(audio_calibration.REQUIRED_CHANNELS),
            "-c:a",
            audio_calibration.REQUIRED_CODEC,
            str(destination),
        ],
        check=True,
    )


def rebuild_manifest(originals_dir: Path, manifest_path: Path, *, voice: str, model: str) -> None:
    files: list[dict[str, Any]] = []
    for wav_path in sorted(originals_dir.glob("*.wav")):
        probe = audio_calibration.probe_wav(wav_path)
        files.append(
            {
                "file": wav_path.name,
                "sha256": audio_calibration.sha256(wav_path),
                "frames": probe["frames"],
                "sample_rate": probe["sample_rate"],
                "channels": probe["channels"],
                "bytes_per_sample": probe["bits_per_sample"] // 8,
            }
        )

    payload = {
        "version": 1,
        "description": (
            f"Immutable Gemini ({model}, voice={voice}) WAV sources preserved "
            "before offline loudness calibration."
        ),
        "files": files,
    }
    manifest_path.parent.mkdir(parents=True, exist_ok=True)
    manifest_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")


def _run_audition(api_key: str, *, model: str, voices: tuple[str, ...]) -> int:
    AUDITION_OUT_DIR.mkdir(parents=True, exist_ok=True)
    print(f"Auditioning {len(voices)} energetic male coach voices ({model}) into {AUDITION_OUT_DIR}:")
    with tempfile.TemporaryDirectory(prefix="echelon-gemini-aud-") as tmp_dir:
        tmp = Path(tmp_dir)
        for voice in voices:
            voice_dir = AUDITION_OUT_DIR / voice
            voice_dir.mkdir(parents=True, exist_ok=True)
            print(f"\n[{voice}]")
            for sample in clip_catalog.AUDITION_SAMPLES:
                print(f"  [gen] {sample.clip_id} ...")
                raw = tmp / f"raw-{voice}-{sample.clip_id}.wav"
                canon = tmp / f"canon-{voice}-{sample.clip_id}.wav"
                raw.write_bytes(
                    synthesize_wav(api_key, text=sample.text, model=model, voice=voice, style=sample.style)
                )
                canonicalize_wav(raw, canon)
                audio_calibration.normalize_clip(canon, voice_dir / sample.filename)

            stitch_calibrated: list[Path] = []
            for part in clip_catalog.AUDITION_STITCH_PARTS:
                print(f"  [gen] {part.clip_id} ...")
                raw = tmp / f"raw-{voice}-{part.clip_id}.wav"
                canon = tmp / f"canon-{voice}-{part.clip_id}.wav"
                cal = tmp / f"cal-{voice}-{part.clip_id}.wav"
                raw.write_bytes(
                    synthesize_wav(api_key, text=part.text, model=model, voice=voice, style=part.style)
                )
                canonicalize_wav(raw, canon)
                audio_calibration.normalize_clip(canon, cal)
                stitch_calibrated.append(cal)
            audio_calibration.concatenate_wavs(
                stitch_calibrated, voice_dir / "03_stitched_preview.wav", pause_ms=130
            )

    print("\nAudition ready! Listen and compare with afplay:")
    for voice in voices:
        print(f"  # {voice}")
        print(f"  afplay {AUDITION_OUT_DIR}/{voice}/01_start.wav")
        print(f"  afplay {AUDITION_OUT_DIR}/{voice}/02_peak.wav")
        print(f"  afplay {AUDITION_OUT_DIR}/{voice}/03_stitched_preview.wav")
    return 0


def _group_into_batches(
    clips: list[clip_catalog.VoiceClipSpec],
    batch_size: int,
) -> list[list[clip_catalog.VoiceClipSpec]]:
    """Group clips sharing the same style into batches; multi-sentence clips stay single for accuracy."""
    if batch_size <= 1:
        return [[c] for c in clips]
    by_style: dict[str, list[clip_catalog.VoiceClipSpec]] = {}
    batches: list[list[clip_catalog.VoiceClipSpec]] = []
    for clip in clips:
        # Keep multi-sentence clips solo so internal pauses never compete with batch separators.
        # Decimal points like "2.5 miles per hour." are not sentence breaks.
        if re.search(r"[.!?]\s+\S", clip.text.strip()):
            batches.append([clip])
        else:
            by_style.setdefault(clip.style, []).append(clip)
    for group in by_style.values():
        for i in range(0, len(group), batch_size):
            batches.append(group[i : i + batch_size])
    return batches


def _record_batch(
    api_key: str,
    batch: list[clip_catalog.VoiceClipSpec],
    *,
    tmp: Path,
    model: str,
    voice: str,
    rate_limiter: RateLimiter,
) -> list[clip_catalog.VoiceClipSpec]:
    if len(batch) == 1:
        clip = batch[0]
        raw_bytes = synthesize_wav(
            api_key,
            text=clip.text,
            model=model,
            voice=voice,
            style=clip.style,
            rate_limiter=rate_limiter,
        )
        raw_path = tmp / f"raw-{clip.filename}"
        raw_path.write_bytes(raw_bytes)
        canonicalize_wav(raw_path, ORIGINALS_DIR / clip.filename)
        return batch

    joined_text = BATCH_SEPARATOR.join(clip.text for clip in batch)
    raw_bytes = synthesize_wav(
        api_key,
        text=joined_text,
        model=model,
        voice=voice,
        style=batch[0].style,
        rate_limiter=rate_limiter,
    )
    batch_tag = f"{batch[0].clip_id}_n{len(batch)}"
    raw_path = tmp / f"raw-batch-{batch_tag}.wav"
    canon_batch = tmp / f"canon-batch-{batch_tag}.wav"
    raw_path.write_bytes(raw_bytes)
    canonicalize_wav(raw_path, canon_batch)

    split_paths = [tmp / f"split-{clip.filename}" for clip in batch]
    try:
        audio_calibration.split_batched_wav(canon_batch, split_paths)
    except audio_calibration.BatchSplitError as error:
        print(
            f"  [split-fallback] batch {batch_tag} ({error}); splitting into smaller batches...",
            file=sys.stderr,
        )
        mid = len(batch) // 2
        left = _record_batch(
            api_key, batch[:mid], tmp=tmp, model=model, voice=voice, rate_limiter=rate_limiter
        )
        right = _record_batch(
            api_key, batch[mid:], tmp=tmp, model=model, voice=voice, rate_limiter=rate_limiter
        )
        return left + right

    for clip, split_path in zip(batch, split_paths):
        canonicalize_wav(split_path, ORIGINALS_DIR / clip.filename)
    return batch


def _run_pack(
    api_key: str,
    *,
    pack_name: str,
    model: str,
    voice: str,
    force: bool,
    only: list[str] | None,
    workers: int,
    rpm: float,
    batch_size: int,
    install_android: bool,
) -> int:
    clips = clip_catalog.pilot_clips(pack_name)
    only_set = set(only) if only else None
    targets = [
        clip for clip in clips if only_set is None or clip.clip_id in only_set or clip.filename in only_set
    ]
    if not targets:
        print("ERROR: --only did not match any clip IDs or filenames.", file=sys.stderr)
        return 2

    ORIGINALS_DIR.mkdir(parents=True, exist_ok=True)
    to_generate = [
        clip for clip in targets if force or not (ORIGINALS_DIR / clip.filename).exists()
    ]
    skipped = len(targets) - len(to_generate)
    if skipped:
        print(f"[skip] {skipped} clips already exist in {ORIGINALS_DIR} (use --force to regenerate)")

    if to_generate:
        batches = _group_into_batches(to_generate, batch_size)
        eta_min = (len(batches) / rpm) if rpm > 0 else 0.0
        print(
            f"[gen ] Generating {len(to_generate)} clips in {len(batches)} API calls "
            f"(model={model}, voice={voice}, batch_size={batch_size}, workers={workers}, "
            f"rpm={rpm:g}, est ~{eta_min:.1f} min) ..."
        )
        print_lock = threading.Lock()
        rate_limiter = RateLimiter(rpm)
        completed = 0
        failed: list[tuple[str, str]] = []
        total = len(to_generate)
        started = time.monotonic()

        with tempfile.TemporaryDirectory(prefix="echelon-gemini-tts-") as tmp_dir:
            tmp = Path(tmp_dir)
            try:
                if workers <= 1:
                    for batch in batches:
                        done_clips = _record_batch(
                            api_key, batch, tmp=tmp, model=model, voice=voice, rate_limiter=rate_limiter
                        )
                        completed += len(done_clips)
                        elapsed = time.monotonic() - started
                        rem = (elapsed / completed) * (total - completed)
                        names = ", ".join(c.clip_id for c in done_clips[:3])
                        suffix = f" (+{len(done_clips) - 3} more)" if len(done_clips) > 3 else ""
                        print(f"  [{completed:3d}/{total}] (ETA {rem / 60:.1f}m) {names}{suffix}")
                else:
                    with ThreadPoolExecutor(max_workers=workers) as executor:
                        futures = {
                            executor.submit(
                                _record_batch,
                                api_key,
                                batch,
                                tmp=tmp,
                                model=model,
                                voice=voice,
                                rate_limiter=rate_limiter,
                            ): batch
                            for batch in batches
                        }
                        for future in as_completed(futures):
                            batch = futures[future]
                            try:
                                done_clips = future.result()
                                with print_lock:
                                    completed += len(done_clips)
                                    elapsed = time.monotonic() - started
                                    rem = (elapsed / completed) * (total - completed)
                                    names = ", ".join(c.clip_id for c in done_clips[:3])
                                    suffix = (
                                        f" (+{len(done_clips) - 3} more)" if len(done_clips) > 3 else ""
                                    )
                                    print(f"  [{completed:3d}/{total}] (ETA {rem / 60:.1f}m) {names}{suffix}")
                            except DailyQuotaExceededError:
                                raise
                            except Exception as error:
                                with print_lock:
                                    failed.append((batch[0].filename, str(error)))
                                    print(f"  [FAIL] {batch[0].filename}: {error}", file=sys.stderr)
            except DailyQuotaExceededError as quota_err:
                print(
                    f"\nSTOPPED: {quota_err}\n"
                    f"Saved {completed} new clips ({skipped + completed}/{len(targets)} total in originals/).\n"
                    "Options:\n"
                    "  1. Enable Paid Tier billing in Google AI Studio for high RPD quota, OR\n"
                    "  2. Retry with --model gemini-3.8-flash-lite-tts (separate quota bucket), OR\n"
                    "  3. Re-run this exact command after daily quota resets (Pacific midnight).",
                    file=sys.stderr,
                )
                return 3

        if failed:
            print(
                f"\nPaused with {len(failed)} failed batch(es); {completed} new clips were saved. "
                "Re-run the same command to resume only the remaining clips.",
                file=sys.stderr,
            )
            return 1

    print(f"[manifest] updating {MANIFEST_PATH} ...")
    rebuild_manifest(ORIGINALS_DIR, MANIFEST_PATH, voice=voice, model=model)

    print(f"[normalize] calibrating WAVs into {CALIBRATED_WAV_DIR} ...")
    report = audio_calibration.normalize(ORIGINALS_DIR, CALIBRATED_WAV_DIR, MANIFEST_PATH)

    print(f"[m4a] encoding Android 8/9+ AAC-LC M4A clips into {CALIBRATED_M4A_DIR} ...")
    m4a_files = audio_calibration.export_m4a(CALIBRATED_WAV_DIR, CALIBRATED_M4A_DIR)
    total_m4a_mb = sum(path.stat().st_size for path in m4a_files) / (1024.0 * 1024.0)

    if install_android:
        ANDROID_VOICE_ASSETS_DIR.mkdir(parents=True, exist_ok=True)
        for existing in ANDROID_VOICE_ASSETS_DIR.glob("*.m4a"):
            existing.unlink()
        for m4a_path in m4a_files:
            shutil.copyfile(m4a_path, ANDROID_VOICE_ASSETS_DIR / m4a_path.name)
        print(
            f"[install] installed {len(m4a_files)} M4A clips ({total_m4a_mb:.2f} MB) "
            f"into {ANDROID_VOICE_ASSETS_DIR}"
        )

    print(
        f"\nDone! Calibrated {len(report['clips'])} clips "
        f"(passes={report['passes']}, M4A total={total_m4a_mb:.2f} MB)."
    )
    if not report["passes"]:
        for clip_info in report["clips"]:
            if not clip_info["passes"]:
                print(f"  FAIL {clip_info['file']}: {clip_info['failures']}", file=sys.stderr)
    return 0 if report["passes"] else 1


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", default=clip_catalog.DEFAULT_MODEL)
    parser.add_argument("--voice", default=clip_catalog.DEFAULT_VOICE)
    parser.add_argument(
        "--audition",
        action="store_true",
        help="audition 4 energetic male coach voices (or pass --voices to customize)",
    )
    parser.add_argument(
        "--voices",
        nargs="+",
        help="override voice list for --audition (can include custom voice_... IDs)",
    )
    parser.add_argument(
        "--design-voice",
        nargs="?",
        const=clip_catalog.DEFAULT_DESIGN_VOICE_PROMPT,
        help="create a persistent Gemini 3.8 Voice Design persona and audition its preview",
    )
    parser.add_argument(
        "--design-name",
        default="Echelon Energetic Male Coach",
        help="display name for --design-voice",
    )
    parser.add_argument(
        "--pack",
        "--pilot",
        dest="pack",
        choices=["quick10", "full"],
        help="generate a calibrated clip pack ('quick10' pilot or 'full' 22-program library)",
    )
    parser.add_argument(
        "--workers",
        type=int,
        default=1,
        help="parallel Gemini TTS requests for --pack (default: 1 to avoid RPM bursts)",
    )
    parser.add_argument(
        "--rpm",
        type=float,
        default=9.0,
        help="max requests per minute across workers (default: 9; set 0 for unlimited)",
    )
    parser.add_argument(
        "--batch-size",
        type=int,
        default=10,
        help="group up to N single-sentence clips per TTS API call using <long pause> (default: 10; set 1 to disable)",
    )
    parser.add_argument(
        "--install-android",
        action="store_true",
        help="copy encoded M4A clips directly into app/src/main/assets/voice_fenrir/",
    )
    parser.add_argument("--force", action="store_true", help="overwrite existing original WAVs")
    parser.add_argument("--only", nargs="*", help="subset of clip IDs or filenames to generate")
    args = parser.parse_args(argv)

    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        print(
            "ERROR: GEMINI_API_KEY is not set. Run:\n"
            '  GEMINI_API_KEY="..." python3 tools/voice_coach/generate_gemini_clips.py --pack full --voice Fenrir --install-android',
            file=sys.stderr,
        )
        return 2

    if args.design_voice is not None:
        voice_id, preview = create_designed_voice(
            api_key,
            model=args.model,
            display_name=args.design_name,
            description=args.design_voice,
        )
        print(f"Created custom voice ID: {voice_id}")
        if preview:
            AUDITION_OUT_DIR.mkdir(parents=True, exist_ok=True)
            preview_path = AUDITION_OUT_DIR / f"designed-{voice_id}.wav"
            preview_path.write_bytes(preview)
            print(f"Preview saved: afplay {preview_path}")
        return 0

    if args.audition:
        voices = tuple(args.voices) if args.voices else clip_catalog.AUDITION_VOICES
        return _run_audition(api_key, model=args.model, voices=voices)

    if args.pack:
        return _run_pack(
            api_key,
            pack_name=args.pack,
            model=args.model,
            voice=args.voice,
            force=args.force,
            only=args.only,
            workers=args.workers,
            rpm=args.rpm,
            batch_size=args.batch_size,
            install_android=args.install_android,
        )

    parser.print_help()
    return 2


if __name__ == "__main__":
    raise SystemExit(main())

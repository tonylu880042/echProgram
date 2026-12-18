#!/usr/bin/env python3
"""Audit, calibrate, concatenate, and export Echelon voice-coach audio assets.

Uses only the locally installed ffmpeg/ffprobe binaries and Python's standard library.
Loudness normalization always reads from an immutable originals directory verified
against manifest.json, so repeated runs never compound gain or limiter artifacts.
"""

from __future__ import annotations

import argparse
import array
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import wave
from typing import Any


TARGET_LUFS = -13.0
MAX_TRUE_PEAK_DBTP = -1.0
LOUDNESS_TOLERANCE_LU = 0.5
TRUE_PEAK_LIMITER_DB = -1.4
REQUIRED_CODEC = "pcm_s16le"
REQUIRED_SAMPLE_RATE = 24_000
REQUIRED_CHANNELS = 1
REQUIRED_BITS_PER_SAMPLE = 16
OPUS_BITRATE = "48k"
M4A_BITRATE = "48k"


class CalibrationError(RuntimeError):
    """Raised when an audio tool or calibration invariant fails."""


class BatchSplitError(CalibrationError):
    """Raised when a batched multi-clip WAV cannot be split unambiguously."""


def _tool(name: str) -> str:
    path = shutil.which(name)
    if path is None:
        raise CalibrationError(f"required tool not found on PATH: {name}")
    return path


def _run(command: list[str]) -> subprocess.CompletedProcess[str]:
    try:
        return subprocess.run(command, check=True, capture_output=True, text=True)
    except subprocess.CalledProcessError as error:
        details = (error.stderr or error.stdout or "").strip()
        raise CalibrationError(
            f"command failed ({error.returncode}): {' '.join(command)}\n{details}"
        ) from error


def _json_objects(text: str) -> list[dict[str, Any]]:
    decoder = json.JSONDecoder()
    objects: list[dict[str, Any]] = []
    for match in re.finditer(r"\{", text):
        try:
            value, _ = decoder.raw_decode(text[match.start() :])
        except json.JSONDecodeError:
            continue
        if isinstance(value, dict):
            objects.append(value)
    return objects


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def probe_wav(path: Path) -> dict[str, Any]:
    result = _run(
        [
            _tool("ffprobe"),
            "-v",
            "error",
            "-select_streams",
            "a:0",
            "-show_entries",
            "stream=codec_name,sample_rate,channels,bits_per_sample",
            "-of",
            "json",
            str(path),
        ]
    )
    try:
        payload = json.loads(result.stdout)
        stream = payload["streams"][0]
        with wave.open(str(path), "rb") as source:
            frames = source.getnframes()
            sample_rate = source.getframerate()
            channels = source.getnchannels()
            width = source.getsampwidth() * 8
            compression = source.getcomptype()
        return {
            "codec_name": stream.get("codec_name"),
            "sample_rate": int(stream["sample_rate"]),
            "channels": int(stream["channels"]),
            "bits_per_sample": int(stream.get("bits_per_sample") or width),
            "frames": frames,
            "duration_seconds": frames / sample_rate,
            "compression": compression,
        }
    except (KeyError, IndexError, TypeError, ValueError, json.JSONDecodeError, wave.Error) as error:
        raise CalibrationError(f"invalid WAV probe for {path}") from error


def measure_loudness(path: Path) -> dict[str, float]:
    result = _run(
        [
            _tool("ffmpeg"),
            "-hide_banner",
            "-nostats",
            "-i",
            str(path),
            "-af",
            f"loudnorm=I={TARGET_LUFS}:TP={MAX_TRUE_PEAK_DBTP}:LRA=7:print_format=json",
            "-f",
            "null",
            "-",
        ]
    )
    candidates = [item for item in _json_objects(result.stderr) if "input_i" in item]
    if not candidates:
        raise CalibrationError(f"loudnorm did not emit measurements for {path}")
    values = candidates[-1]
    try:
        return {
            "integrated_loudness_lufs": float(values["input_i"]),
            "true_peak_dbTP": float(values["input_tp"]),
            "loudness_range_lu": float(values["input_lra"]),
            "threshold_lufs": float(values["input_thresh"]),
            "target_offset_db": float(values["target_offset"]),
        }
    except (KeyError, TypeError, ValueError) as error:
        raise CalibrationError(f"invalid loudnorm output for {path}") from error


def clip_report(path: Path, tolerance: float = LOUDNESS_TOLERANCE_LU) -> dict[str, Any]:
    report: dict[str, Any] = {"file": path.name}
    report.update(probe_wav(path))
    report.update(measure_loudness(path))
    failures: list[str] = []

    if report["codec_name"] != REQUIRED_CODEC:
        failures.append(f"codec must be {REQUIRED_CODEC}")
    if report["sample_rate"] != REQUIRED_SAMPLE_RATE:
        failures.append(f"sample rate must be {REQUIRED_SAMPLE_RATE} Hz")
    if report["channels"] != REQUIRED_CHANNELS:
        failures.append(f"channels must be {REQUIRED_CHANNELS}")
    if report["bits_per_sample"] != REQUIRED_BITS_PER_SAMPLE:
        failures.append(f"bits per sample must be {REQUIRED_BITS_PER_SAMPLE}")
    if report["compression"] != "NONE":
        failures.append("WAV compression must be NONE")
    lufs = report["integrated_loudness_lufs"]
    if math.isfinite(lufs):
        if abs(lufs - TARGET_LUFS) > tolerance:
            failures.append(f"integrated loudness must be {TARGET_LUFS} ± {tolerance} LUFS")
    elif report["duration_seconds"] >= 0.45 or report["true_peak_dbTP"] <= -40.0:
        failures.append(f"integrated loudness must be {TARGET_LUFS} ± {tolerance} LUFS")
    if report["true_peak_dbTP"] > MAX_TRUE_PEAK_DBTP:
        failures.append(f"true peak must be <= {MAX_TRUE_PEAK_DBTP} dBTP")

    report["failures"] = failures
    report["passes"] = not failures
    return report


def audit(directory: Path, tolerance: float = LOUDNESS_TOLERANCE_LU) -> dict[str, Any]:
    directory = directory.resolve()
    paths = sorted(directory.glob("*.wav"))
    if not paths:
        raise CalibrationError(f"no WAV assets found in {directory}")
    clips = [clip_report(path, tolerance) for path in paths]
    return {
        "directory": str(directory),
        "target_integrated_loudness_lufs": TARGET_LUFS,
        "target_max_true_peak_dbTP": MAX_TRUE_PEAK_DBTP,
        "integrated_loudness_tolerance_lu": tolerance,
        "clips": clips,
        "passes": all(clip["passes"] for clip in clips),
    }


def verify_manifest(originals: Path, manifest_path: Path) -> list[dict[str, Any]]:
    originals = originals.resolve()
    manifest_path = manifest_path.resolve()
    try:
        payload = json.loads(manifest_path.read_text(encoding="utf-8"))
        entries = payload["files"]
        if payload["version"] != 1 or not isinstance(entries, list):
            raise ValueError
    except (OSError, KeyError, TypeError, ValueError, json.JSONDecodeError) as error:
        raise CalibrationError(f"invalid source manifest: {manifest_path}") from error

    if not entries:
        raise CalibrationError("source manifest must contain at least one WAV file")
    names = [entry.get("file") for entry in entries]
    if any(not isinstance(name, str) or Path(name).name != name for name in names):
        raise CalibrationError("source manifest contains an invalid file name")
    if len(set(names)) != len(names):
        raise CalibrationError("source manifest contains duplicate file names")

    actual_wavs = {path.name for path in originals.glob("*.wav")}
    if actual_wavs != set(names):
        raise CalibrationError("source WAV directory does not match its manifest")

    verified: list[dict[str, Any]] = []
    for entry in sorted(entries, key=lambda item: item["file"]):
        path = originals / entry["file"]
        if sha256(path) != entry.get("sha256"):
            raise CalibrationError(f"source hash mismatch: {path.name}")
        probe = probe_wav(path)
        expected = {
            "frames": entry.get("frames"),
            "sample_rate": entry.get("sample_rate"),
            "channels": entry.get("channels"),
            "bytes_per_sample": entry.get("bytes_per_sample"),
        }
        actual = {
            "frames": probe["frames"],
            "sample_rate": probe["sample_rate"],
            "channels": probe["channels"],
            "bytes_per_sample": probe["bits_per_sample"] // 8,
        }
        if actual != expected:
            raise CalibrationError(f"source format/frame mismatch: {path.name}")
        verified.append({**entry, "path": path})
    return verified


def _apply_gain_and_limit(
    source: Path,
    destination: Path,
    gain_db: float,
    *,
    compress: bool = False,
) -> None:
    limit_linear = 10.0 ** (TRUE_PEAK_LIMITER_DB / 20.0)
    prefix = "acompressor=threshold=-24dB:ratio=6:attack=3:release=50:makeup=1," if compress else ""
    filter_expression = (
        f"{prefix}"
        f"volume={gain_db:.3f}dB,"
        f"aresample=96000,"
        f"alimiter=limit={limit_linear:.6f}:level=0:attack=5:release=50,"
        f"aresample={REQUIRED_SAMPLE_RATE}"
    )
    _run(
        [
            _tool("ffmpeg"),
            "-hide_banner",
            "-loglevel",
            "error",
            "-y",
            "-i",
            str(source),
            "-af",
            filter_expression,
            "-ar",
            str(REQUIRED_SAMPLE_RATE),
            "-ac",
            str(REQUIRED_CHANNELS),
            "-c:a",
            REQUIRED_CODEC,
            "-map_metadata",
            "0",
            str(destination),
        ]
    )


def _converge_loudness(
    source: Path,
    destination: Path,
    initial_gain_db: float,
    *,
    compress: bool,
    max_refinements: int,
) -> dict[str, float]:
    gain_db = initial_gain_db
    _apply_gain_and_limit(source, destination, gain_db, compress=compress)
    after = measure_loudness(destination)
    for _ in range(max_refinements):
        after_lufs = after["integrated_loudness_lufs"]
        if not math.isfinite(after_lufs):
            break
        residual_db = TARGET_LUFS - after_lufs
        if abs(residual_db) <= LOUDNESS_TOLERANCE_LU * 0.7 and after["true_peak_dbTP"] <= MAX_TRUE_PEAK_DBTP:
            break
        step = residual_db * 1.4 if (compress and after["true_peak_dbTP"] >= TRUE_PEAK_LIMITER_DB - 0.25) else residual_db
        gain_db += step
        _apply_gain_and_limit(source, destination, gain_db, compress=compress)
        after = measure_loudness(destination)
    return after


def normalize_clip(source: Path, destination: Path) -> None:
    measured = measure_loudness(source)
    input_lufs = measured["integrated_loudness_lufs"]
    if not math.isfinite(input_lufs):
        # Clips shorter than EBU R128's 400 ms gating window report -inf LUFS;
        # still pass through the true-peak limiter without infinite gain.
        _apply_gain_and_limit(source, destination, 0.0)
        return
    initial_gain = TARGET_LUFS - input_lufs
    after = _converge_loudness(
        source,
        destination,
        initial_gain,
        compress=False,
        max_refinements=2,
    )
    after_lufs = after["integrated_loudness_lufs"]
    if math.isfinite(after_lufs) and (
        abs(after_lufs - TARGET_LUFS) > LOUDNESS_TOLERANCE_LU
        or after["true_peak_dbTP"] > MAX_TRUE_PEAK_DBTP
    ):
        # High-crest-factor speech hits the true-peak ceiling before reaching -13 LUFS;
        # apply speech compression so peaks stay <= -1 dBTP while hitting target LUFS.
        _converge_loudness(
            source,
            destination,
            initial_gain + 4.0,
            compress=True,
            max_refinements=8,
        )


def normalize(
    originals: Path,
    assets: Path,
    manifest: Path,
    tolerance: float = LOUDNESS_TOLERANCE_LU,
) -> dict[str, Any]:
    originals = originals.resolve()
    assets = assets.resolve()
    manifest = manifest.resolve()
    if originals == assets or originals in assets.parents or assets in originals.parents:
        raise CalibrationError("source originals and bundle assets must be separate")
    assets.mkdir(parents=True, exist_ok=True)
    entries = verify_manifest(originals, manifest)

    with tempfile.TemporaryDirectory(
        prefix=".echelon-audio-calibration-", dir=str(assets.parent)
    ) as temporary_directory:
        temporary = Path(temporary_directory)

        def _process_entry(entry: dict[str, Any]) -> tuple[Path, Path]:
            source = entry["path"]
            output = temporary / entry["file"]
            normalize_clip(source, output)
            report = clip_report(output, tolerance)
            if report["frames"] != entry["frames"]:
                raise CalibrationError(f"frame count changed during normalization: {source.name}")
            if not report["passes"]:
                raise CalibrationError(
                    f"normalized output failed validation for {source.name}: "
                    + "; ".join(report["failures"])
                )
            return output, assets / entry["file"]

        with ThreadPoolExecutor(max_workers=8) as pool:
            outputs = list(pool.map(_process_entry, entries))

        for output, destination in outputs:
            shutil.copyfile(output, destination)

    result = audit(assets, tolerance)
    result["source_manifest"] = str(manifest)
    result["source_sha256"] = {entry["file"]: entry["sha256"] for entry in entries}
    return result


def concatenate_wavs(sources: list[Path], destination: Path, pause_ms: int = 140) -> None:
    """Concatenate canonical 24 kHz mono PCM16 WAV clips with exact silence gaps."""
    if not sources:
        raise CalibrationError("concatenate_wavs requires at least one source WAV")

    pause_frames = max(0, int(round(REQUIRED_SAMPLE_RATE * max(0, pause_ms) / 1000.0)))
    silence_bytes = b"\x00\x00" * pause_frames
    chunks: list[bytes] = []

    for index, source in enumerate(sources):
        with wave.open(str(source), "rb") as reader:
            if (
                reader.getframerate() != REQUIRED_SAMPLE_RATE
                or reader.getnchannels() != REQUIRED_CHANNELS
                or reader.getsampwidth() != REQUIRED_BITS_PER_SAMPLE // 8
            ):
                raise CalibrationError(
                    f"source WAV must be {REQUIRED_SAMPLE_RATE} Hz mono 16-bit PCM: {source}"
                )
            if index > 0 and pause_frames > 0:
                chunks.append(silence_bytes)
            chunks.append(reader.readframes(reader.getnframes()))

    destination.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(destination), "wb") as writer:
        writer.setnchannels(REQUIRED_CHANNELS)
        writer.setsampwidth(REQUIRED_BITS_PER_SAMPLE // 8)
        writer.setframerate(REQUIRED_SAMPLE_RATE)
        writer.writeframes(b"".join(chunks))


def split_batched_wav(
    source: Path,
    destinations: list[Path],
    *,
    min_silence_ms: int = 400,
    threshold_rms: float = 260.0,
    margin_ms: int = 40,
) -> None:
    """Split a canonical 24 kHz mono PCM16 WAV into N clips at the N-1 longest silence gaps.

    Raises BatchSplitError if there are fewer than N-1 qualifying gaps or if the cut
    boundary is ambiguous compared to internal pauses.
    """
    expected = len(destinations)
    if expected <= 0:
        raise BatchSplitError("destinations must not be empty")
    if expected == 1:
        destinations[0].parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, destinations[0])
        return

    with wave.open(str(source), "rb") as reader:
        rate = reader.getframerate()
        channels = reader.getnchannels()
        width = reader.getsampwidth()
        if rate != REQUIRED_SAMPLE_RATE or channels != REQUIRED_CHANNELS or width != 2:
            raise BatchSplitError(f"expected 24 kHz mono PCM16 WAV: {source}")
        samples = array.array("h")
        samples.frombytes(reader.readframes(reader.getnframes()))
        if sys.byteorder != "little":
            samples.byteswap()

    win = max(1, rate // 100)  # 10 ms windows
    n_wins = len(samples) // win
    if n_wins == 0:
        raise BatchSplitError("audio is empty")

    silent = []
    for w in range(n_wins):
        start = w * win
        end = start + win
        sq = sum(s * s for s in samples[start:end])
        rms = math.sqrt(sq / win)
        silent.append(rms < threshold_rms)

    # Trim outer silence to inspect strictly interior silence runs.
    first_speech = next((i for i, is_sil in enumerate(silent) if not is_sil), None)
    last_speech = next((i for i in range(n_wins - 1, -1, -1) if not silent[i]), None)
    if first_speech is None or last_speech is None:
        raise BatchSplitError("no active speech detected in batched WAV")

    gaps: list[tuple[int, int, int]] = []  # (length_wins, start_win, end_win)
    i = first_speech
    while i <= last_speech:
        if silent[i]:
            start_w = i
            while i <= last_speech and silent[i]:
                i += 1
            gaps.append((i - start_w, start_w, i))
        else:
            i += 1

    min_wins = max(1, min_silence_ms // 10)
    qualifying = [g for g in gaps if g[0] >= min_wins]
    needed = expected - 1
    if len(qualifying) < needed:
        raise BatchSplitError(
            f"found only {len(qualifying)} silence gaps >= {min_silence_ms} ms, need {needed}"
        )

    by_len = sorted(qualifying, key=lambda g: g[0], reverse=True)
    if len(by_len) > needed:
        smallest_kept = by_len[needed - 1][0]
        largest_ignored = by_len[needed][0]
        if smallest_kept < largest_ignored * 1.35:
            raise BatchSplitError(
                f"ambiguous silence split: kept gap {smallest_kept * 10} ms vs "
                f"internal pause {largest_ignored * 10} ms"
            )

    chosen = sorted(by_len[:needed], key=lambda g: g[1])
    margin_samples = max(0, rate * margin_ms // 1000)

    bounds: list[tuple[int, int]] = []
    seg_start = max(0, first_speech * win - margin_samples)
    for _, gap_start_w, gap_end_w in chosen:
        seg_end = min(len(samples), gap_start_w * win + margin_samples)
        bounds.append((seg_start, seg_end))
        seg_start = max(0, gap_end_w * win - margin_samples)
    bounds.append((seg_start, min(len(samples), (last_speech + 1) * win + margin_samples)))

    for (start_s, end_s), dest in zip(bounds, destinations):
        if end_s - start_s < rate // 10:  # < 100 ms segment is invalid
            raise BatchSplitError(f"split segment too short ({end_s - start_s} samples) for {dest.name}")
        chunk = array.array("h", samples[start_s:end_s])
        if sys.byteorder != "little":
            chunk.byteswap()
        dest.parent.mkdir(parents=True, exist_ok=True)
        with wave.open(str(dest), "wb") as writer:
            writer.setnchannels(REQUIRED_CHANNELS)
            writer.setsampwidth(2)
            writer.setframerate(REQUIRED_SAMPLE_RATE)
            writer.writeframes(chunk.tobytes())


def export_opus(wav_dir: Path, opus_dir: Path, bitrate: str = OPUS_BITRATE) -> list[Path]:
    """Encode calibrated WAV clips into compact OGG/Opus files for Android assets."""
    wav_dir = wav_dir.resolve()
    opus_dir = opus_dir.resolve()
    opus_dir.mkdir(parents=True, exist_ok=True)
    wavs = sorted(wav_dir.glob("*.wav"))
    if not wavs:
        raise CalibrationError(f"no WAV files found in {wav_dir}")

    exported: list[Path] = []
    ffmpeg = _tool("ffmpeg")
    for wav_path in wavs:
        out_path = opus_dir / f"{wav_path.stem}.ogg"
        _run(
            [
                ffmpeg,
                "-hide_banner",
                "-loglevel",
                "error",
                "-y",
                "-i",
                str(wav_path),
                "-c:a",
                "libopus",
                "-b:a",
                bitrate,
                "-vbr",
                "on",
                "-application",
                "voip",
                str(out_path),
            ]
        )
        exported.append(out_path)
    return exported


def export_m4a(wav_dir: Path, m4a_dir: Path, bitrate: str = M4A_BITRATE) -> list[Path]:
    """Encode calibrated WAV clips into AAC-LC M4A for universal Android 8/9+ compatibility."""
    wav_dir = wav_dir.resolve()
    m4a_dir = m4a_dir.resolve()
    m4a_dir.mkdir(parents=True, exist_ok=True)
    wavs = sorted(wav_dir.glob("*.wav"))
    if not wavs:
        raise CalibrationError(f"no WAV files found in {wav_dir}")

    exported: list[Path] = []
    ffmpeg = _tool("ffmpeg")
    for wav_path in wavs:
        out_path = m4a_dir / f"{wav_path.stem}.m4a"
        _run(
            [
                ffmpeg,
                "-hide_banner",
                "-loglevel",
                "error",
                "-y",
                "-i",
                str(wav_path),
                "-c:a",
                "aac",
                "-b:a",
                bitrate,
                "-ar",
                str(REQUIRED_SAMPLE_RATE),
                "-ac",
                str(REQUIRED_CHANNELS),
                "-movflags",
                "+faststart",
                str(out_path),
            ]
        )
        exported.append(out_path)
    return exported


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__)
    subparsers = parser.add_subparsers(dest="command", required=True)

    audit_parser = subparsers.add_parser("audit", help="measure existing WAV assets")
    audit_parser.add_argument("--assets", type=Path, required=True)
    audit_parser.add_argument("--tolerance", type=float, default=LOUDNESS_TOLERANCE_LU)
    audit_parser.add_argument("--check", action="store_true", help="fail if policy is not met")
    audit_parser.add_argument("--json-output", type=Path)

    normalize_parser = subparsers.add_parser(
        "normalize", help="normalize from immutable originals into calibrated WAV assets"
    )
    normalize_parser.add_argument("--originals", type=Path, required=True)
    normalize_parser.add_argument("--assets", type=Path, required=True)
    normalize_parser.add_argument("--manifest", type=Path, required=True)
    normalize_parser.add_argument("--tolerance", type=float, default=LOUDNESS_TOLERANCE_LU)
    normalize_parser.add_argument("--json-output", type=Path)

    opus_parser = subparsers.add_parser("export-opus", help="encode calibrated WAVs to OGG/Opus")
    opus_parser.add_argument("--wav-dir", type=Path, required=True)
    opus_parser.add_argument("--opus-dir", type=Path, required=True)
    opus_parser.add_argument("--bitrate", default=OPUS_BITRATE)

    m4a_parser = subparsers.add_parser("export-m4a", help="encode calibrated WAVs to AAC-LC M4A")
    m4a_parser.add_argument("--wav-dir", type=Path, required=True)
    m4a_parser.add_argument("--m4a-dir", type=Path, required=True)
    m4a_parser.add_argument("--bitrate", default=M4A_BITRATE)
    return parser


def main(argv: list[str] | None = None) -> int:
    arguments = _parser().parse_args(argv)
    try:
        if arguments.command == "audit":
            report = audit(arguments.assets, arguments.tolerance)
        elif arguments.command == "normalize":
            report = normalize(
                arguments.originals,
                arguments.assets,
                arguments.manifest,
                arguments.tolerance,
            )
        elif arguments.command == "export-opus":
            exported = export_opus(arguments.wav_dir, arguments.opus_dir, arguments.bitrate)
            report = {"exported_count": len(exported), "files": [p.name for p in exported]}
        else:
            exported = export_m4a(arguments.wav_dir, arguments.m4a_dir, arguments.bitrate)
            report = {"exported_count": len(exported), "files": [p.name for p in exported]}
    except CalibrationError as error:
        print(f"audio calibration failed: {error}", file=sys.stderr)
        return 2

    rendered = json.dumps(report, indent=2, sort_keys=True)
    if getattr(arguments, "json_output", None):
        arguments.json_output.write_text(rendered + "\n", encoding="utf-8")
    print(rendered)
    if arguments.command == "audit" and arguments.check and not report["passes"]:
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Unit tests for the Echelon Gemini TTS voice-coach recording and calibration tools."""

from __future__ import annotations

import base64
import io
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest import mock
import urllib.error

TOOLS_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS_DIR))

import audio_calibration  # noqa: E402
import clip_catalog  # noqa: E402
import generate_gemini_clips  # noqa: E402


def _make_tone_wav(path: Path, *, duration_s: float = 1.2, freq_hz: int = 330, amplitude: float = 0.08) -> None:
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise RuntimeError("ffmpeg is required for tests")
    subprocess.run(
        [
            ffmpeg,
            "-hide_banner",
            "-loglevel",
            "error",
            "-y",
            "-f",
            "lavfi",
            "-i",
            f"sine=frequency={freq_hz}:sample_rate=24000:duration={duration_s}",
            "-af",
            f"volume={amplitude}",
            "-ar",
            "24000",
            "-ac",
            "1",
            "-c:a",
            "pcm_s16le",
            str(path),
        ],
        check=True,
    )


class AudioCalibrationTests(unittest.TestCase):
    def test_normalize_hits_target_lufs_and_peak_limit(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            originals = tmp / "originals"
            calibrated = tmp / "calibrated"
            originals.mkdir()
            calibrated.mkdir()
            src = originals / "sample.wav"
            _make_tone_wav(src, duration_s=1.5, amplitude=0.04)

            probe = audio_calibration.probe_wav(src)
            manifest = originals / "manifest.json"
            manifest.write_text(
                json.dumps(
                    {
                        "version": 1,
                        "description": "test",
                        "files": [
                            {
                                "file": "sample.wav",
                                "sha256": audio_calibration.sha256(src),
                                "frames": probe["frames"],
                                "sample_rate": probe["sample_rate"],
                                "channels": probe["channels"],
                                "bytes_per_sample": probe["bits_per_sample"] // 8,
                            }
                        ],
                    }
                ),
                encoding="utf-8",
            )

            report = audio_calibration.normalize(originals, calibrated, manifest)
            self.assertTrue(report["passes"], report)
            clip = report["clips"][0]
            self.assertAlmostEqual(
                clip["integrated_loudness_lufs"],
                audio_calibration.TARGET_LUFS,
                delta=audio_calibration.LOUDNESS_TOLERANCE_LU,
            )
            self.assertLessEqual(clip["true_peak_dbTP"], audio_calibration.MAX_TRUE_PEAK_DBTP)
            self.assertEqual(clip["frames"], probe["frames"])

    def test_verify_manifest_rejects_tampered_file(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            originals = tmp / "originals"
            originals.mkdir()
            src = originals / "sample.wav"
            _make_tone_wav(src)
            probe = audio_calibration.probe_wav(src)
            manifest = originals / "manifest.json"
            manifest.write_text(
                json.dumps(
                    {
                        "version": 1,
                        "files": [
                            {
                                "file": "sample.wav",
                                "sha256": "0" * 64,
                                "frames": probe["frames"],
                                "sample_rate": probe["sample_rate"],
                                "channels": probe["channels"],
                                "bytes_per_sample": probe["bits_per_sample"] // 8,
                            }
                        ],
                    }
                ),
                encoding="utf-8",
            )

            with self.assertRaises(audio_calibration.CalibrationError):
                audio_calibration.verify_manifest(originals, manifest)

    def test_concatenate_wavs_inserts_exact_pause_frames(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            first = tmp / "a.wav"
            second = tmp / "b.wav"
            joined = tmp / "joined.wav"
            _make_tone_wav(first, duration_s=0.5, freq_hz=300)
            _make_tone_wav(second, duration_s=0.5, freq_hz=440)

            p1 = audio_calibration.probe_wav(first)
            p2 = audio_calibration.probe_wav(second)
            audio_calibration.concatenate_wavs([first, second], joined, pause_ms=150)

            pj = audio_calibration.probe_wav(joined)
            expected_pause = int(round(24_000 * 0.150))
            self.assertEqual(pj["sample_rate"], 24_000)
            self.assertEqual(pj["channels"], 1)
            self.assertEqual(pj["frames"], p1["frames"] + p2["frames"] + expected_pause)

    def test_export_opus_creates_valid_ogg_files(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            wav_dir = tmp / "wav"
            opus_dir = tmp / "opus"
            wav_dir.mkdir()
            _make_tone_wav(wav_dir / "cue_start.wav", duration_s=1.0)

            exported = audio_calibration.export_opus(wav_dir, opus_dir)
            self.assertEqual(len(exported), 1)
            out_file = opus_dir / "cue_start.ogg"
            self.assertTrue(out_file.is_file())
            self.assertGreater(out_file.stat().st_size, 0)

    def test_export_m4a_creates_valid_aac_files_for_android9_compatibility(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            wav_dir = tmp / "wav"
            m4a_dir = tmp / "m4a"
            wav_dir.mkdir()
            _make_tone_wav(wav_dir / "cue_start.wav", duration_s=1.0)

            exported = audio_calibration.export_m4a(wav_dir, m4a_dir)
            self.assertEqual(len(exported), 1)
            out_file = m4a_dir / "cue_start.m4a"
            self.assertTrue(out_file.is_file())
            self.assertGreater(out_file.stat().st_size, 0)

    def test_normalize_clip_handles_ultra_short_clip_without_infinite_gain(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            src = tmp / "short.wav"
            dst = tmp / "short_out.wav"
            _make_tone_wav(src, duration_s=0.25, amplitude=0.1)

            audio_calibration.normalize_clip(src, dst)
            self.assertTrue(dst.is_file())
            self.assertEqual(
                audio_calibration.probe_wav(dst)["frames"],
                audio_calibration.probe_wav(src)["frames"],
            )

    def test_split_batched_wav_splits_cleanly_at_long_silence_gaps(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            parts = [tmp / f"p{i}.wav" for i in range(3)]
            for idx, p in enumerate(parts):
                _make_tone_wav(p, duration_s=0.45, freq_hz=300 + idx * 80, amplitude=0.25)
            joined = tmp / "batched.wav"
            audio_calibration.concatenate_wavs(parts, joined, pause_ms=900)

            outs = [tmp / f"out{i}.wav" for i in range(3)]
            audio_calibration.split_batched_wav(joined, outs)

            for out in outs:
                self.assertTrue(out.is_file())
                probe = audio_calibration.probe_wav(out)
                self.assertGreater(probe["duration_seconds"], 0.35)
                self.assertLess(probe["duration_seconds"], 0.65)

    def test_split_batched_wav_rejects_insufficient_silence_gaps(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp = Path(tmp_dir)
            single = tmp / "continuous.wav"
            _make_tone_wav(single, duration_s=1.2, amplitude=0.25)
            with self.assertRaises(audio_calibration.BatchSplitError):
                audio_calibration.split_batched_wav(single, [tmp / "a.wav", tmp / "b.wav"])


class ClipCatalogTests(unittest.TestCase):
    def test_audition_voices_are_energetic_male_options(self) -> None:
        self.assertGreaterEqual(len(clip_catalog.AUDITION_VOICES), 4)
        self.assertIn("Fenrir", clip_catalog.AUDITION_VOICES)
        self.assertIn("Puck", clip_catalog.AUDITION_VOICES)

    def test_quick10_pilot_clips_have_unique_ids_and_valid_filenames(self) -> None:
        clips = clip_catalog.pilot_clips("quick10")
        self.assertGreater(len(clips), 15)
        ids = [clip.clip_id for clip in clips]
        self.assertEqual(len(ids), len(set(ids)))
        for clip in clips:
            self.assertTrue(clip.filename.endswith(".wav"))
            self.assertNotIn("/", clip.filename)
            self.assertTrue(clip.text.strip())
            self.assertTrue(clip.style.strip())

    def test_full_catalog_covers_all_22_programs_segments_durations_speeds_and_inclines(self) -> None:
        clips = clip_catalog.full_clips()
        ids = [clip.clip_id for clip in clips]
        self.assertEqual(len(ids), len(set(ids)), "duplicate clip IDs found in full catalog")
        id_set = set(ids)

        # All 22 programs have start name + start/peak/halfway persona clips
        self.assertEqual(len(clip_catalog.PROGRAM_SPOKEN_NAMES), 22)
        for program_id in clip_catalog.PROGRAM_SPOKEN_NAMES:
            slug = program_id.lower()
            self.assertIn(f"prog_start_{slug}", id_set)
            self.assertIn(f"persona_start_{slug}", id_set)
            self.assertIn(f"persona_peak_{slug}", id_set)
            self.assertIn(f"persona_halfway_{slug}", id_set)

        # Durations 10..90 step 5, speeds 2.0..6.0 (0.1) + 6.5..12.0 (0.5), inclines 0.0..15.0 (0.5)
        for mins in range(10, 95, 5):
            self.assertIn(f"dur_{mins}", id_set)
        for tenths in list(range(20, 61)) + list(range(65, 121, 5)):
            self.assertIn(f"spd_{tenths}", id_set)
        for tenths in range(0, 151, 5):
            self.assertIn(f"inc_{tenths}", id_set)
        for coach_id in (
            "coach_strong_complete",
            "coach_peak_conquered",
            "coach_suggest_level_up",
            "coach_suggest_sweet_spot",
            "coach_suggest_consolidate",
            "coach_suggest_rebuild",
        ):
            self.assertIn(coach_id, id_set)
        self.assertEqual(len(clips), 331)

        # Segment names include static + generated programs (Surprise Me, 5K Ready, Vertical)
        for expected_seg in ("seg_warm_up", "seg_big_climb", "seg_12_3_20_core", "seg_build_9", "seg_recovery_9"):
            self.assertIn(expected_seg, id_set)

        # Banned claims must never appear in any full-catalog transcript
        banned = (
            "burn fat", "fat loss", "lose weight", "weight loss", "guarantee",
            "personal best", "record", "bpm", "beats per minute", "calories burned", "cure",
        )
        for clip in clips:
            lower = clip.text.lower()
            for phrase in banned:
                self.assertNotIn(phrase, lower, f"{clip.clip_id} contains banned phrase {phrase!r}")


class GeminiGeneratorTests(unittest.TestCase):
    def test_build_tts_payload_matches_gemini_38_interactions_schema(self) -> None:
        payload = generate_gemini_clips.build_tts_payload(
            text="Ten seconds. Next up, Build two.",
            model="gemini-3.8-flash-tts",
            voice="Fenrir",
            style=clip_catalog.STYLE_ENERGETIC_COACH,
            sample_rate=24_000,
        )
        self.assertEqual(payload["model"], "gemini-3.8-flash-tts")
        block = payload["input"][0]["content"][0]
        self.assertEqual(block["type"], "text")
        self.assertEqual(block["text"], "Ten seconds. Next up, Build two.")
        self.assertEqual(block["annotations"][0]["type"], "speech_metadata")
        self.assertEqual(block["annotations"][0]["style"], clip_catalog.STYLE_ENERGETIC_COACH)
        self.assertEqual(payload["response_format"]["type"], "audio")
        self.assertEqual(payload["response_format"]["mime_type"], "audio/wav")
        self.assertEqual(payload["generation_config"]["speech_config"], [{"voice": "Fenrir"}])

    def test_extract_audio_bytes_reads_steps_or_output_audio(self) -> None:
        raw = b"RIFFfakewavbytes"
        encoded = base64.b64encode(raw).decode("ascii")
        from_steps = {
            "steps": [
                {
                    "type": "model_output",
                    "content": [{"type": "audio", "mime_type": "audio/wav", "data": encoded}],
                }
            ]
        }
        from_helper = {"output_audio": {"mime_type": "audio/wav", "data": encoded}}

        self.assertEqual(generate_gemini_clips.extract_audio_bytes(from_steps), raw)
        self.assertEqual(generate_gemini_clips.extract_audio_bytes(from_helper), raw)

    def test_missing_api_key_exits_with_code_2(self) -> None:
        with mock.patch.dict("os.environ", {}, clear=True):
            code = generate_gemini_clips.main(["--audition"])
        self.assertEqual(code, 2)

    def test_rate_limiter_backoff_pushes_next_allowed_forward(self) -> None:
        limiter = generate_gemini_clips.RateLimiter(rpm=60.0)
        limiter.acquire()
        before = limiter._next_allowed
        limiter.backoff(15.0)
        self.assertGreater(limiter._next_allowed, before + 10.0)

    def test_daily_quota_retry_after_fails_fast_without_sleeping(self) -> None:
        err = urllib.error.HTTPError(
            url="https://example.invalid",
            code=429,
            msg="Too Many Requests",
            hdrs={"Retry-After": "34925"},
            fp=io.BytesIO(b'{"error":{"message":"Quota exceeded"}}'),
        )
        with mock.patch("urllib.request.urlopen", side_effect=err), mock.patch("time.sleep") as sleep_mock:
            with self.assertRaises(generate_gemini_clips.DailyQuotaExceededError):
                generate_gemini_clips._post_json("https://example.invalid", "fake-key", {"model": "x"})
            sleep_mock.assert_not_called()

    def test_group_into_batches_reduces_full_catalog_api_calls_dramatically(self) -> None:
        clips = list(clip_catalog.full_clips())
        batches = generate_gemini_clips._group_into_batches(clips, batch_size=10)
        self.assertEqual(sum(len(b) for b in batches), len(clips))
        self.assertLess(len(batches), 110)


if __name__ == "__main__":
    unittest.main()

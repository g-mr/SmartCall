"""Measure the two stages that dominate the first sentence.

- ASR finalization: end of speech -> final sentence event
- TTS first packet: request -> first audio chunk

The LLM runs in the background in SmartCall's preemptive path; this script does
not measure an end-to-end telephone call.

Usage:
    $env:DASHSCOPE_API_KEY = "..."
    python benchmark/ai/measure_first_sentence.py --runs 20
"""

from __future__ import annotations

import argparse
import csv
import json
import os
import statistics
import time
import wave
from pathlib import Path

import dashscope

ASR_MODEL = "paraformer-realtime-v2"
TTS_MODEL = "cosyvoice-v2"
TTS_VOICE = "longxiaochun_v2"
QUESTION = "你好，我想咨询一下上门维修服务，明天下午可以吗？"
ANSWER = "您好，明天下午可以，麻烦留个联系方式。"


def pct(values: list[float], p: float) -> float:
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, round((len(ordered) - 1) * p)))
    return ordered[index]


def make_fixture(client: dashscope.Client, path: Path) -> None:
    if path.exists():
        return
    audio = client.audio.tts.synthesize(
        QUESTION,
        model=TTS_MODEL,
        voice=TTS_VOICE,
        format="wav",
        sample_rate=16000,
    )
    path.write_bytes(audio)


def asr_finalize(client: dashscope.Client, wav_path: Path) -> float:
    with wave.open(str(wav_path), "rb") as handle:
        sample_rate = handle.getframerate()
        raw = handle.readframes(handle.getnframes())

    frame_ms = 20
    chunk_size = sample_rate * 2 * frame_ms // 1000
    with client.audio.asr.recognize(
        model=ASR_MODEL,
        format="pcm",
        sample_rate=sample_rate,
    ) as recognition:
        for offset in range(0, len(raw), chunk_size):
            recognition.send_audio_frame(raw[offset:offset + chunk_size])
            time.sleep(frame_ms / 1000)
        recognition.stop()
        for _ in recognition.events():
            pass
        return float(recognition.last_package_delay or 0)


def tts_first(client: dashscope.Client, text: str) -> float:
    started = time.perf_counter()
    for chunk in client.audio.tts.stream(
        text,
        model=TTS_MODEL,
        voice=TTS_VOICE,
        format="wav",
        sample_rate=16000,
    ):
        if chunk:
            return (time.perf_counter() - started) * 1000
    return 0.0


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--runs", type=int, default=20)
    parser.add_argument("--warmup", type=int, default=2)
    parser.add_argument("--out", type=Path, default=Path(__file__).resolve().parent)
    args = parser.parse_args()

    api_key = os.environ.get("DASHSCOPE_API_KEY")
    if not api_key:
        raise SystemExit("DASHSCOPE_API_KEY is required")

    dashscope.api_key = api_key
    client = dashscope.Client(api_key=api_key)
    fixture = args.out / "fixture-question.wav"
    make_fixture(client, fixture)

    rows = []
    for index in range(1, args.warmup + args.runs + 1):
        asr_ms = asr_finalize(client, fixture)
        tts_ms = tts_first(client, ANSWER)
        row = {
            "run": index - args.warmup,
            "asr_finalize_ms": round(asr_ms),
            "tts_first_ms": round(tts_ms),
            "first_sentence_ms": round(asr_ms + tts_ms),
        }
        if index > args.warmup:
            rows.append(row)
            print(f"{row['run']:02d} asr={row['asr_finalize_ms']}ms "
                  f"tts={row['tts_first_ms']}ms first={row['first_sentence_ms']}ms")

    with (args.out / "first-sentence-results.csv").open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)

    summary = {}
    for key in ("asr_finalize_ms", "tts_first_ms", "first_sentence_ms"):
        values = [float(row[key]) for row in rows]
        summary[key] = {
            "p50": round(pct(values, 0.50)),
            "p95": round(pct(values, 0.95)),
            "min": round(min(values)),
            "max": round(max(values)),
        }
    (args.out / "first-sentence-summary.json").write_text(
        json.dumps(summary, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()

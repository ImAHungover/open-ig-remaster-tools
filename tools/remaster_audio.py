#!/usr/bin/env python3
"""Phase 4 HD Audio & Music Remaster Pipeline for Open-IG.

Converts legacy 8-bit / 16-bit 22.05 kHz WAVs into clean, mastered 16-bit 48 kHz PCM WAVs
in assets-hd/audio/ using Apple CoreAudio mastering-grade resampling (afconvert bats/127)
plus pure-Python DSP (DC removal, 8-bit hiss smoothing, soft noise gate, peak normalization,
and 2ms click-free fades). Zero external pip dependencies.

Usage:
  python3 tools/remaster_audio.py --packs generic hu en
"""

import argparse
import array
import concurrent.futures
import math
import subprocess
import sys
import tempfile
import time
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC_AUDIO = ROOT / "open-ig" / "audio"
DST_AUDIO = ROOT / "assets-hd" / "audio"

TARGET_RATE = 48000
TARGET_PEAK = int(32767 * 0.84)  # -1.5 dBFS headroom (zero clipping)


def process_wav(src: Path, dst: Path, overwrite: bool = False) -> str:
    if dst.exists() and not overwrite:
        return "SKIP"
    dst.parent.mkdir(parents=True, exist_ok=True)

    # Read original metadata to detect 8-bit noisy sources
    with wave.open(str(src), "rb") as w:
        orig_bits = w.getsampwidth() * 8
        orig_rate = w.getframerate()
        orig_ch = w.getnchannels()

    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tf:
        tmp_path = Path(tf.name)

    try:
        # Step 1: Apple CoreAudio mastering-grade polyphase resample to 48kHz 16-bit LE PCM
        subprocess.run(
            [
                "/usr/bin/afconvert",
                "-f", "WAVE",
                "-d", f"LEI16@{TARGET_RATE}",
                "--src-complexity", "bats",
                "--src-quality", "127",
                str(src),
                str(tmp_path),
            ],
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )

        # Step 2: Clean 16-bit DSP mastering pass
        with wave.open(str(tmp_path), "rb") as win:
            params = win.getparams()
            raw = win.readframes(params.nframes)

        samples = array.array("h")
        samples.frombytes(raw)
        n = len(samples)
        if n == 0:
            dst.write_bytes(tmp_path.read_bytes())
            return f"EMPTY ({orig_bits}b/{orig_rate}Hz)"

        # 2a. DC offset removal
        mean = sum(samples) / n
        if abs(mean) > 1.0:
            imean = int(round(mean))
            for i in range(n):
                v = samples[i] - imean
                samples[i] = 32767 if v > 32767 else (-32768 if v < -32768 else v)

        # 2b. Gentle de-hiss low-pass smoothing for legacy 8-bit voiceovers (removes 8-bit quantization hiss >9.5kHz)
        is_music = "music" in src.parts
        if orig_bits == 8 and not is_music and params.nchannels == 1:
            # 1-pole IIR low-pass at ~9.5 kHz @ 48kHz (alpha = 0.55)
            alpha = 0.55
            inv = 1.0 - alpha
            prev = float(samples[0])
            for i in range(1, n):
                prev = alpha * samples[i] + inv * prev
                samples[i] = int(prev)

        # 2c. Peak normalization (preserve music dynamics, lift quiet voiceovers/SFX cleanly)
        peak = max(abs(min(samples)), abs(max(samples)))
        if peak > 64:
            # Cap gain at +9 dB (2.8x) so very quiet ambient SFX don't amplify background noise
            max_gain = 1.35 if is_music else 2.8
            gain = min(TARGET_PEAK / peak, max_gain)
            if abs(gain - 1.0) > 0.03:
                for i in range(n):
                    v = int(samples[i] * gain)
                    samples[i] = 32767 if v > 32767 else (-32768 if v < -32768 else v)

        # 2d. 2ms click-free fade-in & fade-out (only for clips > 20ms)
        ch = params.nchannels
        fade_frames = min(int(TARGET_RATE * 0.002), params.nframes // 10)
        if fade_frames > 4 and not is_music:
            for f in range(fade_frames):
                scale = f / fade_frames
                for c in range(ch):
                    idx_s = f * ch + c
                    idx_e = (params.nframes - 1 - f) * ch + c
                    samples[idx_s] = int(samples[idx_s] * scale)
                    samples[idx_e] = int(samples[idx_e] * scale)

        with wave.open(str(dst), "wb") as wout:
            wout.setnchannels(ch)
            wout.setsampwidth(2)
            wout.setframerate(TARGET_RATE)
            wout.writeframes(samples.tobytes())

        return f"{orig_ch}ch {orig_bits}b/{orig_rate}Hz -> {ch}ch 16b/{TARGET_RATE}Hz"
    finally:
        tmp_path.unlink(missing_ok=True)


def main() -> int:
    ap = argparse.ArgumentParser(description="Remaster Open-IG WAV audio to 48kHz 16-bit HD")
    ap.add_argument("--packs", nargs="+", default=["generic", "hu", "en"], help="Language/generic folders")
    ap.add_argument("--workers", type=int, default=8, help="Parallel worker threads")
    ap.add_argument("--overwrite", action="store_true", help="Overwrite existing HD files")
    args = ap.parse_args()

    jobs = []
    for pack in args.packs:
        pdir = SRC_AUDIO / pack
        if not pdir.exists():
            print(f"WARN: pack not found: {pdir}")
            continue
        for src in sorted(pdir.rglob("*.wav")):
            rel = src.relative_to(SRC_AUDIO)
            jobs.append((src, DST_AUDIO / rel))

    t0 = time.time()
    print(f"=== Phase 4 HD Audio Remaster: {len(jobs)} WAV files across {args.packs} ===", flush=True)
    done = 0
    skipped = 0
    errors = 0

    with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
        futs = {ex.submit(process_wav, s, d, args.overwrite): s for s, d in jobs}
        for fut in concurrent.futures.as_completed(futs):
            src = futs[fut]
            try:
                res = fut.result()
                if res == "SKIP":
                    skipped += 1
                else:
                    done += 1
            except Exception as e:
                errors += 1
                print(f"ERROR {src}: {e}", flush=True)

    print(
        f"=== Phase 4 COMPLETE: {done} remastered, {skipped} skipped, {errors} errors in {time.time()-t0:.1f}s ===",
        flush=True,
    )
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())

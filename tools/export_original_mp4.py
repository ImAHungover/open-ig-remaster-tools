#!/usr/bin/env python3
"""Export an untouched 1996 .ani.gz cutscene from open-ig/install/open-ig-video-*.zip
as an audio-synced MP4 so the user can watch the original and give art-direction notes
BEFORE generating keyframes or Veo shots.

Usage:
  uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 tools/export_original_mp4.py \
      --entry generic/interlude/escort.ani.gz \
      --audio assets-hd/audio/generic/interlude/escort.wav \
      --out video-remaster/escort/escort_original_1996.mp4
"""

import argparse
import glob
import gzip
import io
import struct
import subprocess
import sys
import tempfile
import wave
import zipfile
from pathlib import Path

import cv2
import imageio_ffmpeg
import numpy as np


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--entry", required=True, help="Relative entry path inside video zip (e.g. generic/interlude/escort.ani.gz)")
    ap.add_argument("--audio", default="", help="Optional WAV audio path (auto-syncs FPS to audio duration)")
    ap.add_argument("--out", required=True, help="Output MP4 path")
    args = ap.parse_args()

    frames = []
    fps_milli = 17890
    found_zip = None
    for zp in sorted(glob.glob("open-ig/install/open-ig-video-*.zip")):
        with zipfile.ZipFile(zp) as zf:
            if args.entry in zf.namelist():
                found_zip = zp
                raw = gzip.decompress(zf.read(args.entry))
                bio = io.BytesIO(raw)
                ow, oh, _, fps_milli = struct.unpack("<iiii", bio.read(16))
                pal = np.zeros((256, 3), dtype=np.uint8)
                npal = 0
                cur = np.zeros((oh, ow, 3), dtype=np.uint8)
                while True:
                    c = bio.read(1)
                    if not c or c == b"X":
                        break
                    if c == b"P":
                        plen = bio.read(1)[0]
                        npal = max(npal, plen)
                        pb = bio.read(plen * 3)
                        for j in range(plen):
                            pal[j] = (pb[j * 3 + 2], pb[j * 3 + 1], pb[j * 3])
                    elif c == b"I":
                        idx = np.frombuffer(bio.read(ow * oh), dtype=np.uint8).reshape((oh, ow))
                        # Indexes without a palette entry mean "keep the previous frame's pixel"
                        cur = np.where((idx < npal)[..., None], pal[idx], cur)
                        frames.append(cv2.resize(cur, (640, 480), interpolation=cv2.INTER_NEAREST))
                break

    if not frames:
        print(f"ERROR: Could not find '{args.entry}' in open-ig/install/open-ig-video-*.zip", file=sys.stderr)
        return 1

    sync_fps = fps_milli / 1000.0
    if args.audio and Path(args.audio).exists():
        with wave.open(args.audio, "rb") as wf:
            aud_sec = wf.getnframes() / wf.getframerate()
        if aud_sec > 0:
            sync_fps = len(frames) / aud_sec

    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    with tempfile.TemporaryDirectory() as td:
        tmp_vid = Path(td) / "orig.mp4"
        vw = cv2.VideoWriter(str(tmp_vid), cv2.VideoWriter_fourcc(*"mp4v"), sync_fps, (640, 480))
        for f in frames:
            vw.write(f)
        vw.release()
        cmd = [ffmpeg, "-y", "-i", str(tmp_vid)]
        if args.audio and Path(args.audio).exists():
            cmd += ["-i", args.audio, "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", "-c:a", "aac", str(out_path)]
        else:
            cmd += ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", str(out_path)]
        subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

    print(f"=== Exported 1996 original ({Path(found_zip).name}): {out_path} ({len(frames)} frames, {len(frames)/sync_fps:.2f}s @ {sync_fps:.2f}fps) ===", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())

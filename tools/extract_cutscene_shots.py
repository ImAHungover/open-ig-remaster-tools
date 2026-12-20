#!/usr/bin/env python3
"""Track C: Detect scene cuts in an Open-IG .ani.gz cutscene and extract start/end keyframes.

Usage:
  python3 tools/extract_cutscene_shots.py --ani assets-hd/video/generic/intro/intro_1.ani.gz \
      --out /tmp/intro_1_shots --max-shots 8
"""

import argparse
import gzip
import io
import json
import struct
import subprocess
import sys
from pathlib import Path


def scan_ani_shots(ani_path: Path, out_dir: Path, max_shots: int = 10):
    out_dir.mkdir(parents=True, exist_ok=True)
    # Sample every 5th frame using JPEG byte-size + downsampled thumbnail diff via sips?
    # Even faster: decode header & collect JPEG byte offsets, sample every 4th frame by raw byte len +
    # extract thumbnails for the first 30 seconds (frames 0..500) to find exact visual cuts!
    with gzip.open(ani_path, "rb") as gz:
        w, h, nframes, fps_milli = struct.unpack("<iiii", gz.read(16))
        fps = fps_milli / 1000.0
        print(f"Video: {ani_path.name} | {w}x{h} | {nframes} frames @ {fps:.2f} fps ({nframes/fps:.1f}s)")

        # Save evenly spaced contact-sheet keyframes across the first 45s (every 1.5s = ~24 frames)
        # so we can inspect exact shots cleanly without needing opencv/PIL!
        step = max(1, int(round(fps * 1.5)))
        max_frame = min(nframes, int(round(fps * 45)))
        idx = 0
        saved = []
        while True:
            tag = gz.read(1)
            if not tag or tag == b"X":
                break
            if tag == b"J":
                jlen = struct.unpack("<i", gz.read(4))[0]
                jbytes = gz.read(jlen)
                if idx <= max_frame and (idx % step == 0 or idx == 0):
                    p = out_dir / f"f{idx:04d}_{idx/fps:05.1f}s.jpg"
                    p.write_bytes(jbytes)
                    saved.append((idx, round(idx / fps, 2), str(p)))
                idx += 1
                if idx > max_frame:
                    break
            else:
                raise RuntimeError(f"Unsupported chunk {tag!r}")

    meta = {"width": w, "height": h, "total_frames": nframes, "fps": fps, "samples": saved}
    (out_dir / "manifest.json").write_text(json.dumps(meta, indent=2))
    print(f"Extracted {len(saved)} keyframes across first {max_frame/fps:.1f}s -> {out_dir}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--ani", required=True)
    ap.add_argument("--out", required=True)
    args = ap.parse_args()
    scan_ani_shots(Path(args.ani), Path(args.out))

#!/usr/bin/env python3
"""
Phase 6 Local GPU Video Upscaler for Open-IG (.ani.gz -> 2x True-Color JPEG .ani.gz).
Runs 100% locally on Apple Silicon GPU via realesrgan-ncnn-vulkan (realesr-animevideov3-x2).

Usage:
  python3 tools/upscale_video.py --zip open-ig/install/open-ig-video-01.zip --entry generic/bar/brian_331.ani.gz
  python3 tools/upscale_video.py --zip open-ig/install/open-ig-video-01.zip --all
"""
import argparse
import gzip
import io
import shutil
import struct
import subprocess
import tempfile
import time
import zipfile
import zlib
from pathlib import Path

ROOT = Path("/Users/kovacslorant/Projects/imperiums-galactica")
BIN = ROOT / "tools/realesrgan/realesrgan-ncnn-vulkan"
MODELS = ROOT / "tools/realesrgan/models"
HD_VIDEO = ROOT / "assets-hd/video"

def write_png_rgb(path: Path, w: int, h: int, rgb_bytes: bytes):
    """Minimal dependency-free RGB PNG writer (stdlib zlib only)."""
    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)
    stride = w * 3
    raw = bytearray()
    for y in range(h):
        raw.append(0)  # filter type 0
        raw.extend(rgb_bytes[y * stride:(y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", zlib.compress(bytes(raw), level=1))
        + chunk(b"IEND", b"")
    )
    path.write_bytes(png)

def decode_ani_gz(raw_gz: bytes, out_dir: Path):
    """Decode Open-IG 256-color .ani.gz into numbered PNG frames."""
    data = gzip.decompress(raw_gz)
    bio = io.BytesIO(data)
    w, h, frames, fps_milli = struct.unpack("<iiii", bio.read(16))
    palette = [None] * 256
    current = bytearray(w * h * 3)
    frame_idx = 0
    while True:
        c = bio.read(1)
        if not c or c == b"X":
            break
        if c == b"P":
            plen = bio.read(1)[0]
            pbytes = bio.read(plen * 3)
            for j in range(plen):
                palette[j] = (pbytes[j * 3], pbytes[j * 3 + 1], pbytes[j * 3 + 2])
        elif c == b"I":
            buf = bio.read(w * h)
            # Match VideoRenderer.java: palette entries not yet set stay None (keep previous pixel).
            for i, idx in enumerate(buf):
                p = palette[idx]
                if p is not None:
                    o = i * 3
                    current[o] = p[0]
                    current[o + 1] = p[1]
                    current[o + 2] = p[2]
            write_png_rgb(out_dir / f"frame_{frame_idx:05d}.png", w, h, bytes(current))
            frame_idx += 1
    return w, h, frame_idx, fps_milli

def encode_hd_ani_gz(out_path: Path, w: int, h: int, fps_milli: int, jpg_dir: Path, frame_count: int):
    """Pack 2x HD JPEG frames into Open-IG true-color 'J'-chunk .ani.gz."""
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(out_path, "wb", compresslevel=1) as gz:
        gz.write(struct.pack("<iiii", w, h, frame_count, fps_milli))
        for i in range(frame_count):
            jbytes = (jpg_dir / f"frame_{i:05d}.jpg").read_bytes()
            gz.write(b"J")
            gz.write(struct.pack("<i", len(jbytes)))
            gz.write(jbytes)
        gz.write(b"X")

def upscale_entry(zf: zipfile.ZipFile, entry: str, scale: int = 2, overwrite: bool = False):
    dst = HD_VIDEO / entry
    if dst.exists() and not overwrite:
        print(f"SKIP (exists): {entry}")
        return
    t0 = time.time()
    raw_gz = zf.read(entry)
    orig_kb = len(raw_gz) / 1024
    with tempfile.TemporaryDirectory(prefix="openig_vid_") as td:
        in_dir = Path(td) / "in"
        out_dir = Path(td) / "out"
        in_dir.mkdir()
        out_dir.mkdir()
        w, h, nframes, fps_milli = decode_ani_gz(raw_gz, in_dir)
        model = f"realesr-animevideov3-x{scale}"
        subprocess.run([
            str(BIN), "-i", str(in_dir), "-o", str(out_dir),
            "-n", model, "-s", str(scale), "-f", "jpg",
            "-j", "2:4:2", "-m", str(MODELS)
        ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        nw, nh = w * scale, h * scale
        encode_hd_ani_gz(dst, nw, nh, fps_milli, out_dir, nframes)
    new_kb = dst.stat().st_size / 1024
    print(f"OK {scale}x: {entry} | {w}x{h} -> {nw}x{nh} | {nframes} frames @ {fps_milli/1000:.2f}fps | {orig_kb:.0f} KB -> {new_kb:.0f} KB | {time.time()-t0:.1f}s", flush=True)

BATCHES = {
    1: [
        "open-ig/install/open-ig-video-01.zip",
        "open-ig/install/open-ig-video-02.zip",
    ],
    2: [
        "open-ig/install/open-ig-video-03-0.8.zip",
        "open-ig/install/open-ig-video-04-0.8.zip",
    ],
    3: [
        "open-ig/install/open-ig-video-05-0.8.zip",
        "open-ig/install/open-ig-video-06-0.8.zip",
    ],
    4: [
        "open-ig/install/open-ig-video-07-0.8.zip",
        "open-ig/install/open-ig-video-08-0.8.zip",
    ],
    5: [
        "open-ig/install/open-ig-video-09-0.8.zip",
        "open-ig/install/open-ig-video-10-0.8.zip",
        "open-ig/install/open-ig-video-de-20120420A.zip",
        "open-ig/install/open-ig-video-en-20120423A.zip",
        "open-ig/install/open-ig-video-fr-20121022.zip",
        "open-ig/install/open-ig-video-hu-0.8.zip",
        "open-ig/install/open-ig-video-ru-20121022.zip",
    ],
}

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--zip")
    ap.add_argument("--batch", type=int, choices=[1, 2, 3, 4, 5])
    ap.add_argument("--flagship", action="store_true", help="Upscale all 38 intro/win/lose/interlude flagship cutscenes")
    ap.add_argument("--entry")
    ap.add_argument("--all", action="store_true")
    ap.add_argument("--scale", type=int, default=2)
    ap.add_argument("--overwrite", action="store_true")
    args = ap.parse_args()

    if args.flagship:
        import glob as _glob
        import re as _re
        t_batch = time.time()
        zips = [Path(p) for p in sorted(_glob.glob(str(ROOT / "open-ig/install/open-ig-video-*.zip")))]
        work = []
        for zp in zips:
            with zipfile.ZipFile(zp) as zf:
                for e in sorted(zf.namelist()):
                    if e.endswith(".ani.gz") and _re.search(r"/(intro|win|lose|interlude)/", e):
                        work.append((zp, e))
        total = len(work)
        print(f"=== Flagship {args.scale}x Cutscenes: {total} videos ===", flush=True)
        for idx, (zp, e) in enumerate(work, 1):
            dst = HD_VIDEO / e
            # Resumable: skip if already >= 4x width (1200px) unless --overwrite is explicitly forced
            if dst.exists() and not args.overwrite:
                try:
                    with gzip.open(dst, "rb") as gz:
                        cw = struct.unpack("<i", gz.read(4))[0]
                    if cw >= 1200:
                        print(f"[{idx}/{total}] SKIP (already {cw}px): {e}", flush=True)
                        continue
                except Exception:
                    pass
            print(f"[{idx}/{total}] ", end="", flush=True)
            with zipfile.ZipFile(zp) as zf:
                upscale_entry(zf, e, args.scale, overwrite=True)
        print(f"=== Flagship {args.scale}x COMPLETE: {total} videos in {time.time()-t_batch:.1f}s ===", flush=True)
    elif args.batch:
        t_batch = time.time()
        zips = [ROOT / z for z in BATCHES[args.batch]]
        work = []
        for zp in zips:
            with zipfile.ZipFile(zp) as zf:
                for e in sorted(zf.namelist()):
                    if e.endswith(".ani.gz"):
                        work.append((zp, e))
        total = len(work)
        print(f"=== Video Batch {args.batch}: {total} videos across {len(zips)} archive(s) ===", flush=True)
        done = 0
        for zp in zips:
            with zipfile.ZipFile(zp) as zf:
                entries = [e for e in sorted(zf.namelist()) if e.endswith(".ani.gz")]
                for e in entries:
                    done += 1
                    print(f"[{done}/{total}] ", end="", flush=True)
                    upscale_entry(zf, e, args.scale, args.overwrite)
        print(f"=== Video Batch {args.batch} COMPLETE: {total} videos in {time.time()-t_batch:.1f}s ===", flush=True)
    elif args.zip:
        with zipfile.ZipFile(args.zip) as zf:
            if args.entry:
                upscale_entry(zf, args.entry, args.scale, args.overwrite)
            elif args.all:
                entries = [n for n in sorted(zf.namelist()) if n.endswith(".ani.gz")]
                for e in entries:
                    upscale_entry(zf, e, args.scale, args.overwrite)
    else:
        ap.error("Specify --batch 1..5 or --zip <path>")

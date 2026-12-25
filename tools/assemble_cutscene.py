#!/usr/bin/env python3
"""Track C Cutscene Assembler:
Reads video-remaster/<cutscene>/storyboard.json + any completed Veo MP4s in 03_veo_outputs/,
time-fits each Veo clip to its exact original frame range (keeping original HD frames for any
shot not yet replaced), and packs directly into assets-hd/video/.../*.ani.gz!

Usage:
  uv run --with imageio-ffmpeg --with opencv-python-headless python3 tools/assemble_cutscene.py \
      --dir video-remaster/intro_3
"""

import argparse
import gzip
import json
import struct
import sys
import time
from pathlib import Path

import cv2
import numpy as np


def load_mp4_frames(mp4_path: Path, target_count: int, out_w: int, out_h: int):
    """Read MP4 and uniformly resample frames to match exact target_count (preserving audio sync)."""
    cap = cv2.VideoCapture(str(mp4_path))
    raw = []
    while True:
        ret, frm = cap.read()
        if not ret:
            break
        raw.append(frm)
    cap.release()
    if not raw:
        raise RuntimeError(f"Could not read any frames from {mp4_path}")

    n_src = len(raw)
    result = []
    for i in range(target_count):
        src_idx = min(n_src - 1, int(round(i * (n_src - 1) / max(1, target_count - 1))))
        frm = raw[src_idx]
        if frm.shape[1] != out_w or frm.shape[0] != out_h:
            frm = cv2.resize(frm, (out_w, out_h), interpolation=cv2.INTER_AREA)
        result.append(frm)
    return result


def typed_text(bgr, f: int, line: dict, fonts):
    """Draw one line of an old computer terminal: green streak, letters typed behind a block cursor, bright flash, steady glow."""
    t0, t1 = line["type"]
    if f < line.get("streak", t0) or any(a <= f < b for a, b in line.get("hide", [])):
        return bgr
    h, w = bgr.shape[:2]
    x, y, size, text = line["x"], line["y"], line["size"], line["text"]
    green = (0, 230, 0)
    flash = any(a <= f < b for a, b in line.get("flash", []))
    font = fonts[flash]
    ink = np.zeros_like(bgr)

    def width(s):
        # trailing spaces and dots are measured with a stop letter behind them
        a, b = (cv2.getTextSize((w, h), t, (0, 0), font, size)[2] for t in (s + "|", "|"))
        return a - b

    if f < t0:  # streak running from right to left, just above the baseline
        head = int(x + (w * 0.62) * (t0 - 1 - f) / max(1, t0 - 1 - line["streak"]))
        for i in range(int(w * 0.35)):
            if head + i < w:
                ink[y - size // 4:y - size // 4 + 9, head + i] = np.multiply(green, 1 - i / (w * 0.35))
        weight, colour = 0.9, green
    else:
        n = min(len(text), 1 + int((f - t0) * len(text) / max(1, t1 - t0)))
        colour = (60, 255, 60) if flash else tuple(line["color"])
        cv2.putText(ink, text[:n], (x, y), colour, font, size)
        if line.get("cursor", True) and f < t1 and (f - t0) % 6 < 3:
            cx = x + width(text[:n]) + 4
            cv2.rectangle(ink, (cx, y - int(size * 0.72)), (cx + int(size * 0.5), y + int(size * 0.2)), green, -1)
        weight = (1.0 if flash else 0.85) * min(1.0, (f - t0 + 1) / max(1, line.get("fade", 1)))
    glow = cv2.GaussianBlur(ink, (0, 0), size / 9)
    dark = cv2.GaussianBlur(ink.max(2), (0, 0), size / 14)[..., None] / 255.0
    out = bgr * (1 - 0.55 * weight * np.minimum(1, 1.6 * dark))  # keeps the letters readable on bright walls
    alpha = ink.max(2, keepdims=True) / 255.0 * weight
    return np.clip(out * (1 - alpha) + ink * weight + glow * (1.6 if flash else 0.8) * weight, 0, 255).astype(np.uint8)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", required=True, help="Cutscene work directory containing storyboard.json")
    ap.add_argument("--out-ani", default="", help="Override output .ani.gz path (defaults to source_ani)")
    ap.add_argument("--preview-mp4", default="", help="Optional audio-synced preview MP4 output path")
    ap.add_argument("--compare-mp4", default="", help="Optional side-by-side 1996 Original vs Veo 16:9 audio-synced comparison MP4")
    ap.add_argument("--audio", default="", help="Optional WAV audio path (auto-syncs preview FPS to full audio duration)")
    ap.add_argument("--jpeg-quality", type=int, default=85, help="JPEG quality for 'J' chunks")
    args = ap.parse_args()

    t0 = time.time()
    work_dir = Path(args.dir)
    board = json.loads((work_dir / "storyboard.json").read_text())
    src_ani = Path(board["source_ani"])
    out_ani = Path(args.out_ani) if args.out_ani else src_ani

    # Load existing HD frames as fallback for any unreplaced shots
    orig_jpegs = []
    with gzip.open(src_ani, "rb") as gz:
        w, h, nframes, fps_milli = struct.unpack("<iiii", gz.read(16))
        while True:
            tag = gz.read(1)
            if not tag or tag == b"X":
                break
            if tag == b"J":
                jlen = struct.unpack("<i", gz.read(4))[0]
                orig_jpegs.append(gz.read(jlen))

    # Build final frame JPEG list at true 16:9 (1280x720) so MovieScreen renders full widescreen
    out_w, out_h = 1280, 720
    # Resize any fallback non-16:9 frames if mixing partial Veo shots
    if w != out_w or h != out_h:
        resized_fallback = []
        for jb in orig_jpegs:
            arr = np.frombuffer(jb, dtype=np.uint8)
            bgr = cv2.imdecode(arr, cv2.IMREAD_COLOR)
            bgr = cv2.resize(bgr, (out_w, out_h), interpolation=cv2.INTER_AREA)
            ok, buf = cv2.imencode(".jpg", bgr, [int(cv2.IMWRITE_JPEG_QUALITY), args.jpeg_quality])
            resized_fallback.append(buf.tobytes() if ok else jb)
        orig_jpegs = resized_fallback
    # Optional per-cutscene text: "typed_text": {"fonts": [<ttf>, <ttf for flashes>], "lines": [{text, x, y, size, color (BGR), streak, type, flash, hide}]}
    text = board.get("typed_text")
    fonts = [cv2.FontFace(p) for p in text["fonts"]] if text else []
    assert all(ft.getName() for ft in fonts), "font file not found"

    replaced_shots = 0
    fade_from, fade = {}, None  # tail of the previous shot, for "dissolve_to_next": [first, last]
    for s in board["shots"]:
        mp4 = work_dir / s["veo_mp4"]
        if not mp4.exists():
            continue
        start_f = s["start_frame"]
        end_f = s["end_frame"]
        count = end_f - start_f
        print(f"[VEO] {s['id']}: {mp4.name} -> frames {start_f}..{end_f} ({count} frames)", flush=True)
        bgr_frames = load_mp4_frames(mp4, count, out_w, out_h)
        tail = {}
        for offset, bgr in enumerate(bgr_frames):
            f = start_f + offset
            if f in fade_from:
                bgr = cv2.addWeighted(fade_from[f], (fade[1] - f) / (fade[1] - fade[0]), bgr, (f - fade[0]) / (fade[1] - fade[0]), 0)
            if s.get("dissolve_to_next") and f >= s["dissolve_to_next"][0]:
                tail[f] = bgr
            for line in text["lines"] if text else []:
                bgr = typed_text(bgr, f, line, fonts)
            ok, buf = cv2.imencode(".jpg", bgr, [int(cv2.IMWRITE_JPEG_QUALITY), args.jpeg_quality])
            if not ok:
                raise RuntimeError("JPEG encode failed")
            orig_jpegs[f] = buf.tobytes()
        fade_from, fade = tail, s.get("dissolve_to_next")
        replaced_shots += 1

    if replaced_shots == 0:
        print("No Veo MP4s found in 03_veo_outputs/ yet — nothing to assemble.")
        return 0

    tmp_out = out_ani.with_suffix(".tmp.ani.gz")
    with gzip.open(tmp_out, "wb", compresslevel=1) as gz:
        gz.write(struct.pack("<iiii", out_w, out_h, len(orig_jpegs), fps_milli))
        for jb in orig_jpegs:
            gz.write(b"J")
            gz.write(struct.pack("<i", len(jb)))
            gz.write(jb)
        gz.write(b"X")
    tmp_out.replace(out_ani)

    print(
        f"=== Assembled {out_ani.name}: {replaced_shots}/{len(board['shots'])} Veo shots spliced "
        f"({len(orig_jpegs)} frames, {out_ani.stat().st_size // 1024} KB) in {time.time()-t0:.1f}s ===",
        flush=True,
    )

    if args.preview_mp4:
        import subprocess
        import tempfile
        import wave
        import imageio_ffmpeg

        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
        prev_path = Path(args.preview_mp4)
        prev_path.parent.mkdir(parents=True, exist_ok=True)
        sync_fps = fps_milli / 1000.0
        if args.audio and Path(args.audio).exists():
            with wave.open(args.audio, "rb") as wf:
                aud_sec = wf.getnframes() / wf.getframerate()
            if aud_sec > 0:
                sync_fps = len(orig_jpegs) / aud_sec
        with tempfile.TemporaryDirectory() as td:
            tmp_vid = Path(td) / "prev.mp4"
            vw = cv2.VideoWriter(str(tmp_vid), cv2.VideoWriter_fourcc(*"mp4v"), sync_fps, (out_w, out_h))
            for jb in orig_jpegs:
                arr = np.frombuffer(jb, dtype=np.uint8)
                vw.write(cv2.imdecode(arr, cv2.IMREAD_COLOR))
            vw.release()
            if args.audio and Path(args.audio).exists():
                subprocess.run([
                    ffmpeg, "-y", "-i", str(tmp_vid), "-i", args.audio,
                    "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", "-c:a", "aac",
                    str(prev_path),
                ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            else:
                subprocess.run([
                    ffmpeg, "-y", "-i", str(tmp_vid),
                    "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20",
                    str(prev_path),
                ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        print(f"=== Synced preview MP4: {prev_path} ({len(orig_jpegs)/sync_fps:.2f}s @ {sync_fps:.2f}fps) ===", flush=True)

    if args.compare_mp4:
        import glob
        import io
        import subprocess
        import tempfile
        import wave
        import zipfile
        import imageio_ffmpeg

        # Auto-locate untouched 1996 original .ani.gz inside open-ig/install/open-ig-video-*.zip
        rel_entry = str(src_ani).split("assets-hd/video/")[-1]
        orig_1996_bgr = []
        for zp in sorted(glob.glob("open-ig/install/open-ig-video-*.zip")):
            with zipfile.ZipFile(zp) as zf:
                if rel_entry in zf.namelist():
                    raw = gzip.decompress(zf.read(rel_entry))
                    bio = io.BytesIO(raw)
                    ow, oh, _, _ = struct.unpack("<iiii", bio.read(16))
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
                            orig_1996_bgr.append(cv2.resize(cur, (640, 480), interpolation=cv2.INTER_NEAREST))
                    break

        if not orig_1996_bgr:
            print(f"[WARN] Could not find 1996 original '{rel_entry}' in open-ig/install/open-ig-video-*.zip — skipping compare MP4.", flush=True)
        else:
            ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
            cmp_path = Path(args.compare_mp4)
            cmp_path.parent.mkdir(parents=True, exist_ok=True)
            sync_fps = fps_milli / 1000.0
            if args.audio and Path(args.audio).exists():
                with wave.open(args.audio, "rb") as wf:
                    aud_sec = wf.getnframes() / wf.getframerate()
                if aud_sec > 0:
                    sync_fps = len(orig_jpegs) / aud_sec
            # Side-by-side canvas: Left 640x540 (4:3 1996 original) + Right 960x540 (16:9 Veo remaster) = 1600x540
            cw, ch = 1600, 540
            with tempfile.TemporaryDirectory() as td:
                tmp_vid = Path(td) / "cmp.mp4"
                vw = cv2.VideoWriter(str(tmp_vid), cv2.VideoWriter_fourcc(*"mp4v"), sync_fps, (cw, ch))
                for i, jb in enumerate(orig_jpegs):
                    canvas = np.zeros((ch, cw, 3), dtype=np.uint8)
                    ob = orig_1996_bgr[min(i, len(orig_1996_bgr) - 1)]
                    canvas[30:510, 0:640] = ob
                    rem = cv2.imdecode(np.frombuffer(jb, dtype=np.uint8), cv2.IMREAD_COLOR)
                    canvas[0:540, 640:1600] = cv2.resize(rem, (960, 540), interpolation=cv2.INTER_AREA)
                    cv2.putText(canvas, "1996 ORIGINAL (320x200)", (16, 22), cv2.FONT_HERSHEY_SIMPLEX, 0.65, (180, 210, 255), 2, cv2.LINE_AA)
                    cv2.putText(canvas, "VEO 16:9 REMASTER (1280x720)", (656, 26), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (120, 255, 180), 2, cv2.LINE_AA)
                    vw.write(canvas)
                vw.release()
                if args.audio and Path(args.audio).exists():
                    subprocess.run([
                        ffmpeg, "-y", "-i", str(tmp_vid), "-i", args.audio,
                        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", "-c:a", "aac",
                        str(cmp_path),
                    ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                else:
                    subprocess.run([
                        ffmpeg, "-y", "-i", str(tmp_vid),
                        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20",
                        str(cmp_path),
                    ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            print(f"=== Side-by-side comparison MP4: {cmp_path} ({len(orig_jpegs)/sync_fps:.2f}s @ {sync_fps:.2f}fps) ===", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())

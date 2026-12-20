#!/usr/bin/env python3
"""Track C Storyboard Builder:
Splits an Open-IG HD .ani.gz cutscene into evenly timed / scene-aligned shots,
extracts 01_originals/shot_XX.jpg, batch-remasters them to 16:9 via Nano Banana
into 02_keyframes_4k/shot_XX.png, and writes storyboard.json + PROMPTS.md.

Usage:
  python3 tools/storyboard_cutscene.py \
      --ani assets-hd/video/generic/intro/intro_3.ani.gz \
      --out video-remaster/intro_3 \
      --shot-seconds 6.5
"""

import argparse
import base64
import gzip
import json
import os
import struct
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ENV_FILE = ROOT / ".env.local"


def load_api_key() -> str:
    key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
    if key:
        return key.strip()
    for line in ENV_FILE.read_text().splitlines():
        line = line.strip()
        if "=" in line and not line.startswith("#"):
            k, v = line.split("=", 1)
            if k.strip() in {"GEMINI_API_KEY", "GOOGLE_API_KEY"} and v.strip():
                return v.strip().strip('"').strip("'")
    raise SystemExit("ERROR: GEMINI_API_KEY not found in env or .env.local")


def extract_shots(ani_path: Path, out_dir: Path, shot_seconds: float):
    orig_dir = out_dir / "01_originals"
    kf_dir = out_dir / "02_keyframes_4k"
    veo_dir = out_dir / "03_veo_outputs"
    orig_dir.mkdir(parents=True, exist_ok=True)
    kf_dir.mkdir(parents=True, exist_ok=True)
    veo_dir.mkdir(parents=True, exist_ok=True)

    frames = []
    with gzip.open(ani_path, "rb") as gz:
        w, h, nframes, fps_milli = struct.unpack("<iiii", gz.read(16))
        while True:
            tag = gz.read(1)
            if not tag or tag == b"X":
                break
            if tag == b"J":
                jlen = struct.unpack("<i", gz.read(4))[0]
                frames.append(gz.read(jlen))
            else:
                raise RuntimeError(f"Unsupported chunk {tag!r}")

    fps = fps_milli / 1000.0
    total_sec = len(frames) / fps
    shot_frames = max(16, int(round(shot_seconds * fps)))

    shots = []
    idx = 0
    shot_num = 1
    while idx < len(frames):
        end_idx = min(len(frames), idx + shot_frames)
        # If the final remainder is < 2.5s, merge it into the previous shot
        if len(frames) - end_idx < int(round(2.5 * fps)):
            end_idx = len(frames)
        # Pick representative frame 25% into the shot (avoids fade-from-black at frame 0)
        rep_idx = min(end_idx - 1, idx + max(1, (end_idx - idx) // 4))
        name = f"shot_{shot_num:02d}"
        orig_jpg = orig_dir / f"{name}.jpg"
        orig_jpg.write_bytes(frames[rep_idx])
        shots.append({
            "id": name,
            "start_frame": idx,
            "end_frame": end_idx,
            "rep_frame": rep_idx,
            "start_sec": round(idx / fps, 2),
            "end_sec": round(end_idx / fps, 2),
            "duration_sec": round((end_idx - idx) / fps, 2),
            "original_jpg": f"01_originals/{name}.jpg",
            "keyframe_4k": f"02_keyframes_4k/{name}.png",
            "veo_mp4": f"03_veo_outputs/{name}.mp4",
        })
        idx = end_idx
        shot_num += 1

    board = {
        "source_ani": str(ani_path),
        "width": w,
        "height": h,
        "total_frames": len(frames),
        "fps_milli": fps_milli,
        "fps": round(fps, 3),
        "total_sec": round(total_sec, 2),
        "shots": shots,
    }
    (out_dir / "storyboard.json").write_text(json.dumps(board, indent=2))
    print(f"Storyboard: {ani_path.name} ({total_sec:.1f}s, {len(frames)} frames) -> {len(shots)} shots", flush=True)
    return board


def remaster_keyframe(api_key: str, src_jpg: Path, dst_png: Path):
    prompt = (
        "Remaster this classic 1996 sci-fi space-opera CGI cutscene frame into a photorealistic 16:9 "
        "modern AAA movie still (Dune / Blade Runner 2049 / Mass Effect cinematography). "
        "Preserve the exact scene composition, subjects, spacecraft, planets, architecture, lighting "
        "direction, and color palette. Upgrade all 1996 low-poly flat/dithered surfaces to ultra-detailed "
        "modern cinematic CGI with realistic metallic hull plating, volumetric engine glow, deep-space "
        "starfields, atmospheric haze, and rich shadows. "
        "CRITICAL: FULL-BLEED 16:9 from top edge to bottom edge — NO black letterbox bars, NO borders, NO text."
    )
    b64 = base64.b64encode(src_jpg.read_bytes()).decode("ascii")
    payload = {
        "contents": [{"parts": [{"inlineData": {"mimeType": "image/jpeg", "data": b64}}, {"text": prompt}]}],
        "generationConfig": {"responseModalities": ["IMAGE"], "imageConfig": {"aspectRatio": "16:9"}},
    }
    req = urllib.request.Request(
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent",
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json", "x-goog-api-key": api_key},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=120) as resp:
        body = json.loads(resp.read().decode("utf-8"))
    for cand in body.get("candidates", []):
        for part in cand.get("content", {}).get("parts", []):
            inl = part.get("inlineData") or part.get("inline_data")
            if inl and inl.get("data"):
                raw = base64.b64decode(inl["data"])
                tmp = dst_png.with_suffix(".tmp.jpg")
                tmp.write_bytes(raw)
                subprocess.run(["sips", "-s", "format", "png", str(tmp), "--out", str(dst_png)], check=True, stdout=subprocess.DEVNULL)
                tmp.unlink(missing_ok=True)
                return
    raise RuntimeError(f"No image returned for {src_jpg.name}")


def write_prompts_md(board: dict, out_dir: Path):
    lines = [
        f"# `{Path(board['source_ani']).stem}` — Google Flow (Veo) Storyboard & Prompts",
        "",
        f"> **Total:** `{len(board['shots'])}` shots · `{board['total_sec']}s` (`{board['total_frames']}` frames @ `{board['fps']} fps`)",
        "",
        "## Workflow",
        "1. Open **Google Flow → Frames to Video** (Image-to-Video).",
        "2. Upload each `02_keyframes_4k/shot_XX.png` and paste the prompt below.",
        "3. Save the downloaded `.mp4` into `03_veo_outputs/shot_XX.mp4` (matching exact shot ID).",
        "4. Run the assembler to pack straight into the game:",
        "```bash",
        f"uv run --with imageio-ffmpeg --with opencv-python-headless python3 tools/assemble_cutscene.py --dir {out_dir}",
        "```",
        "",
        "---",
        "",
    ]
    for s in board["shots"]:
        lines.append(f"## `{s['id']}` ({s['start_sec']}s – {s['end_sec']}s · target `{s['duration_sec']}s`)")
        lines.append(f"- **Upload:** `{s['keyframe_4k']}` → **Save as:** `{s['veo_mp4']}`")
        lines.append(
            "> `Slow, smooth cinematic sci-fi camera motion continuing naturally from this frame. "
            "Realistic spacecraft thruster glow, drifting atmospheric haze or starfield parallax, "
            "Dune / Blade Runner 2049 cinematography, smooth 24fps film motion, no text, no abrupt cuts.`"
        )
        lines.append("")
    (out_dir / "PROMPTS.md").write_text("\n".join(lines))


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--ani", required=True, help="Source HD .ani.gz path")
    ap.add_argument("--out", required=True, help="Output work directory (e.g., video-remaster/intro_3)")
    ap.add_argument("--shot-seconds", type=float, default=6.5, help="Target seconds per Veo shot")
    ap.add_argument("--skip-remaster", action="store_true", help="Only extract originals, skip Nano Banana")
    args = ap.parse_args()

    out_dir = Path(args.out)
    board = extract_shots(Path(args.ani), out_dir, args.shot_seconds)

    if not args.skip_remaster:
        api_key = load_api_key()
        for i, s in enumerate(board["shots"], 1):
            src = out_dir / s["original_jpg"]
            dst = out_dir / s["keyframe_4k"]
            if dst.exists():
                print(f"[{i}/{len(board['shots'])}] SKIP (exists): {s['id']}", flush=True)
                continue
            remaster_keyframe(api_key, src, dst)
            print(f"[{i}/{len(board['shots'])}] OK 16:9 keyframe: {dst}", flush=True)
            time.sleep(1.0)

    write_prompts_md(board, out_dir)
    print(f"Ready! Open {out_dir / 'PROMPTS.md'} to generate Veo clips.", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())

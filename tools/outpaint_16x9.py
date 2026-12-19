#!/usr/bin/env python3
"""Outpaint the 12 hero 4:3 Open-IG backdrops to true 16:9 widescreen via Google AI Studio
+ local Apple M4 Pro Real-ESRGAN 2x GPU upscale.

Backs up every 4:3 image to assets-hd/4x3-backup/generic/ before replacing it.
"""

import argparse
import base64
import json
import os
import shutil
import struct
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
IMG_DIR = ROOT / "assets-hd" / "images" / "generic"
BACKUP_DIR = ROOT / "assets-hd" / "4x3-backup" / "generic"
OUTPAINT_RAW_DIR = ROOT / "assets-hd" / "1k-outpaint-16x9" / "generic"
REALESRGAN = ROOT / "tools" / "realesrgan" / "realesrgan-ncnn-vulkan"
MODELS_DIR = ROOT / "tools" / "realesrgan" / "models"
ENV_FILE = ROOT / ".env.local"

TARGETS = [
    ("start_1.png", "main menu deep-space sci-fi title backdrop"),
    ("start_2.png", "main menu deep-space sci-fi title backdrop"),
    ("start_3.png", "main menu deep-space sci-fi title backdrop"),
    ("flagship/bridge_level_1.png", "starship command bridge interior"),
    ("flagship/bridge_level_2.png", "starship command bridge interior"),
    ("flagship/bridge_level_3.png", "large flagship command bridge interior"),
    ("flagship/bar_level_2.png", "starship crew bar lounge interior"),
    ("flagship/bar_level_3.png", "starship crew bar lounge interior"),
    ("flagship/cabin_level_1.png", "starship captain cabin interior"),
    ("flagship/cabin_level_2.png", "starship captain cabin interior"),
    ("flagship/cabin_level_3.png", "starship admiral cabin interior"),
    ("flagship/diplomacy_normal.png", "starship diplomacy conference room interior"),
]

MODEL_FALLBACKS = [
    "gemini-2.5-flash-image",
    "gemini-2.5-flash-image-preview",
    "nano-banana-pro-preview",
    "gemini-3-pro-image-preview",
]


def load_api_key() -> str:
    key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
    if key:
        return key.strip()
    if ENV_FILE.exists():
        for line in ENV_FILE.read_text().splitlines():
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            if k.strip() in {"GEMINI_API_KEY", "GOOGLE_API_KEY"} and v.strip():
                return v.strip().strip('"').strip("'")
    raise SystemExit("ERROR: GEMINI_API_KEY not found in env or .env.local")


def png_dims(path: Path) -> tuple[int, int]:
    with path.open("rb") as f:
        hdr = f.read(24)
    return struct.unpack(">II", hdr[16:24])


def build_prompt(scene_desc: str) -> str:
    return (
        f"Seamlessly outpaint this 4:3 {scene_desc} horizontally into a FULL-BLEED 16:9 widescreen "
        "ultra-high-resolution modern AAA sci-fi CGI frame. "
        "CRITICAL CONSTRAINTS: "
        "(1) FILL 100% OF THE CANVAS FROM THE VERY TOP PIXEL TO THE VERY BOTTOM PIXEL AND LEFT EDGE TO RIGHT EDGE. "
        "ABSOLUTELY NO black letterbox bars, NO cinemascope black stripes at top or bottom, NO black borders anywhere. "
        "(2) Keep the ENTIRE original 4:3 image spanning 100% of the vertical height in the center 75% of the frame — "
        "do NOT shrink it vertically, do NOT crop or shift any central console, radar table, chair, door, window, or prop. "
        "(3) ONLY extend the left and right sides outward to fill the 16:9 canvas with matching sci-fi architecture, "
        "bulkheads, side consoles, lighting, and deep-space starfields. Zero text or UI overlays."
    )


def call_gemini_outpaint(api_key: str, model: str, src_png: Path, prompt: str) -> tuple[bytes, str]:
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
    # Downscale 2304x1728 to 1024px wide temp JPEG/PNG for fast upload if needed, or send PNG directly
    tmp_in = src_png.with_suffix(".upload.jpg")
    subprocess.run(
        ["sips", "-Z", "1280", "-s", "format", "jpeg", "-s", "formatOptions", "92", str(src_png), "--out", str(tmp_in)],
        check=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    try:
        img_b64 = base64.b64encode(tmp_in.read_bytes()).decode("ascii")
    finally:
        tmp_in.unlink(missing_ok=True)

    payload = {
        "contents": [
            {
                "parts": [
                    {"inlineData": {"mimeType": "image/jpeg", "data": img_b64}},
                    {"text": prompt},
                ]
            }
        ],
        "generationConfig": {
            "responseModalities": ["IMAGE"],
            "imageConfig": {
                "aspectRatio": "16:9",
            },
        },
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "Content-Type": "application/json",
            "x-goog-api-key": api_key,
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=120) as resp:
        body = json.loads(resp.read().decode("utf-8"))

    for cand in body.get("candidates", []):
        for part in cand.get("content", {}).get("parts", []):
            inline = part.get("inlineData") or part.get("inline_data")
            if inline and inline.get("data"):
                mime = inline.get("mimeType") or inline.get("mime_type") or "image/png"
                return base64.b64decode(inline["data"]), mime

    raise RuntimeError(f"No image in response: {json.dumps(body)[:400]}")


def save_and_upscale(raw_bytes: bytes, mime: str, rel: str) -> str:
    raw_png = OUTPAINT_RAW_DIR / rel
    final_png = IMG_DIR / rel
    raw_png.parent.mkdir(parents=True, exist_ok=True)
    final_png.parent.mkdir(parents=True, exist_ok=True)

    ext = ".jpg" if "jpeg" in mime or "jpg" in mime else ".png"
    tmp_path = raw_png.with_suffix(f".tmp{ext}")
    tmp_path.write_bytes(raw_bytes)
    if ext != ".png":
        subprocess.run(
            ["sips", "-s", "format", "png", str(tmp_path), "--out", str(raw_png)],
            check=True,
            stdout=subprocess.DEVNULL,
        )
        tmp_path.unlink(missing_ok=True)
    else:
        tmp_path.replace(raw_png)

    w, h = png_dims(raw_png)
    if w >= 2500:
        shutil.copy2(raw_png, final_png)
        return f"native {w}x{h} (aspect={w/h:.3f})"

    subprocess.run(
        [
            str(REALESRGAN),
            "-i", str(raw_png),
            "-o", str(final_png),
            "-n", "realesr-animevideov3-x2",
            "-s", "2",
            "-f", "png",
            "-m", str(MODELS_DIR),
        ],
        check=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    fw, fh = png_dims(final_png)
    return f"{w}x{h} -> 2x GPU {fw}x{fh} (aspect={fw/fh:.3f})"


def main() -> int:
    parser = argparse.ArgumentParser(description="Outpaint 12 hero Open-IG backdrops to 16:9")
    parser.add_argument("--model", default="", help="Specific Gemini image model ID")
    parser.add_argument("--limit", type=int, default=0, help="Max items to process (0 = all)")
    parser.add_argument("--delay", type=float, default=1.5, help="Seconds between calls")
    parser.add_argument("--force", action="store_true", help="Re-process even if already 16:9")
    parser.add_argument("--only", default="", help="Comma-separated relative paths to process")
    args = parser.parse_args()

    api_key = load_api_key()
    models_to_try = [args.model] if args.model else MODEL_FALLBACKS
    active_model = None
    only_set = {s.strip() for s in args.only.split(",") if s.strip()} if args.only else None

    processed = 0
    for rel, desc in TARGETS:
        if only_set and rel not in only_set:
            continue
        final_png = IMG_DIR / rel
        backup_png = BACKUP_DIR / rel
        if not final_png.exists():
            print(f"[SKIP] Missing {rel}")
            continue
        w, h = png_dims(final_png)
        if not args.force and (w / h) > 1.65:
            print(f"[DONE] {rel} already 16:9 ({w}x{h})")
            continue

        # Preserve 4:3 backup once
        if not backup_png.exists():
            backup_png.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(final_png, backup_png)

        src = backup_png
        prompt = build_prompt(desc)
        raw_bytes = None
        mime = None
        last_err = None

        candidates = [active_model] if active_model else models_to_try
        for m in candidates:
            try:
                raw_bytes, mime = call_gemini_outpaint(api_key, m, src, prompt)
                active_model = m
                break
            except urllib.error.HTTPError as e:
                err_body = e.read().decode("utf-8", errors="ignore")[:250]
                last_err = f"HTTP {e.code} ({m}): {err_body}"
                if e.code in (400, 404):
                    continue
                raise SystemExit(last_err)
            except Exception as e:
                last_err = f"{m}: {e}"
                continue

        if raw_bytes is None:
            raise SystemExit(f"FAILED on {rel}: {last_err}")

        info = save_and_upscale(raw_bytes, mime, rel)
        processed += 1
        print(f"[OK {processed}] {rel} ({active_model}) -> {info}", flush=True)

        if args.limit and processed >= args.limit:
            break
        time.sleep(args.delay)

    print(f"Finished: {processed} hero backdrops outpainted to 16:9.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

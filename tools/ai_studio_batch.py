#!/usr/bin/env python3
"""Batch-remaster remaining Open-IG hero screens via Google AI Studio (Gemini REST API)
+ local Apple M4 Pro Real-ESRGAN 2x 4K upscale. Zero external pip dependencies.

Usage:
    # 1. Put GEMINI_API_KEY=... in .env.local (or export GEMINI_API_KEY=...)
    # 2. Test 1 image first:
    python3 tools/ai_studio_batch.py --limit 1
    # 3. Run all remaining pending items:
    python3 tools/ai_studio_batch.py
"""

import argparse
import base64
import json
import os
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
QUEUE_PATH = ROOT / "tools" / "nano_banana_queue.json"
ORIG_DIR = ROOT / "assets-hd" / "1k-originals" / "generic"
OUT_DIR = ROOT / "assets-hd" / "images" / "generic"
REALESRGAN = ROOT / "tools" / "realesrgan" / "realesrgan-ncnn-vulkan"
MODELS_DIR = ROOT / "tools" / "realesrgan" / "models"
ENV_FILE = ROOT / ".env.local"

CATEGORY_PROMPTS = {
    "bar": (
        "Remaster this classic 1996 sci-fi game still into a crisp, ultra-high-resolution "
        "(4:3 aspect ratio) modern AAA cinematic CGI frame (Mass Effect / Blade Runner quality). "
        "Strict fidelity to the reference image: preserve the exact room architecture, camera angle, "
        "character likenesses, facial expressions, head tilts, hand positions, uniform colors/patterns, "
        "lighting direction, and all background consoles, doors, viewports, and props so clickable regions "
        "remain pixel-aligned. Upgrade from 1996 low-poly 256-color dithered CGI to photorealistic modern "
        "CGI: realistic human skin, hair, glasses reflections, natural hands, tailored matte fabric and "
        "leather uniforms, brushed metal and glass surfaces, subtle volumetric lighting, smooth tonal "
        "gradients, zero dithering, zero color banding, zero grain noise, and no text or UI overlays."
    ),
    "battlefinish": (
        "Remaster this classic 1996 sci-fi space strategy game battle-result screen into a crisp, "
        "ultra-high-resolution (4:3 aspect ratio) modern AAA cinematic CGI render (Mass Effect / Dune quality). "
        "Strict fidelity to the reference image: preserve the exact scene composition, camera perspective, "
        "starships, planets, explosions, wreckage, characters, color palette, and lighting direction. "
        "Upgrade from 1996 low-poly 256-color dithered CGI to photorealistic modern cinematic CGI: detailed "
        "hull plating, realistic metallic speculars, volumetric engine glow, nebulae/starfields, dramatic "
        "lighting, smooth gradients, zero dithering, zero banding, zero grain noise, and no text or UI overlays."
    ),
    "flagship": (
        "Remaster this classic 1996 sci-fi starship interior room backdrop into a crisp, ultra-high-resolution "
        "(4:3 aspect ratio) modern AAA cinematic CGI render (Mass Effect / Alien: Isolation quality). "
        "Strict fidelity to the reference image: preserve the exact room architecture, perspective, "
        "lighting direction, and exact placement of every door, console, monitor, chair, corridor, and prop "
        "so in-game clickable hotspots remain perfectly aligned. Upgrade from 1996 low-poly 256-color dithered "
        "CGI to photorealistic modern sci-fi architecture: brushed metal bulkheads, glass displays with abstract "
        "unreadable telemetry, subtle reflections, atmospheric lighting, smooth gradients, zero dithering, "
        "zero banding, zero grain noise, and no readable text or UI overlays."
    ),
    "database_ship_map": (
        "Remaster this classic 1996 sci-fi starship deck schematic / cutaway map into a crisp, "
        "ultra-high-resolution (4:3 aspect ratio) modern AAA holographic/technical sci-fi blueprint CGI render. "
        "Strict fidelity to the reference image: preserve the exact ship silhouette, room layout, deck lines, "
        "corridors, and spatial placement of every room and marker so clickable map regions remain perfectly "
        "aligned. Upgrade from 1996 low-res dithered graphics to razor-sharp modern sci-fi technical CGI with "
        "clean glowing lines, metallic/holographic shading, smooth gradients, zero dithering, zero banding, "
        "and no garbled text."
    ),
    "database_portrait": (
        "Remaster this classic 1996 sci-fi alien encyclopedia portrait into a crisp, ultra-high-resolution "
        "(3:2 landscape) modern AAA cinematic CGI render. Pure SOLID BLACK (#000000) background with zero "
        "vignette or clutter. Strict fidelity to the reference image: preserve the exact pose, silhouette, "
        "facial/cranial anatomy, armor/clothing, and color palette. Realistic organic skin/chitin/metal "
        "textures, crisp studio rim lighting, zero dithering or banding, no text."
    ),
    "backdrop": (
        "Remaster this classic 1996 sci-fi game screen into a crisp, ultra-high-resolution modern AAA "
        "cinematic CGI render. Strict fidelity to the reference image: preserve the exact composition, "
        "perspective, color palette, lighting direction, and placement of all elements. Photorealistic "
        "materials, smooth tonal gradients, zero dithering, zero banding, zero grain noise, and no text "
        "or UI overlays."
    ),
}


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
    raise SystemExit(
        "ERROR: GEMINI_API_KEY not found. Set GEMINI_API_KEY in env or in .env.local."
    )


def call_gemini_image(api_key: str, model: str, src_png: Path, prompt: str, aspect: str) -> tuple[bytes, str]:
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
    img_b64 = base64.b64encode(src_png.read_bytes()).decode("ascii")
    payload = {
        "contents": [
            {
                "parts": [
                    {"inlineData": {"mimeType": "image/png", "data": img_b64}},
                    {"text": prompt},
                ]
            }
        ],
        "generationConfig": {
            "responseModalities": ["IMAGE"],
            "imageConfig": {
                "aspectRatio": aspect,
            },
        },
    }
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=data,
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

    raise RuntimeError(f"No image returned in response: {json.dumps(body)[:500]}")


def get_width(png_path: Path) -> int:
    out = subprocess.check_output(["sips", "-g", "pixelWidth", str(png_path)], text=True)
    for line in out.splitlines():
        if "pixelWidth:" in line:
            return int(line.split(":")[1].strip())
    return 0


def save_and_upscale(raw_bytes: bytes, mime: str, rel: str, skip_upscale: bool) -> str:
    archive_png = ORIG_DIR / rel
    final_png = OUT_DIR / rel
    archive_png.parent.mkdir(parents=True, exist_ok=True)
    final_png.parent.mkdir(parents=True, exist_ok=True)

    ext = ".jpg" if "jpeg" in mime or "jpg" in mime else ".png"
    tmp_path = archive_png.with_suffix(f".tmp{ext}")
    tmp_path.write_bytes(raw_bytes)

    if ext != ".png":
        subprocess.run(
            ["sips", "-s", "format", "png", str(tmp_path), "--out", str(archive_png)],
            check=True,
            stdout=subprocess.DEVNULL,
        )
        tmp_path.unlink(missing_ok=True)
    else:
        tmp_path.replace(archive_png)

    width = get_width(archive_png)
    if skip_upscale or width >= 2000:
        shutil.copy2(archive_png, final_png)
        return f"native {width}px"

    subprocess.run(
        [
            str(REALESRGAN),
            "-i", str(archive_png),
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
    return f"1K({width}px) -> 2x GPU({width * 2}px)"


def main() -> int:
    parser = argparse.ArgumentParser(description="Batch remaster Open-IG hero screens via AI Studio API")
    parser.add_argument("--model", default="gemini-nano-banana-3", help="Gemini image model ID")
    parser.add_argument("--limit", type=int, default=0, help="Max items to process (0 = all pending)")
    parser.add_argument("--delay", type=float, default=1.5, help="Seconds between requests")
    parser.add_argument("--skip-upscale", action="store_true", help="Skip Real-ESRGAN 2x pass")
    args = parser.parse_args()

    api_key = load_api_key()
    data = json.loads(QUEUE_PATH.read_text())
    items = data["items"]
    pending = [it for it in items if it["status"] == "pending"]
    if not pending:
        print("All items in nano_banana_queue.json are already done!")
        return 0

    to_run = pending[: args.limit] if args.limit > 0 else pending
    print(f"Starting AI Studio batch: {len(to_run)} of {len(pending)} pending item(s) | model={args.model}")

    completed = 0
    for idx, item in enumerate(to_run, 1):
        rel = item["rel"]
        src_png = ROOT / item["src"]
        cat = item.get("category", "backdrop")
        aspect = item.get("aspect", "4:3")
        prompt = CATEGORY_PROMPTS.get(cat, CATEGORY_PROMPTS["backdrop"])

        t0 = time.time()
        print(f"[{idx}/{len(to_run)}] {rel} ({cat}, {aspect})...", end=" ", flush=True)

        raw_bytes = None
        mime = "image/png"
        for attempt in range(1, 5):
            try:
                raw_bytes, mime = call_gemini_image(api_key, args.model, src_png, prompt, aspect)
                break
            except urllib.error.HTTPError as e:
                err_body = e.read().decode("utf-8", errors="replace")
                if e.code in {429, 500, 503} and attempt < 4:
                    wait_s = 10 * attempt
                    print(f"HTTP {e.code} (retry in {wait_s}s)...", end=" ", flush=True)
                    time.sleep(wait_s)
                    continue
                print(f"FAILED HTTP {e.code}: {err_body[:400]}")
                return 1
            except Exception as e:
                if attempt < 4:
                    wait_s = 5 * attempt
                    print(f"ERR ({e}, retry in {wait_s}s)...", end=" ", flush=True)
                    time.sleep(wait_s)
                    continue
                print(f"FAILED: {e}")
                return 1

        size_note = save_and_upscale(raw_bytes, mime, rel, args.skip_upscale)
        item["status"] = "done"
        QUEUE_PATH.write_text(json.dumps(data, indent=2) + "\n")
        completed += 1
        print(f"OK ({size_note}, {time.time() - t0:.1f}s)")

        if idx < len(to_run) and args.delay > 0:
            time.sleep(args.delay)

    done_total = sum(1 for it in items if it["status"] == "done")
    rem_total = len(items) - done_total
    print(f"\nBatch complete: +{completed} done | Queue: {done_total} done, {rem_total} pending.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

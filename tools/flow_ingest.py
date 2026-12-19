#!/usr/bin/env python3
"""Ingest downloaded Google Flow / AI Studio Nano Banana renders from assets-hd/flow-inbox/.

Usage:
    python3 tools/flow_ingest.py

Any image in assets-hd/flow-inbox/ whose filename contains a pending item's stem
(e.g. `doctor_400.jpg`, `doctor_400_flow.png`) is:
  1. Converted to PNG and archived to assets-hd/1k-originals/generic/<rel>
  2. Installed into assets-hd/images/generic/<rel> (2x GPU-upscaled via Real-ESRGAN
     if width < 2000px; used directly as native 2K+ PNG if width >= 2000px)
  3. Marked "done" in tools/nano_banana_queue.json
  4. Moved to assets-hd/flow-inbox/processed/
"""

import json
import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
QUEUE_PATH = ROOT / "tools" / "nano_banana_queue.json"
INBOX = ROOT / "assets-hd" / "flow-inbox"
PROCESSED = INBOX / "processed"
ORIG_DIR = ROOT / "assets-hd" / "1k-originals" / "generic"
OUT_DIR = ROOT / "assets-hd" / "images" / "generic"
REALESRGAN = ROOT / "tools" / "realesrgan" / "realesrgan-ncnn-vulkan"
MODELS = ROOT / "tools" / "realesrgan" / "models"


def get_width(png_path: Path) -> int:
    out = subprocess.check_output(
        ["sips", "-g", "pixelWidth", str(png_path)], text=True
    )
    for line in out.splitlines():
        if "pixelWidth:" in line:
            return int(line.split(":")[1].strip())
    return 0


def main() -> int:
    INBOX.mkdir(parents=True, exist_ok=True)
    PROCESSED.mkdir(parents=True, exist_ok=True)

    data = json.loads(QUEUE_PATH.read_text())
    items = data["items"]
    by_stem = {Path(it["rel"]).stem: it for it in items}

    candidates = sorted(
        p for p in INBOX.iterdir()
        if p.is_file() and p.suffix.lower() in {".png", ".jpg", ".jpeg", ".webp"}
    )
    if not candidates:
        print(f"No images found in {INBOX}")
        return 0

    ingested = 0
    for src in candidates:
        matched_item = None
        lower_name = src.stem.lower()
        # Longest stem match first to avoid partial collisions
        for stem in sorted(by_stem.keys(), key=len, reverse=True):
            if stem.lower() in lower_name:
                matched_item = by_stem[stem]
                break
        if not matched_item:
            print(f"[SKIP] Could not match {src.name} to any queue item")
            continue

        rel = matched_item["rel"]
        archive_png = ORIG_DIR / rel
        final_png = OUT_DIR / rel
        archive_png.parent.mkdir(parents=True, exist_ok=True)
        final_png.parent.mkdir(parents=True, exist_ok=True)

        subprocess.run(
            ["sips", "-s", "format", "png", str(src), "--out", str(archive_png)],
            check=True,
            stdout=subprocess.DEVNULL,
        )
        width = get_width(archive_png)
        if width >= 2000:
            shutil.copy2(archive_png, final_png)
            mode = f"native 2K+ ({width}px)"
        else:
            subprocess.run(
                [
                    str(REALESRGAN),
                    "-i", str(archive_png),
                    "-o", str(final_png),
                    "-n", "realesr-animevideov3-x2",
                    "-s", "2",
                    "-f", "png",
                    "-m", str(MODELS),
                ],
                check=True,
            )
            mode = f"2x GPU ({width}px -> {width * 2}px)"

        matched_item["status"] = "done"
        shutil.move(str(src), str(PROCESSED / src.name))
        ingested += 1
        print(f"[OK] {rel} ({mode})")

    QUEUE_PATH.write_text(json.dumps(data, indent=2) + "\n")
    done_count = sum(1 for it in items if it["status"] == "done")
    pending_count = len(items) - done_count
    print(f"\nIngested {ingested} image(s). Queue: {done_count} done, {pending_count} pending.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

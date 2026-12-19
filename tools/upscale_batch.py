#!/usr/bin/env python3
"""
Reusable local GPU upscaler (Real-ESRGAN on Apple Silicon Metal).
Usage:
  python3 tools/upscale_batch.py --phase1-2x         # Upscale 1K Nano Banana images in assets-hd/images to 2x (4K-class)
  python3 tools/upscale_batch.py --phase1-interim    # Batch-upscale remaining Phase 1 backdrops (bar, battlefinish, flagship, database) at 2x without overwriting Nano Banana masters
  python3 tools/upscale_batch.py --phase2-inventions # Batch-upscale Phase 2 static invention cards (*_large, *_huge, *_wired, *_small) at 2x
  python3 tools/upscale_batch.py --phase2-combat     # Batch-upscale remaining Phase 2 combat sprites (*_rotate, *_matrix, *_1-4, *_tiny, etc.) at 2x
  python3 tools/upscale_batch.py --phase3-starmap    # Batch-upscale Phase 3 starmap planets + background + singleplayer/campaign backdrops at 2x
  python3 tools/upscale_batch.py --phase4-colony     # Batch-upscale Phase 4 isometric colony tiles (buildings, phases, roads, surfaces) at 2x
  python3 tools/upscale_batch.py --phase5-localized  # Batch-upscale Phase 5 localized UI buttons across all 6 languages at 2x
  python3 tools/upscale_batch.py --phase-remaining   # Batch-upscale all remaining safe non-video PNGs (colony *_mini, cursors, fire/smoke, UI/tactical sprites) at 2x
"""
import argparse
import shutil
import subprocess
import time
from pathlib import Path

ROOT = Path("/Users/kovacslorant/Projects/imperiums-galactica")
BIN = ROOT / "tools/realesrgan/realesrgan-ncnn-vulkan"
MODELS = ROOT / "tools/realesrgan/models"
SRC_IMAGES = ROOT / "open-ig/images"
HD_IMAGES = ROOT / "assets-hd/images"
BACKUP_1K = ROOT / "assets-hd/1k-originals"

def get_dims(p: Path):
    out = subprocess.check_output(["sips", "-g", "pixelWidth", "-g", "pixelHeight", str(p)], text=True)
    w = h = 0
    for line in out.splitlines():
        if "pixelWidth:" in line:
            w = int(line.split(":")[1].strip())
        elif "pixelHeight:" in line:
            h = int(line.split(":")[1].strip())
    return w, h

def upscale_phase1_2x():
    count = 0
    for p in sorted(HD_IMAGES.rglob("*.png")):
        if "colony/" in str(p):
            continue
        w, h = get_dims(p)
        if w >= 2000:
            print(f"SKIP (already >=2K): {p.relative_to(HD_IMAGES)} ({w}x{h})")
            continue
        rel = p.relative_to(HD_IMAGES)
        bkp = BACKUP_1K / rel
        bkp.parent.mkdir(parents=True, exist_ok=True)
        if not bkp.exists():
            shutil.copy2(p, bkp)
        tmp = p.with_suffix(".2x.tmp.png")
        subprocess.run([
            str(BIN), "-i", str(bkp), "-o", str(tmp),
            "-n", "realesr-animevideov3-x2", "-s", "2", "-m", str(MODELS)
        ], check=True)
        tmp.replace(p)
        nw, nh = get_dims(p)
        print(f"OK 2x: {rel} ({w}x{h} -> {nw}x{nh})")
        count += 1
    print(f"\nUpscaled {count} Phase 1 assets to 2x (4K-class).")

def upscale_phase4_colony():
    t0 = time.time()
    colony_src = SRC_IMAGES / "generic/colony"
    colony_dst = HD_IMAGES / "generic/colony"
    total = 0
    removed = 0
    for group in ("buildings", "phases", "roads", "surfaces"):
        g_src = colony_src / group
        for sub in sorted(g_src.iterdir()):
            if not sub.is_dir():
                continue
            dst_sub = colony_dst / group / sub.name
            dst_sub.mkdir(parents=True, exist_ok=True)
            in_files = [f for f in sub.iterdir() if f.is_file() and f.suffix.lower() == ".png"]
            if not in_files:
                continue
            print(f"Batch 2x: colony/{group}/{sub.name} ({len(in_files)} files)...", flush=True)
            subprocess.run([
                str(BIN), "-i", str(sub), "-o", str(dst_sub),
                "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
                "-j", "2:4:2", "-m", str(MODELS)
            ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            # Remove non-isometric-tile thumbnails/backdrops so sidebar UI stays aligned
            for out_f in list(dst_sub.iterdir()):
                if out_f.name.endswith("_mini.png") or out_f.name.startswith("equipment_"):
                    out_f.unlink()
                    removed += 1
                elif out_f.suffix.lower() == ".png":
                    total += 1
    elapsed = time.time() - t0
    print(f"\nPhase 4 colony 2x complete: {total} isometric tiles upscaled ({removed} sidebar/equipment skipped) in {elapsed:.1f}s.")

def upscale_phase2_inventions():
    t0 = time.time()
    inv_src = SRC_IMAGES / "generic/inventions"
    inv_dst = HD_IMAGES / "generic/inventions"
    allowed_suffixes = ("_large.png", "_huge.png", "_wired.png", "_small.png")
    total = 0
    skipped = 0
    for group in ("buildings", "equipments", "spaceships", "weapons"):
        g_src = inv_src / group
        if not g_src.exists():
            continue
        for sub in sorted(g_src.iterdir()):
            if not sub.is_dir():
                continue
            dst_sub = inv_dst / group / sub.name
            dst_sub.mkdir(parents=True, exist_ok=True)
            in_files = [f for f in sub.iterdir() if f.is_file() and f.suffix.lower() == ".png"]
            if not in_files:
                continue
            print(f"Batch 2x: inventions/{group}/{sub.name} ({len(in_files)} files)...", flush=True)
            subprocess.run([
                str(BIN), "-i", str(sub), "-o", str(dst_sub),
                "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
                "-j", "2:4:2", "-m", str(MODELS)
            ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            for out_f in list(dst_sub.iterdir()):
                if out_f.suffix.lower() != ".png":
                    continue
                if out_f.name.lower().endswith(allowed_suffixes):
                    total += 1
                else:
                    out_f.unlink()
                    skipped += 1
    elapsed = time.time() - t0
    print(f"\nPhase 2 inventions 2x complete: {total} tech/ship cards upscaled ({skipped} sprite matrices/icons skipped) in {elapsed:.1f}s.")

def upscale_phase3_starmap():
    t0 = time.time()
    total = 0
    # 1. All 91 rotating planet strips in starmap/planets/
    p_src = SRC_IMAGES / "generic/starmap/planets"
    p_dst = HD_IMAGES / "generic/starmap/planets"
    p_dst.mkdir(parents=True, exist_ok=True)
    in_files = [f for f in p_src.iterdir() if f.is_file() and f.suffix.lower() == ".png"]
    print(f"Batch 2x: starmap/planets ({len(in_files)} files)...", flush=True)
    subprocess.run([
        str(BIN), "-i", str(p_src), "-o", str(p_dst),
        "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
        "-j", "2:4:2", "-m", str(MODELS)
    ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    total += len(in_files)

    # 2. Starmap background + singleplayer/campaign backdrops
    singles = [
        "generic/starmap/background.png",
        "generic/difficulty_1.png",
        "generic/difficulty_2.png",
        "generic/campaign/main/main_campaign_image.png",
    ]
    for rel in singles:
        s = SRC_IMAGES / rel
        if not s.exists():
            continue
        d = HD_IMAGES / rel
        d.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run([
            str(BIN), "-i", str(s), "-o", str(d),
            "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
            "-m", str(MODELS)
        ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        print(f"OK 2x: {rel}", flush=True)
        total += 1
    print(f"\nPhase 3 starmap/singleplayer 2x complete: {total} assets upscaled in {time.time() - t0:.1f}s.")

def upscale_phase5_localized():
    t0 = time.time()
    total = 0
    for lang in ("de", "en", "es", "fr", "hu", "ru"):
        l_src = SRC_IMAGES / lang
        if not l_src.exists():
            continue
        # Root files in lang/
        root_pngs = [f for f in l_src.iterdir() if f.is_file() and f.suffix.lower() == ".png"]
        if root_pngs:
            l_dst = HD_IMAGES / lang
            l_dst.mkdir(parents=True, exist_ok=True)
            for f in root_pngs:
                subprocess.run([
                    str(BIN), "-i", str(f), "-o", str(l_dst / f.name),
                    "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
                    "-m", str(MODELS)
                ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                total += 1
        # Subdirectories in lang/ (colony, database, equipment, flagship, info, research, spacewar, starmap)
        for sub in sorted(l_src.iterdir()):
            if not sub.is_dir():
                continue
            in_files = [f for f in sub.iterdir() if f.is_file() and f.suffix.lower() == ".png"]
            if not in_files:
                continue
            dst_sub = HD_IMAGES / lang / sub.name
            dst_sub.mkdir(parents=True, exist_ok=True)
            subprocess.run([
                str(BIN), "-i", str(sub), "-o", str(dst_sub),
                "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
                "-j", "2:4:2", "-m", str(MODELS)
            ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            total += len(in_files)
        print(f"OK 2x: localized UI [{lang}] complete", flush=True)
    print(f"\nPhase 5 localized UI 2x complete: {total} buttons upscaled across 6 languages in {time.time() - t0:.1f}s.")

def upscale_phase1_interim():
    t0 = time.time()
    total = 0
    skipped_existing = 0

    def run_single(src: Path, dst: Path):
        nonlocal total, skipped_existing
        if dst.exists():
            skipped_existing += 1
            return
        dst.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run([
            str(BIN), "-i", str(src), "-o", str(dst),
            "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
            "-m", str(MODELS)
        ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        total += 1

    # 1. bar/ (all remaining)
    for f in sorted((SRC_IMAGES / "generic/bar").glob("*.png")):
        run_single(f, HD_IMAGES / "generic/bar" / f.name)
    print(f"OK 2x: bar/ (total so far: {total}, preserved Nano Banana: {skipped_existing})", flush=True)

    # 2. battlefinish/ (all 34)
    for f in sorted((SRC_IMAGES / "generic/battlefinish").glob("*.png")):
        run_single(f, HD_IMAGES / "generic/battlefinish" / f.name)
    print(f"OK 2x: battlefinish/ (total so far: {total})", flush=True)

    # 3. database/ (remaining portraits + ship maps; skip raw UI chrome)
    skip_db = {"arrow_updown.png", "database_textpanel.png", "picture_edge.png"}
    for f in sorted((SRC_IMAGES / "generic/database").iterdir()):
        if not f.is_file() or f.suffix.lower() != ".png" or f.name in skip_db:
            continue
        dst_name = f.stem + ".png"
        run_single(f, HD_IMAGES / "generic/database" / dst_name)
    print(f"OK 2x: database/ (total so far: {total})", flush=True)

    # 4. flagship/ (24 full-screen 640x442 backdrops; skip small icons)
    for f in sorted((SRC_IMAGES / "generic/flagship").glob("*.png")):
        w, h = get_dims(f)
        if w >= 600:
            run_single(f, HD_IMAGES / "generic/flagship" / f.name)
    print(f"OK 2x: flagship/ backdrops (total: {total}, preserved existing: {skipped_existing}) in {time.time() - t0:.1f}s.", flush=True)

def upscale_phase2_combat():
    t0 = time.time()
    inv_src = SRC_IMAGES / "generic/inventions"
    inv_dst = HD_IMAGES / "generic/inventions"
    total = 0
    for group in ("buildings", "equipments", "spaceships", "weapons"):
        g_src = inv_src / group
        if not g_src.exists():
            continue
        for sub in sorted(g_src.iterdir()):
            if not sub.is_dir():
                continue
            dst_sub = inv_dst / group / sub.name
            dst_sub.mkdir(parents=True, exist_ok=True)
            missing = [f for f in sub.iterdir() if f.is_file() and f.suffix.lower() == ".png" and not (dst_sub / f.name).exists()]
            if not missing:
                continue
            # Stage only missing files into a temp dir so we don't re-upscale existing cards
            tmp_in = dst_sub / "_tmp_in"
            tmp_in.mkdir(exist_ok=True)
            for f in missing:
                shutil.copy2(f, tmp_in / f.name)
            print(f"Batch 2x: inventions/{group}/{sub.name} ({len(missing)} combat sprites)...", flush=True)
            subprocess.run([
                str(BIN), "-i", str(tmp_in), "-o", str(dst_sub),
                "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
                "-j", "2:4:2", "-m", str(MODELS)
            ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            shutil.rmtree(tmp_in)
            total += len(missing)
    print(f"\nPhase 2 combat sprites 2x complete: {total} sprites upscaled in {time.time() - t0:.1f}s.")

def upscale_remaining():
    t0 = time.time()
    skip_exact = {
        "generic/charset.png",
        "generic/open-ig-youtube.png",
        "generic/open-ig-logo.png",
        "generic/open-ig-textlogo.png",
    }
    skip_substrings = (
        "_fill.png",
        "scrollbar_",
        "scrollknob_",
        "statusbar_",
        "equipment_cratered",
        "equipment_desert",
        "equipment_frozen",
        "equipment_liquid",
        "equipment_neptoplasm",
        "equipment_rocky",
        "picture_edge",
        "panel_vertical_separator",
    )
    # Group missing safe PNGs by parent folder for fast GPU batching
    from collections import defaultdict
    by_dir = defaultdict(list)
    skipped = 0
    for src in sorted(SRC_IMAGES.rglob("*.png")):
        rel = str(src.relative_to(SRC_IMAGES))
        dst = HD_IMAGES / rel
        if dst.exists():
            continue
        if rel in skip_exact or any(s in rel for s in skip_substrings):
            skipped += 1
            continue
        # Skip 1-2px thin border/line strips
        w, h = get_dims(src)
        if w <= 4 or h <= 4:
            skipped += 1
            continue
        by_dir[src.parent].append((src, dst))

    total = 0
    for parent, items in sorted(by_dir.items()):
        rel_dir = parent.relative_to(SRC_IMAGES)
        dst_dir = HD_IMAGES / rel_dir
        dst_dir.mkdir(parents=True, exist_ok=True)
        tmp_in = dst_dir / "_tmp_rem_in"
        tmp_in.mkdir(exist_ok=True)
        for src, _ in items:
            shutil.copy2(src, tmp_in / src.name)
        print(f"Batch 2x: {rel_dir} ({len(items)} files)...", flush=True)
        subprocess.run([
            str(BIN), "-i", str(tmp_in), "-o", str(dst_dir),
            "-n", "realesr-animevideov3-x2", "-s", "2", "-f", "png",
            "-j", "2:4:2", "-m", str(MODELS)
        ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        shutil.rmtree(tmp_in)
        total += len(items)
    print(f"\nRemaining non-video PNGs 2x complete: {total} upscaled ({skipped} font/chrome/NASA skipped) in {time.time() - t0:.1f}s.")

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--phase1-2x", action="store_true")
    ap.add_argument("--phase1-interim", action="store_true")
    ap.add_argument("--phase2-inventions", action="store_true")
    ap.add_argument("--phase2-combat", action="store_true")
    ap.add_argument("--phase3-starmap", action="store_true")
    ap.add_argument("--phase4-colony", action="store_true")
    ap.add_argument("--phase5-localized", action="store_true")
    ap.add_argument("--phase-remaining", action="store_true")
    args = ap.parse_args()
    if args.phase1_2x:
        upscale_phase1_2x()
    if args.phase1_interim:
        upscale_phase1_interim()
    if args.phase2_inventions:
        upscale_phase2_inventions()
    if args.phase2_combat:
        upscale_phase2_combat()
    if args.phase3_starmap:
        upscale_phase3_starmap()
    if args.phase4_colony:
        upscale_phase4_colony()
    if args.phase5_localized:
        upscale_phase5_localized()
    if args.phase_remaining:
        upscale_remaining()

#!/usr/bin/env python3
"""Track C Storyboard Builder v2:
1. Detects REAL scene cuts in an Open-IG .ani.gz cutscene (frame-difference spikes, clamped to 2.5–8.0s).
2. Uses Gemini Vision (gemini-2.5-flash) on Start + Mid + End frames of each shot to write
   accurate, story-faithful Nano Banana keyframe prompts AND Veo motion/action prompts.
3. Remasters each shot's start keyframe to full-bleed 16:9 via Nano Banana (gemini-2.5-flash-image).
4. Outputs 01_originals/, 02_keyframes_4k/, 03_veo_outputs/, storyboard.json, and PROMPTS.md.

Usage:
  uv run --with opencv-python-headless python3 tools/storyboard_cutscene.py \
      --ani assets-hd/video/generic/intro/intro_3.ani.gz \
      --out video-remaster/intro_3_v2
"""

import argparse
import base64
import gzip
import io
import json
import os
import struct
import subprocess
import sys
import time
import urllib.request
import zipfile
from pathlib import Path

import cv2
import numpy as np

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


def detect_scene_cuts(jpegs: list, fps: float, min_sec: float = 2.5, max_sec: float = 8.0, thresh: float = 26.0):
    """Detect real camera cuts using 64x48 grayscale frame-diff spikes, clamped to [min_sec, max_sec]."""
    n = len(jpegs)
    min_f = max(12, int(round(min_sec * fps)))
    max_f = max(min_f + 10, int(round(max_sec * fps)))

    # Decode tiny 64x48 thumbnails for fast cut detection
    thumbs = []
    for jb in jpegs:
        arr = np.frombuffer(jb, dtype=np.uint8)
        img = cv2.imdecode(arr, cv2.IMREAD_GRAYSCALE)
        thumbs.append(cv2.resize(img, (64, 48), interpolation=cv2.INTER_AREA).astype(np.float32))

    diffs = [0.0]
    for i in range(1, n):
        diffs.append(float(np.mean(np.abs(thumbs[i] - thumbs[i - 1]))))

    cuts = [0]
    i = min_f
    while i < n - min_f:
        last_cut = cuts[-1]
        if i - last_cut >= max_f:
            # Find highest local diff spike in the last 30% of the window for cleanest split
            win_start = max(last_cut + min_f, i - int(round(2.0 * fps)))
            best_idx = max(range(win_start, i + 1), key=lambda k: diffs[k])
            cuts.append(best_idx)
            i = best_idx + min_f
            continue
        if diffs[i] >= thresh and diffs[i] >= diffs[i - 1] and diffs[i] >= diffs[min(n - 1, i + 1)]:
            cuts.append(i)
            i += min_f
            continue
        i += 1

    # Build (start, end) ranges, merging tiny trailing fragment (< 2.0s)
    ranges = []
    for c_idx, start_f in enumerate(cuts):
        end_f = cuts[c_idx + 1] if c_idx + 1 < len(cuts) else n
        if ranges and (end_f - start_f) < int(round(2.0 * fps)):
            ranges[-1] = (ranges[-1][0], end_f)
        else:
            ranges.append((start_f, end_f))
    return ranges


def analyze_shot_with_vision(api_key: str, start_jpg: bytes, mid_jpg: bytes, end_jpg: bytes) -> tuple[str, str]:
    """Use gemini-2.5-flash on Start/Mid/End frames to generate faithful keyframe + Veo motion prompts."""
    def b64_part(jb: bytes):
        return {"inlineData": {"mimeType": "image/jpeg", "data": base64.b64encode(jb).decode("ascii")}}

    instruction = (
        "You are analyzing 3 chronological frames (START, MIDDLE, END) from one shot of a 1996 sci-fi "
        "game cutscene (Imperium Galactica). Return strict JSON with two string fields:\n"
        "1. \"scene_summary\": concise 1-sentence description of the EXACT setting, vehicles/robots/ships/characters, "
        "and lighting (e.g., sunlit desert with battle robots and armored military Humvees, or deep space with starships).\n"
        "2. \"veo_prompt\": a 2-sentence cinematic Image-to-Video prompt for Google Veo describing the EXACT motion "
        "and action that happens from the START frame through MIDDLE to END frame (e.g., speeding armored Humvee "
        "charging across desert plains and ramming a combat robot, or starship cruiser gliding past a planet). "
        "End with 'Modern AAA sci-fi cinematography, smooth 24fps film motion, no text, no abrupt cuts.'\n"
        "Output ONLY valid JSON, no markdown fences."
    )
    payload = {
        "contents": [{"parts": [b64_part(start_jpg), b64_part(mid_jpg), b64_part(end_jpg), {"text": instruction}]}],
        "generationConfig": {"responseMimeType": "application/json"},
    }
    req = urllib.request.Request(
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent",
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json", "x-goog-api-key": api_key},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=60) as resp:
        body = json.loads(resp.read().decode("utf-8"))
    txt = body["candidates"][0]["content"]["parts"][0]["text"].strip()
    parsed = json.loads(txt)
    return parsed["scene_summary"], parsed["veo_prompt"]


def remaster_keyframe(api_key: str, src_jpg: Path, dst_png: Path, scene_summary: str, ref_paths: list = None):
    ref_paths = ref_paths or []
    parts = [{"inlineData": {"mimeType": "image/jpeg", "data": base64.b64encode(src_jpg.read_bytes()).decode("ascii")}}]
    ref_clause = ""
    if ref_paths:
        for rp in ref_paths:
            mime = "image/png" if rp.suffix.lower() == ".png" else "image/jpeg"
            parts.append({"inlineData": {"mimeType": mime, "data": base64.b64encode(rp.read_bytes()).decode("ascii")}})
        ref_clause = (
            " STYLE, CHARACTER & VEHICLE CONSISTENCY: The first image is the 1996 frame to remaster; the subsequent "
            "image(s) are locked modern AAA photorealistic reference stills. Match their exact cinematic lighting, "
            "color grading, film grain, and surface photorealism. Whenever matching characters, combat robots, "
            "armored vehicles, or starships appear in the 1996 frame, render them using the EXACT SAME mechanical design, "
            "armor silhouette, weathering, colors, proportions, and materials as the reference image(s)."
        )
    prompt = (
        f"Completely re-render the first image (a 1996 low-poly sci-fi CGI cutscene frame: {scene_summary}) as a "
        "modern $200M live-action sci-fi movie still (Dune / Blade Runner 2049 / The Expanse cinematography, shot on "
        "anamorphic 35mm cinema lens). Keep the exact camera angle, framing, environment, and subject positions from "
        "the first image (if it is set in deep space, keep pure deep black outer space with stars and nebulae — never "
        "add ground or terrain), while COMPLETELY REPLACING all 1996 low-poly geometry, flat shading, pixelated "
        "textures, and toy-like CGI with hyper-realistic weathered military metal, fine hull greebling, volumetric "
        "lighting, and natural cinematic contrast."
        f"{ref_clause} "
        "CRITICAL: FULL-BLEED 16:9 from top edge to bottom edge — NO black letterbox bars, NO borders, NO text, NO 1996 CGI look."
    )
    parts.append({"text": prompt})
    payload = {
        "contents": [{"parts": parts}],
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
        f"# `{Path(board['source_ani']).stem}` — Google Flow (Veo) Storyboard & Action Prompts",
        "",
        f"> **Total:** `{len(board['shots'])}` scene-cut shots · `{board['total_sec']}s` (`{board['total_frames']}` frames @ `{board['fps']} fps`)",
        "",
        "## Workflow",
        "1. Drag all PNGs from `02_keyframes_4k/` into your **Google Flow** project.",
        "2. For each shot below, select its keyframe as **Start** frame and paste its exact **Veo Action Prompt**.",
        "3. Save downloaded MP4s into `03_veo_outputs/shot_XX.mp4` and run:",
        "```bash",
        f"uv run --with imageio-ffmpeg --with opencv-python-headless python3 tools/assemble_cutscene.py --dir {out_dir}",
        "```",
        "",
        "---",
        "",
    ]
    for s in board["shots"]:
        lines.append(f"## `{s['id']}` ({s['start_sec']}s – {s['end_sec']}s · `{s['duration_sec']}s`)")
        lines.append(f"- **Scene:** {s.get('scene_summary', '')}")
        lines.append(f"- **Upload:** `{s['keyframe_4k']}` → **Save as:** `{s['veo_mp4']}`")
        lines.append(f"> `{s.get('veo_prompt', '')}`")
        lines.append("")
    (out_dir / "PROMPTS.md").write_text("\n".join(lines))


def load_ani_jpegs(ani_path: Path, zip_path: str = "", zip_entry: str = ""):
    """Load frames as JPEG bytes from either an HD 'J'-chunk .ani.gz or an original 1996 zip entry."""
    jpegs = []
    if zip_path and zip_entry:
        with zipfile.ZipFile(zip_path) as zf:
            raw = gzip.decompress(zf.read(zip_entry))
        bio = io.BytesIO(raw)
        w, h, nframes, fps_milli = struct.unpack("<iiii", bio.read(16))
        pal = [None] * 256
        cur = np.zeros((h, w, 3), dtype=np.uint8)
        while True:
            c = bio.read(1)
            if not c or c == b"X":
                break
            if c == b"P":
                plen = bio.read(1)[0]
                pb = bio.read(plen * 3)
                for j in range(plen):
                    pal[j] = (pb[j * 3 + 2], pb[j * 3 + 1], pb[j * 3])
            elif c == b"I":
                buf = bio.read(w * h)
                for i, v in enumerate(buf):
                    p = pal[v]
                    if p is not None:
                        cur[i // w, i % w] = p
                ok, enc = cv2.imencode(".jpg", cv2.resize(cur, (640, 480), interpolation=cv2.INTER_CUBIC), [int(cv2.IMWRITE_JPEG_QUALITY), 92])
                if ok:
                    jpegs.append(enc.tobytes())
        return 640, 480, fps_milli, jpegs

    with gzip.open(ani_path, "rb") as gz:
        w, h, nframes, fps_milli = struct.unpack("<iiii", gz.read(16))
        while True:
            tag = gz.read(1)
            if not tag or tag == b"X":
                break
            if tag == b"J":
                jlen = struct.unpack("<i", gz.read(4))[0]
                jpegs.append(gz.read(jlen))
    return w, h, fps_milli, jpegs


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--ani", required=True, help="Target HD .ani.gz path (also source if --zip omitted)")
    ap.add_argument("--zip", default="", help="Optional original 1996 video zip archive")
    ap.add_argument("--entry", default="", help="Optional entry path inside --zip")
    ap.add_argument("--out", required=True, help="Output work directory")
    ap.add_argument("--min-sec", type=float, default=2.5)
    ap.add_argument("--max-sec", type=float, default=8.0)
    ap.add_argument("--cut-thresh", type=float, default=26.0)
    ap.add_argument("--refs", nargs="*", default=[], help="Locked hero reference PNG/JPG paths for character/vehicle consistency")
    ap.add_argument("--only-shots", default="", help="Optional comma-separated shot IDs to re-remaster (e.g., shot_06,shot_07)")
    ap.add_argument("--force", action="store_true", help="Overwrite existing 16:9 keyframes")
    ap.add_argument("--skip-remaster", action="store_true", help="Only detect cuts & generate Vision prompts")
    args = ap.parse_args()
    ref_paths = [Path(r) for r in args.refs if Path(r).exists()]
    only_set = {s.strip() for s in args.only_shots.split(",") if s.strip()} if args.only_shots else None

    ani_path = Path(args.ani)
    out_dir = Path(args.out)
    for sub in ("01_originals", "02_keyframes_4k", "03_veo_outputs"):
        (out_dir / sub).mkdir(parents=True, exist_ok=True)

    api_key = load_api_key()
    board_path = out_dir / "storyboard.json"
    if only_set and board_path.exists():
        board = json.loads(board_path.read_text())
        for s in board["shots"]:
            if s["id"] not in only_set:
                continue
            orig_jpg = out_dir / s["original_jpg"]
            kf_png = out_dir / s["keyframe_4k"]
            if args.force or not kf_png.exists():
                print(f"[re-remaster] {s['id']} with {len(ref_paths)} ref(s)...", flush=True)
                remaster_keyframe(api_key, orig_jpg, kf_png, s.get("scene_summary", ""), ref_paths=ref_paths)
                print(f"       -> 16:9 keyframe OK: {kf_png}", flush=True)
                time.sleep(0.5)
        return 0

    w, h, fps_milli, jpegs = load_ani_jpegs(ani_path, args.zip, args.entry)
    fps = fps_milli / 1000.0
    ranges = detect_scene_cuts(jpegs, fps, args.min_sec, args.max_sec, args.cut_thresh)
    print(f"Detected {len(ranges)} real scene-cut shots across {len(jpegs)/fps:.1f}s ({ani_path.name})", flush=True)

    shots = []
    for idx, (sf, ef) in enumerate(ranges, 1):
        name = f"shot_{idx:02d}"
        # Representative start frame slightly past cut (avoid transition blur), mid, and near-end frame
        rep_s = min(ef - 1, sf + max(0, min(4, (ef - sf) // 8)))
        rep_m = (sf + ef) // 2
        rep_e = max(sf, ef - 3)

        orig_jpg = out_dir / "01_originals" / f"{name}.jpg"
        orig_jpg.write_bytes(jpegs[rep_s])

        summary, veo_prompt = analyze_shot_with_vision(api_key, jpegs[rep_s], jpegs[rep_m], jpegs[rep_e])
        print(f"[{idx}/{len(ranges)}] {name} ({sf/fps:.1f}s-{ef/fps:.1f}s): {summary}", flush=True)

        kf_png = out_dir / "02_keyframes_4k" / f"{name}.png"
        should_remaster = (not args.skip_remaster) and (only_set is None or name in only_set) and (args.force or not kf_png.exists())
        if should_remaster:
            remaster_keyframe(api_key, orig_jpg, kf_png, summary, ref_paths=ref_paths)
            print(f"       -> 16:9 keyframe OK: {kf_png}", flush=True)

        shots.append({
            "id": name,
            "start_frame": sf,
            "end_frame": ef,
            "rep_frame": rep_s,
            "start_sec": round(sf / fps, 2),
            "end_sec": round(ef / fps, 2),
            "duration_sec": round((ef - sf) / fps, 2),
            "scene_summary": summary,
            "veo_prompt": veo_prompt,
            "original_jpg": f"01_originals/{name}.jpg",
            "keyframe_4k": f"02_keyframes_4k/{name}.png",
            "veo_mp4": f"03_veo_outputs/{name}.mp4",
        })
        time.sleep(0.5)

    board = {
        "source_ani": str(ani_path),
        "width": w,
        "height": h,
        "total_frames": len(jpegs),
        "fps_milli": fps_milli,
        "fps": round(fps, 3),
        "total_sec": round(len(jpegs) / fps, 2),
        "shots": shots,
    }
    (out_dir / "storyboard.json").write_text(json.dumps(board, indent=2))
    write_prompts_md(board, out_dir)
    print(f"=== Storyboard v2 COMPLETE: {len(shots)} shots -> {out_dir / 'PROMPTS.md'} ===", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())

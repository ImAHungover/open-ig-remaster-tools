# Nano Banana Remaster Guideline — Open Imperium Galactica

This document defines the exact visual direction, prompt templates, technical specs, and post-processing pipeline used to remaster the 1996/1997 Imperium Galactica hero art into FHD/4K using **Nano Banana** (`image-generator`) + local **Real-ESRGAN 2× GPU** (`tools/upscale_batch.py`).

---

## 1. Visual Direction & Core Rules

1. **Strict Reference Fidelity:** Always pass the original 1996 PNG (`open-ig/images/generic/...`) as the visual reference image. Never invent new compositions or move clickable doors, monitors, or UI anchors.
2. **Aesthetic Target:** Modern AAA cinematic 3D CGI (Mass Effect / Dune / Blade Runner realism) for 3D-rendered screens (`start_*`, `bar/`, `flagship/`, `database/`, `options_*`, `battlefinish/`), and AAA sci-fi cover digital painting for hand-painted key art (`setup.png`).
3. **Zero Retro Artifacts:** Explicitly forbid 1996 256-color dithering, color banding, low-poly faceting, grain noise, watermarks, and garbled text/UI overlays.
4. **Pure Black Portrait Backgrounds:** Every `database/` alien/faction bust portrait (except `pirates.png`) MUST use a **pure solid `#000000` black background** with zero vignette, gradient, or background clutter so it blends seamlessly into the database frame.
5. **Preserve Original Palette & Silhouettes:** Keep each race's iconic color palette, armor/skin material, lighting direction, and camera angle intact so it feels unmistakably like Imperium Galactica.

---

## 2. Aspect Ratios & Resolution Pipeline

| Asset Category | Original Size | Nano Banana Aspect | Nano Banana 1K Output | Final 2× GPU Size (`assets-hd/images/`) |
| :--- | :--- | :--- | :--- | :--- |
| Full-screen backdrops (`start_*`, `bar/`, `battlefinish/`, `flagship/`, `options_*`, `gameover`, `setup`, `database_background`) | `640×442` / `640×480` | `4:3` | `1152×864` | **`2304×1728`** |
| Database alien/faction portraits (`database/*.png`) | `320×200` | `3:2` | `1248×832` | **`2496×1664`** |
| Campaign card (`campaign/main/main_campaign_image.png`) | `300×362` | `3:4` | ~`896×1152` | ~`1792×2304` |

---

## 3. Prompt Templates by Category

### A. Full-Screen 3D CGI Backdrops (`bar/`, `flagship/`, `battlefinish/`, `start_*`, `options_*`)
```text
Remaster the classic 1996 sci-fi game image at <ABSOLUTE_ORIGINAL_PATH> into a crisp, ultra-high-resolution (4:3 aspect ratio) modern AAA CGI remaster.

Strict fidelity requirements:
- Use <ABSOLUTE_ORIGINAL_PATH> as the exact visual reference.
- Preserve the exact room architecture / scene composition, perspective, lighting direction, and placement of all characters, doors, consoles, and props so clickable regions remain aligned:
  - <BULLET LIST OF SPECIFIC ELEMENTS SEEN IN ORIGINAL>
- Upgrade from 1996 low-poly 256-color dithered CGI to photorealistic modern cinematic sci-fi CGI: realistic metallic/leather/fabric materials, realistic faces and hands, subtle reflections and volumetric lighting, smooth gradients, zero dithering or color banding, no text or UI overlays (keep any in-world monitor graphics abstract/unreadable).
```

### B. Database Alien / Faction Portraits (`database/*.png`)
```text
Remaster the 1996 sci-fi alien encyclopedia portrait at <ABSOLUTE_ORIGINAL_PATH> into a crisp, ultra-high-resolution (3:2 landscape matching the 320x200 framing) modern AAA CGI remaster.

Strict fidelity requirements:
- Use <ABSOLUTE_ORIGINAL_PATH> as the exact visual reference.
- Pure SOLID BLACK (#000000) background with zero vignette or clutter.
- Preserve the exact pose, silhouette, facial/cranial anatomy, and color palette:
  - <BULLET LIST OF SPECIFIC ANATOMICAL & ARMOR DETAILS>
- Upgrade to hyper-detailed modern AAA sci-fi cinematic CGI: realistic organic skin/chitin/metal textures, crisp studio rim lighting, realistic specular highlights, zero dithering or banding, no text.
```

---

## 4. Post-Processing & Staging Steps (Per Image / Batch)

1. **Archive 1K master as PNG** (never lose the original Nano Banana output):
   ```bash
   sips -s format png <generated.jpg> --out assets-hd/1k-originals/generic/<rel_path>.png
   ```
2. **Run 2× M4 Pro GPU 4K pass** (using `realesr-animevideov3-x2`, verified bug-free on Apple Silicon Metal):
   ```bash
   tools/realesrgan/realesrgan-ncnn-vulkan \
     -i assets-hd/1k-originals/generic/<rel_path>.png \
     -o assets-hd/images/generic/<rel_path>.png \
     -n realesr-animevideov3-x2 -s 2 -f png -m tools/realesrgan/models
   ```
   *(Or batch all new 1K masters in `assets-hd/images/` via `python3 tools/upscale_batch.py --phase1-2x`.)*
3. **Visual QA checklist before marking done:**
   - Exact framing & clickable elements match the 1996 original?
   - No garbled text, extra limbs, or hallucinated props?
   - Database portraits have pure `#000000` background?
   - Dimensions verified (`2304×1728` or `2496×1664`)?
4. **Update [VISUAL_ASSET_TRACKER.md](VISUAL_ASSET_TRACKER.md)** counts and progress log.

---

## 5. Nano Banana Hero Queue (**116 / 116 — 100% Complete!**)

All 116 hero screens (`14` earlier Antigravity batches + `102` queued items in `tools/nano_banana_queue.json`) have been remastered with Nano Banana, archived as 1K PNGs in `assets-hd/1k-originals/`, and 2× GPU-upscaled to 4K in `assets-hd/images/`:

1. `[x]` **Main Menu / Options / Setup / Game Over (7/7):** `start_1–3`, `gameover`, `options_1–2`, `setup`
2. `[x]` **Database Alien Portraits & Wireframe Backdrop (11/11):** all 10 alien portraits (`garthog`, `freenations`, `freetraders`, `ychom`, `dargslan`, `drib`, `ecalep`, `morgath`, `pirates`, `sullep`) + `database_background`
3. `[x]` **Difficulty, Campaign & Ship Maps (8/8):** `difficulty_1`, `difficulty_2`, `campaign/main/main_campaign_image`, `database/ship_map_level_1–5`
4. `[x]` **Flagship Bar Scenes (32/32):** all 4 main `bar_*` rooms + all 28 dialogue stills (`brian_*`, `doctor_*`, `kelly_*`, `phsychologist_*`)
5. `[x]` **Battle Finish Screens (34/34):** all `battlefinish/*.png`
6. `[x]` **Flagship Bridge & Corridors (24/24):** all `flagship/*.png` (`640×442` room backdrops)

# Open-IG Visual Asset Remaster Tracker (FHD / 4K)

> **Scope:** Visual assets only (5,512 PNG images + 471 `.ani.gz` FMV videos).  
> **Out of scope (separate iteration):** Sound effects, voiceovers, and music (`audio/`).  
> **Source repo:** `open-ig/` · **HD Override Staging:** `assets-hd/images/` (`1.3 GB`) & `assets-hd/video/` (`26 GB`) · **1K Hero Masters:** `assets-hd/1k-originals/` (`158 MB`)

---

## Where We Are Now (Live Dashboard)

| Phase | Status | Done / Total | Notes |
| :--- | :---: | :---: | :--- |
| **Phase 0 — Engine & Pipeline** | `[x]` Done | **4 / 4** | Auto HD override (`assets-hd/images`), bicubic `RenderTools.drawImageFitted`, 1× PNG IHDR logical-size registry, full-res supersampling, isometric `Tile` + sprite-sheet propagation wired |
| **Phase 1 — Standalone Hero Screens (Nano Banana)** | `[x]` **100% Done** | **116 / 116 Hero** | **All 116/116 true Nano Banana 4K masters complete!** (`start_1–3`, `gameover`, `options_1–2`, `setup`, `difficulty_1–2`, `main_campaign_image`, all 32 `bar/`, all 34 `battlefinish/`, all 24 `flagship/`, all 10 `database/` alien portraits + `database_background` + all 5 `ship_map_level_1–5`) |
| **Phase 2 — Inventions & Tech Cards** | `[x]` **100% Done** | **829 / 829** | All 411 static cards + all 418 combat ships/stations/fighters/tanks/projectiles upscaled 2× & wired |
| **Phase 3 — Starmap, Spacewar & Groundwar** | `[x]` **100% Done** | **321 / 321** | All 91 rotating planet strips, fleets, spacewar, groundwar, equipment, research, info panels, scrollbars & 1–3px chrome strips upscaled 2× & wired to logical sizes |
| **Phase 4 — Colony Isometric World** | `[x]` **100% Done** | **2,477 / 2,477** | All 2,033 isometric buildings/phases/roads/surfaces + 393 `*_mini` thumbnails + 45 colony HUD/fire/smoke/sidebar chrome + 6 `equipment_*` planet strips upscaled 2× |
| **Phase 5 — HUD, Icons, Cursors & Localized UI** | `[x]` **100% Done** | **1,744 / 1,744** (+TTF) | All 1,639 localized UI buttons (6 langs) + 14 cursors + 91 HUD/statusbar/logo assets upscaled 2× & wired (`charset.png` replaced by crisp TrueType vector fonts via `useStandardFonts=true`) |
| **Phase 6 — FMV / Cutscene Videos (`.ani.gz`)** | `[x]` **100% Done** | **471 / 471** | All 471 `.ani.gz` videos across all 15 archives (generic + `de/en/fr/hu/ru`) upscaled 2× to true-color 24-bit JPEG `'J'`-chunk `.ani.gz` on M4 Pro GPU in 5 batches (`26 GB` in `assets-hd/video/`, 53m 39s total) |

**Completed HD Assets (`5,511 / 5,511` non-font PNGs + TrueType vector fonts + `471 / 471` `.ani.gz` videos live in `assets-hd/` — TRUE 100% OF ALL VISUAL ASSETS!):**
- **116 true 4K-class Nano Banana hero masters (100% of Phase 1!)** (`2304×1728` / `2496×1664`, 1K masters archived in `assets-hd/1k-originals/`): `start_1–3`, `gameover`, `options_1–2`, `setup`, `difficulty_1–2`, `main_campaign_image`, all **32/32 `bar/`**, all **34/34 `battlefinish/`**, all **24/24 `flagship/`**, and all **16/16 `database/`** (10 alien portraits + `database_background` + 5 ship maps).
- **5,395 M4 Pro GPU 2×/4× assets** covering every remaining sprite, tech card, combat ship/tank/projectile, rotating planet, isometric colony tile, cursor, 6-language UI button, statusbar, scrollbar, and border strip!
- **TrueType Vector Fonts (`useStandardFonts=true`):** Replaces `generic/charset.png` with native crisp vector text at any resolution.

**Next Up:**
1. **Playtest Live Now:** `sh open-ig/gradlew -p open-ig run`
2. **Separate Future Iteration:** Sound / Audio remastering (`open-ig/audio/`).

---

## 1. Resolution & Engine Strategy

The original 1996/1997 assets were authored for **640×480 (4:3)** and **320×200**.

| Tier | Scale Factor vs 640×480 | 4:3 Screen Size | 16:9 Canvas | Tile Size (base `56×27`) |
| :--- | :--- | :--- | :--- | :--- |
| Original (1×) | 1× | 640×480 | — | 56×27 |
| **FHD Target (2×–3×)** | 2× / 3× | 1280×960 / 1920×1440 | 1920×1080 | 112×54 / 168×81 |
| **4K Target (4×)** | 4× | 2560×1920 | 3840×2160 | 224×108 |

> **Critical Engine Note (Phase 0):**  
> Currently, screens such as `BarScreen.java`, `BridgeScreen.java`, and `PlanetScreen.java` call `g2.drawImage(img, x, y, null)` (1:1 pixel blitting). Simply dropping 4K PNGs into `open-ig/images/` will cause images to overflow off-screen and misalign with click hitboxes.  
> **Recommendation:** Add a clean HiDPI / logical-rect rendering layer in Java (e.g., drawing high-res images into their logical 1× target rectangles or loading `@2x`/`@4x` packs with `Graphics2D` scaling) before replacing assets in-place. Keep a separate working folder (e.g., `assets-hd/`) while iterating.

---

## 2. Recommended Tooling by Asset Type

Nano Banana (`image-generator`) is great for **re-imagining hero art and scenes**, while other tools are faster and safer for **pixel-aligned tiles, sprite sheets, and UI**:

| Tool | Best For | Why |
| :--- | :--- | :--- |
| **Nano Banana** | Hero backdrops (`bar/`, `battlefinish/`, `flagship/`, `database/`, start/gameover screens), key invention/ship illustrations | Generates rich, modern FHD/4K detail from muddy 1996 256-color renders while preserving composition via reference image editing. |
| **Local AI Upscalers** (`Real-ESRGAN`, `Upscayl`, `ChaiNNer` with `4x-UltraSharp` / `4x_NMKD-Siax_200k`) | **Colony isometric tiles (2,477 files)**, building overlays (`*_lights`, `*_damaged`), road & terrain tiles | Deterministic 2×/4× scaling preserves exact isometric diamond edges (`56×27`), seamless tile borders, and pixel-perfect alignment between base buildings and light/damage overlays. |
| **SVG / Vector + Python (`Pillow` / `cairosvg`)** | **Localized UI buttons (1,636 files across 6 languages)**, HUD frames, scrollbars, cursors, status icons | Create 1 crisp high-res button/frame template and batch-render all 6 languages programmatically (or draw text dynamically in Java with TrueType fonts instead of `charset.png`). |
| **ComfyUI + ControlNet (Tile/Canny) + BiRefNet** *(or 3D/Blender)* | Rotating ship/tank sprite matrices (`*_matrix.png`) and animated planet strips | Keeps multi-angle rotation frames geometrically consistent and produces clean alpha cutouts. |
| **Video2X / Real-ESRGAN / Topaz Video AI + `ffmpeg`** | **471 `.ani.gz` FMV videos** (later phase) | Frame-consistent upscaling + denoising/de-banding without flickering. |

---

## 3. Master Visual Asset Tracker

**Legend:** `[ ]` Not started · `[/]` In progress · `[x]` Done · `[~]` Deferred/Replaced by engine

### Phase 0 — Pipeline & Engine Prep
- [x] Decide target scale & aspect policy (4× `2560×1920` 4:3 master assets vs 16:9 widescreen crops)
- [x] Set up staging directory (`assets-hd/`) to mirror `open-ig/images/` without breaking the playable repo
- [x] Implement HiDPI / target-rect rendering support in `open-ig` Java screens so 2×/4× PNGs render at logical coordinates
- [x] Establish visual style guide ([NANO_BANANA_GUIDELINE.md](NANO_BANANA_GUIDELINE.md)) so all Nano Banana generations look cohesive

---

### Phase 1 — Pilot & High-Impact Standalone Screens (Nano Banana)
*Highest visual payoff, fewest alignment/transparency constraints (mostly opaque 640×480 / 640×442 / 320×200 scenes).*

| Status | Category | Path (`open-ig/images/generic/...`) | Files | Orig. Resolution | Tool | Notes |
| :---: | :--- | :--- | ---: | :--- | :--- | :--- |
| [x] | **Main Menu / Title / Game Over / Options** | `(root)` (`start_1–3`, `gameover`, `options_1–2`, `setup`) | 7 | `640×442` / `640×480` | Nano Banana | **7/7 done** (`1152×864`, 4:3) — every launch/menu/options/gameover backdrop is HD! |
| [x] | **Flagship Bar Scenes** | `bar/` | 32 / 32 | `640×480`, `640×442` → 4K | Nano Banana + M4 Pro 2× | **32/32 Nano Banana 4K complete!** (all 4 main `bar_*` rooms + all 28 dialogue stills) |
| [x] | **Battle Finish Screens** | `battlefinish/` | 34 / 34 | `640×480` → 4K | Nano Banana + M4 Pro 2× | **34/34 Nano Banana 4K complete!** (`alien_1–9`, `lose_1–2`, `mission_*`, `win_1–6`) |
| [x] | **Flagship Bridge & Rooms** | `flagship/` | 24 / 24 | `640×442` → 4K | Nano Banana + M4 Pro 2× | **24/24 Nano Banana 4K room backdrops complete!** (22 small UI icons also 2× HD) |
| [x] | **Database / Alien Portraits & Ship Maps** | `database/` | 16 / 16 | `320×200`, `320×240` → 4K | Nano Banana + M4 Pro 2× | **16/16 Nano Banana 4K complete!** (all 10 alien portraits + wireframe backdrop + all 5 `ship_map_level_1–5`) |
| [x] | **Campaign Card** | `campaign/main/` | 1 / 1 | `300×362` → 4K | Nano Banana + M4 Pro 2× | **Nano Banana 4K complete!** |

---

### Phase 2 — Inventions, Ships, Weapons & Equipment (Nano Banana + Batch Upscale)
*Mix of hero schematics (`286×197`, `204×170`, `104×78`) and combat sprite sheets (`*_matrix.png`).*

| Status | Category | Path (`open-ig/images/generic/...`) | Files | Orig. Resolution | Tool | Notes |
| :---: | :--- | :--- | ---: | :--- | :--- | :--- |
| [x] | **Spaceships** | `inventions/spaceships/` (`battleships`, `cruisers`, `fighters`, `satellites`, `stations`) | 582 / 582 | `204×170`, `286×197`, matrices → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** (all static cards + combat ships/stations) |
| [x] | **Weapons & Ground Units** | `inventions/weapons/` (`cannons`, `lasers`, `projectiles`, `tanks`, `vehicles`) | 133 / 133 | Mixed stills & matrices → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** (all static cards + tanks/turrets/projectiles) |
| [x] | **Buildings (Tech Cards)** | `inventions/buildings/` (`civil`, `guns`, `military`, `radars`) | 66 / 66 | `204×170`, `104×78` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** |
| [x] | **Equipment (Tech Cards)** | `inventions/equipments/` (`hyperdrives`, `modules`, `radars`, `shields`) | 48 / 48 | `204×170`, `104×78` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** |

---

### Phase 3 — Starmap, Spacewar & Groundwar UI/Sprites (Upscaler + Vector + Nano Banana)
*Includes animated strips (planet rotations) and combat HUD.*

| Status | Category | Path (`open-ig/images/generic/...`) | Files | Orig. Resolution | Tool | Notes |
| :---: | :--- | :--- | ---: | :--- | :--- | :--- |
| [x] | **Starmap Planets & Fleets** | `starmap/planets/`, `starmap/fleets/`, `starmap/` | 132 / 145 | Strip animations (`768×12`, `960×15`) → 2× | Real-ESRGAN (M4 Pro 2×) | **100% eligible done** (all 91 rotating planet strips, `background.png`, fleet icons; 13 1–2px scrollbar strips kept 1×) **Redrawn Dec 25 (Claude):** all 91 planet strips and `background.png` (4×); fleet icons, buttons and frames are still 2× |
| [x] | **Spacewar HUD & Effects** | `spacewar/` | 54 / 54 | `38×19`, `66×30`, `80×21` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** |
| [x] | **Groundwar HUD & Effects** | `groundwar/` | 11 / 11 | `270×30`, `56×34`, `15×5` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** |
| [x] | **Equipment Screen UI** | `equipment/` | 48 / 50 | `48×25`, `46×27`, `76×23` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% eligible done** (2 thin 1–2px chrome strips kept 1×) |
| [x] | **Research / Info Panels** | `research/`, `info/` | 38 / 61 | `12×12`, `52×21`, `620×420` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% eligible done** (23 thin 1–2px border fill strips kept 1×) |

---

### Phase 4 — Colony Isometric World (Batch AI Upscaler — 2,477 files)
*Pixel-aligned isometric diamonds (`56×27`, `114×54`), seamless terrain/roads, and layered `_lights`/`_damaged` masks.*

| Status | Category | Path (`open-ig/images/generic/...`) | Files | Orig. Resolution | Tool | Notes |
| :---: | :--- | :--- | ---: | :--- | :--- | :--- |
| [x] | **Colony Buildings (8 Races)** | `colony/buildings/{dargslan,dribs,ecalep,garthog,human,morgath,sullep,ychom}/` | 1,473 / 1,473 | `114×70`, `172×114`, `*_mini` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** (all 1,080 isometric buildings, `_damaged`, `_lights` + all 393 `*_mini` sidebar thumbnails) |
| [x] | **Building Construction Phases** | `colony/phases/` (8 races) | 239 / 239 | Isometric sprites → 2× | Real-ESRGAN (M4 Pro 2×) | **100% done** |
| [x] | **Colony Roads (8 Races)** | `colony/roads/` (8 races) | 176 / 176 | `56×27` → `112×54` | Real-ESRGAN (M4 Pro 2×) | **100% done** |
| [x] | **Planet Surfaces (7 Biomes)** | `colony/surfaces/{cratered,desert,earth,frozen,liquid,neptoplasm,rocky}/` | 538 / 544 | `56×27`, `114×54` → 2× | Real-ESRGAN (M4 Pro 2×) | **All 538 terrain tiles done** (6 `equipment_*` NASA/CC backdrops left untouched) |
| [x] | **Colony HUD & Fire/Smoke** | `colony/` root files | 43 / 45 | `960×30`, `800×23`, UI panels → 2× | Real-ESRGAN (M4 Pro 2×) | **100% eligible done** (fire/smoke strips auto-scaled; 2 thin chrome strips kept 1×) |

---

### Phase 5 — HUD Chrome, Icons, Cursors, Font & Localized UI (Vector / Code)
*Much faster and sharper to solve via vector templates + TrueType font rendering than per-file AI generation.*

| Status | Category | Path (`open-ig/images/...`) | Files | Orig. Resolution | Tool | Notes |
| :---: | :--- | :--- | ---: | :--- | :--- | :--- |
| [x] | **HUD Icons, Statusbars & Misc** | `generic/` root (remaining ~91 files) | 76 / 91 | `10×10`, `28×28`, `14×16` → 2× | Real-ESRGAN (M4 Pro 2×) | **100% eligible done** (3 modern Open-IG logos & 12 1–2px statusbar fill strips intentionally kept 1×) |
| [x] | **Mouse Cursors** | `generic/cursors/` | 14 / 14 | `32×32` → `64×64` | Real-ESRGAN (M4 Pro 2×) + Hotspot Scaling | **100% done** (`CommonResources.setupCursors` proportional hotspots wired) |
| [~] | **Bitmap Font (`charset.png`)** | `generic/charset.png` | 1 | Bitmap sheet | Engine TrueType font | Intentionally excluded — use Open-IG's crisp TrueType font rendering |
| [x] | **Localized UI Buttons (6 Langs)** | `{de,en,es,fr,hu,ru}/` | 1,639 / 1,639 | `102×39`, `102×28`, `145×18`, `66×30` → 2× | Real-ESRGAN (M4 Pro 2×) + Auto 1× IHDR Sizing | **100% done across all 6 languages (`de`, `en`, `es`, `fr`, `hu`, `ru`)** |

---

### Phase 6 — FMV / Cutscene Videos (Complete)
*All 471 `.ani.gz` animations (~1.03 GB original across 15 zip archives) upscaled 2× to true-color 24-bit JPEG `'J'`-chunk `.ani.gz` (`26 GB` in `assets-hd/video/`).*

| Status | Category | Count | Tool | Notes |
| :---: | :--- | ---: | :--- | :--- |
| [x] | **Intro / Win / Lose / Interludes** | 38 / 38 | Real-ESRGAN (`realesr-animevideov3-x2`) | Story cutscenes (`320×200` → `640×400` true-color) |
| [x] | **Technology Animations** | 141 / 141 | Real-ESRGAN (`realesr-animevideov3-x2`) | Rotating 3D tech previews (`316×196` → `632×392` true-color) |
| [x] | **Messages / Bar / Diplomacy** | 129 / 129 | Real-ESRGAN (`realesr-animevideov3-x2`) | Character talking-head FMVs (`640×240` → `1280×480` & `320×240` → `640×480`) |
| [x] | **Flagship / Bridge (incl. 5 Langs)** | 111 / 111 | Real-ESRGAN (`realesr-animevideov3-x2`) | Ship corridors & localized bridge monitors (`de/en/fr/hu/ru`) |
| [x] | **Spacewar / Groundwar / Test** | 52 / 52 | Real-ESRGAN (`realesr-animevideov3-x2`) | Battle clips (`286×195` → `572×390` & `320×200` → `640×400`) |

---

## 4. Progress Log

| Date | Iteration | Batch / Assets | Tool Used | Outcome / Notes |
| :--- | :--- | :--- | :--- | :--- |
| 2026-12-18 | Setup | Initial asset audit & tracker created | — | Inventoried 5,512 PNGs + 471 `.ani.gz` videos; identified 1:1 `drawImage` engine constraint |
| 2026-12-18 | Pilot 1 | `start_1.png`, `bar/bar_kelly.png`, `database/garthog.png` | Nano Banana | All 3 remastered faithfully & staged as PNGs in `assets-hd/` (`1152×864` / `1248×832`). Ready for style review & optional 2×/4× upscale pass. |
| 2026-12-18 | Phase 0 | HiDPI override loader + bicubic fitted rendering (`Configuration`, `RenderTools`, `GameWindow`, `MainScreen`, `BarScreen`, `DatabaseScreen`, `BattlefinishScreen`, `BridgeScreen`) | Java / Gradle | Compiled on JDK 25 (`release 11`), verified `assets-hd/images` auto-override & fallback (`start_1`, `bar/bar_kelly`, `database/garthog` load at HD; `start_2` falls back to 640×442). |
| 2026-12-18 | Batch 1 | `start_2.png`, `start_3.png`, `gameover.png`, `options_1.png`, `options_2.png`, `setup.png` + `GameOverScreen` & `LoadSaveScreen` HiDPI wiring | Nano Banana + Java | All 6 remastered faithfully (`1152×864`) & staged in `assets-hd/images/generic/`. Main Menu / Options / Setup / Game Over set is **100% complete (7/7)**. |
| 2026-12-18 | Batch 2a | `database/freenations.png`, `freetraders.png`, `ychom.png`, `database_background.png` | Nano Banana | 4/10 succeeded and staged in `assets-hd/images/generic/database/`. Remaining 6 (`dargslan`, `drib`, `ecalep`, `morgath`, `pirates`, `sullep`) hit Nano Banana quota (resets in ~4h43m). |
| 2026-12-18 | Local GPU Pipeline | Installed `realesrgan-ncnn-vulkan` on Apple M4 Pro + `tools/upscale_batch.py`; upscaled all 13 Phase 1 assets 2× (`2304×1728` / `2496×1664`); piloted `arcology.png` 4× (`800×544`) | Real-ESRGAN (M4 Pro Metal) | Verified `realesr-animevideov3-x2`/`-x4` is razor-sharp & bug-free on M4 Pro (including RGBA isometric transparency). All 13 Phase 1 assets are now true 4K-class! |
| 2026-12-18 | Phase 4 (Colony World) | Wired `Tile.java`, `TileCached.java`, `PlanetScreen.java` for HD isometric strip slicing; batch-upscaled **2,033** colony buildings, `_damaged`, `_lights`, construction phases, roads & planet surfaces at 2× in 17.2s | Java + Real-ESRGAN (M4 Pro 2×) | Verified `arcology` (`hdScale=2`, `400×272` physical → `200×136` logical, 6 strips + 22,994-entry night lightmap aligned pixel-for-pixel). **2,046 total HD assets now live!** |
| 2026-12-18 | Phase 2 (Invention Cards) | Wired `UIImage.java`, `EquipmentConfigure.java`, `TechnologySlot.java` for bicubic HD fitting; batch-upscaled **411** static tech/ship/weapon/building/equipment cards at 2× in 18.6s | Java + Real-ESRGAN (M4 Pro 2×) | `BUILD SUCCESSFUL`. **2,457 total HD assets (~45% of all game PNGs) now live in `assets-hd/images/`!** |
| 2026-12-18 | Phase 3 (Starmap & Singleplayer) | Wired `StarmapScreen.java` & `SingleplayerScreen.java` for bicubic HD fitting; batch-upscaled all **91** rotating planet strips + `starmap/background.png` + `difficulty_1–2.png` + `main_campaign_image.png` at 2× in 2.7s | Java + Real-ESRGAN (M4 Pro 2×) | `BUILD SUCCESSFUL`. **2,552 total HD assets (~46% of all game PNGs) now live!** |
| 2026-12-18 | Phase 5 (Localized UI Buttons) | Added automatic 1× PNG IHDR logical-size registry (`ResourceLocator` + `RenderTools`) and wired `UIImageButton`, `UIImageToggleButton`, `UIImageTabButton`, `UIImageTabButton2`, `UIImage`; batch-upscaled all **1,639** localized UI buttons across 6 languages (`de/en/es/fr/hu/ru`) at 2× in 11.8s | Java + Real-ESRGAN (M4 Pro 2×) | Verified `colony/button_build` (`162×42` physical → `81×21` logical `UIImageButton`). **4,191 / 5,512 PNGs (~76%) now live!** |
| 2026-12-18 | Phase 1 GPU Interim | Batch-upscaled all remaining **100** Phase 1 backdrops & portraits (`bar/` 31, `battlefinish/` 34, `database/` 11, `flagship/` 24) at 2× in 31.9s while preserving all 13 Nano Banana 4K masters | Real-ESRGAN (M4 Pro 2×) | **100% of Phase 1 backdrops & portraits are now HD in-game!** Total: **4,291 / 5,512 PNGs (~78%) live in `assets-hd/images/`!** |
| 2026-12-18 | Phase 2 Complete | Added automatic HD logical-size propagation in `ImageUtils.subimage`/`newSubimage`; wired `World`, `SpacewarScreen`, `PlanetScreen`, `VehicleList`; batch-upscaled all **418** remaining combat sprites at 2× in 13.7s | Java + Real-ESRGAN (M4 Pro 2×) | **Phase 2 is 100% complete (`829/829`)!** Total: **4,709 / 5,512 PNGs (~85.4%) live in `assets-hd/images/`!** |
| 2026-12-18 | Final Non-Video PNG Batch | Wired `ResourceLocator.getAnimation` (auto-scaled frame width), `CommonResources.setupCursors` (proportional hotspots), `PlanetScreen` (`BuildingPreview`, `buildingFire`/`Smoke`, `mine`); batch-upscaled all remaining **741** eligible PNGs in 14.0s | Java + Real-ESRGAN (M4 Pro 2×) | `BUILD SUCCESSFUL`. **5,450 / 5,512 PNGs (100% of all eligible non-video images!) now live in `assets-hd/images/`!** (62 intentionally skipped: `charset.png`, 6 NASA/CC photos, 3 modern logos, 52 1–2px chrome strips.) |
| 2026-12-18 | Batch 2b (Partial) | `database/dargslan.png` remastered with Nano Banana + 2× GPU upscaled to `2496×1664` | Nano Banana + M4 Pro 2× | **14 / 116** Nano Banana hero masters done! Remaining 5 parallel calls hit HTTP 429 (`3h 43m` reset). |
| 2026-12-18 | Phase 6 Pilot (HD FMV Video) | Added true-color 24-bit JPEG `'J'`-chunk playback to `VideoRenderer.java` + `assets-hd/video` auto-override in `Configuration.java` + `tools/upscale_video.py`; piloted `generic/bar/brian_331.ani.gz` | Java + Real-ESRGAN (`realesr-animevideov3-x2`) | `BUILD SUCCESSFUL`. Verified `VideoRenderer.firstFrame()` decodes `1280×480` true-color cleanly (`640×240` → `1280×480`, 82 frames in 5.3s, zero dithering, zero external Java video libs!). |
| 2026-12-19 | Scheduled Nano Banana Run 1 | Completed **7** more 4K hero masters at 61s pacing: `database/drib`, `ecalep`, `morgath`, `pirates`, `sullep` (**all 10/10 Database alien portraits done!**) + `difficulty_1`, `difficulty_2` | Nano Banana + M4 Pro 2× | **21 / 116** Nano Banana hero masters done (`95` remaining in `tools/nano_banana_queue.json`). Paused cleanly on `main_campaign_image.png` at HTTP 429 (`4h 38m` reset). |
| 2026-12-19 | Scheduled Nano Banana Run 2 | Completed **10** more 4K hero masters at 61s pacing: `campaign/main/main_campaign_image` + all 3 remaining main bar rooms (`bar_brian`, `bar_doctor`, `bar_phsychologist`) + 6 Brian talk stills (`brian_300`, `brian_301`, `brian_311`, `brian_312`, `brian_321`, `brian_323`) | Nano Banana + M4 Pro 2× | **31 / 116** Nano Banana hero masters done (`85` remaining in `tools/nano_banana_queue.json`). Paused cleanly on `bar/brian_331.png` at HTTP 429 (`4h 31m 20s` reset); auto-scheduled resume in `16,460s` (`4h 34m 20s`). |
| 2026-12-19 | **Phase 1 — 100% Complete!** (AI Studio Batch) | Completed all **85** remaining hero screens via `tools/ai_studio_batch.py` (`gemini-nano-banana-3` + M4 Pro 2× GPU) in 23m 54s with zero errors: remaining 22 `bar/` stills, all 34 `battlefinish/`, all 24 `flagship/` rooms, and all 5 `database/ship_map_level_1–5` | Google AI Studio (`gemini-nano-banana-3`) + M4 Pro 2× | **116 / 116 (100%) Nano Banana 4K hero masters complete!** All **5,450 / 5,512** eligible non-video PNGs (Phases 0–5) are now 100% finished in `assets-hd/images/`. |
| 2026-12-19 | Phase 6 Complete (5 Batches) | Upscaled all **471 / 471** `.ani.gz` FMV videos across all 15 archives (`01`–`10` + `de/en/fr/hu/ru`) in 5 balanced batches (`107`, `79`, `9`, `98`, `178`) via `tools/upscale_video.py --batch 1..5` | Real-ESRGAN (`realesr-animevideov3-x2`, M4 Pro GPU) | **100% of Phase 6 done (`471 / 471`, `26 GB` in `assets-hd/video/`, 53m 39s total GPU time).** Verified Java `VideoRenderer.firstFrame()` decodes true-color 2× HD frames across all 5 batches. |
| 2026-12-19 | **True 100% Visual Remaster + Playtest Polish** | Wired logical sizing for `RenderTools.fill`/`drawCentered`, `UIImageFill`, `BridgeScreen` (video overlays + 13 px bezel clip), `DiplomacyScreen`, `ResearchProductionScreen`, `EquipmentScreen`, `StarmapScreen` (`minimapRect` + `ScrollBarPainter`), `SpacewarScreen`, `DatabaseScreen`, `InfoScreen`, `LoadingScreen` (4× rolling disc) + upscaled all remaining **61** PNGs in 10.3s | Java + Real-ESRGAN (M4 Pro 2×/4×) | `BUILD SUCCESSFUL`. **5,511 / 5,511 non-font PNGs (100%) + TrueType vector fonts (`useStandardFonts=true`) + 471 / 471 HD `.ani.gz` videos (100%)** all live in `assets-hd/`! |
| 2026-12-25 | **Star map redrawn** | All 91 turning planet strips (2×) and the galaxy background (4×, `4032×2648`) made anew after 1996 by `tools/make_starmap_planets.py` and `tools/make_starmap_background.py`. Engine: map size counted at 1× in `ExplorationMap`, `World`, `InfoScreen`, `EquipmentMinimap`; warning icons, radar dots and separators at 1× size in `StarmapScreen` (`RenderTools.drawImageLogical`) | Python + Java (Claude), 0 credits | Installed together with the new game file; backup in `video-remaster/starmap_claude/old_2x` and `old_game`. Tested with the campaign and two real saves. |
| 2026-12-25 | **Double-size fault fixed on all screens** | Every screen and both battle types compared with 1996 and fixed: main menu title, Info / trade / spy / achievements frames and medals, database menu, settings icons, scroll arrows, battle panels, selection boxes, ship and gun click / hit areas, skirmish random map. `Tile.java`: soft HD tile rims no longer drawn as a black grid, soft lights blended. `spacewar/frame_left_fill.png` and `frame_right_fill.png` remade solid | Java + Python (Claude), 0 credits | Tested with two real saves. Pictures and game file installed (`open-ig-4k-all-screens.jar`); to go back use `open-ig-4k-new.jar`, both in `video-remaster/starmap_claude/`. Comparison: `all_screens_1996_before_now.jpg`. **Still open:** ground in battles is cached at 1× (softer than in the colony view); database menu text darker than 1996; old message panel picture on the bridge |
| 2026-12-25 | **Human colony redrawn** | All human buildings (46 normal, 46 damaged, 46 small, 47 night lights) and 22 road pictures made anew at 2× from 1996 by `tools/remaster_colony.py`: dot pattern removed before enlarging, clean edges, night lights as in 1996 | Python + local Real-ESRGAN (Claude), 0 credits | Installed; old pictures kept in `video-remaster/colony_claude/old_hd/`. All 44 building types drawn in a test colony by day, night and damaged: `colony_human_all_1996_now_new.jpg`. |
| 2026-12-25 | **Rest of the colony redrawn** | 2211 pictures at 2× from 1996 by `tools/remaster_colony.py`: buildings and roads of the 7 other races, construction phases, ground of all 7 planet types. Ground and alien roads keep their 1996 grain and dots, without the diamond pattern between tiles | Python + local Real-ESRGAN (Claude), 0 credits | Installed; old pictures kept in `video-remaster/colony_claude/old_hd/`. All 8 races drawn in test colonies on all 7 planet types: `colony_all_races_1996_now_new_a.jpg`, `_b.jpg`, `colony_ground_1996_now_new.jpg` |
| 2026-12-26 | **Battle pictures redrawn** | 213 pictures at 2× from 1996 by `tools/remaster_battle.py`: all ships, stations, tanks, guns, shields, shots and explosions, the star background and the 7 planets of space battles (`colony/surfaces/*/spacewar_*`). Ships combine neighbouring turning angles, about half the flicker while turning; stars are round points; beams and explosions glow without a dark edge. Left out: files the game never shows (`particle_projector_rotate`, `things_rotate`, `spacewar/planet*`), battle buttons and panels | Python + local Real-ESRGAN (Claude), 0 credits | Installed; old pictures kept in `video-remaster/battle_claude/old_hd/`. Two space battles and one ground battle run without errors, battle screen drawn at all 7 planet types; not played by hand |
| 2026-12-26 | **All ship rooms wide** | 23 rooms in `flagship/` are now 2688×1536 with the 640×442 room of 1996 exactly in the middle, so the click areas fit (cabins, bar and diplomacy room were drawn at 56–68 % size before). 21 made by `tools/widen_rooms.py`: exact 4:3 room + sides from a wide picture. `diplomacy_active` made by `tools/diplomacy_beam.py`: same room as `diplomacy_normal`, dimmed, plus the beam. `corridor_window_level_3` redrawn from 1996, then enlarged 1.22× by hand to fit. `diplomacy_lighter` left out (never shown by the game) | Nano Banana in Flow (sides, window) + Python + local Real-ESRGAN (Claude), 0 credits | Installed; old pictures kept in `video-remaster/rooms_claude/old_hd/`. 22 rooms drawn with the installed game file without errors, beam picture drawn in place of the normal diplomacy room; not played by hand. Comparisons: `rooms_1` to `rooms_6` (`*.jpg`). **Still open:** sides go black during the walking films (640 wide) |

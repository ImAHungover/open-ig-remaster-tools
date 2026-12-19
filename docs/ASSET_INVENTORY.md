# Asset Inventory — Open Imperium Galactica

This document inventories every non-code asset in `open-ig/` (original 1996/1997 + community data), `assets-hd/` (4K/2× visual remaster overrides), and `tools/` (remaster pipeline scripts), along with engine constraints required when modifying or replacing assets.

---

## 1. High-Level Footprint

| Location | Contents | File Count | Disk Size | Status |
| :--- | :--- | ---: | ---: | :--- |
| `open-ig/images/` | Original 1× PNG sprites, backdrops, UI (6 langs + generic) | 5,512 PNGs (+3 misc) | 85.2 MB | Untouched baseline |
| `open-ig/audio/` | Original SFX, voiceovers (6 langs), and music (`.wav`/`.ogg`) | 1,186 files | 716.8 MB | Next iteration (Audio) |
| `open-ig/data/` | Campaign/skirmish XMLs, 57 `.map` files, 16 `.xsd`, `.sub` subtitles | 856 files | 12.2 MB | Game rules & scripts |
| `open-ig/dlc/` | Community DLC (`gump891202-racemod-0.1`) | 10 files | 0.6 MB | Optional mod data |
| `open-ig/install/` | Packed release `.zip` archives (incl. 15 `.ani.gz` video packs) & legacy JARs | 38 files | 1.62 GB | Source for video extraction |
| `assets-hd/images/` | **HD visual override pack** (Nano Banana 4K + M4 Pro GPU 2×/4×) | 5,500 PNGs | 1.3 GB | **Live in-game** |
| `assets-hd/1k-originals/` | Archived 1K Nano Banana masters (`start_*`, `bar/`, `battlefinish/`, `flagship/`, `database/`, `bridge/`) | 117 PNGs | 158 MB | Source masters |
| `assets-hd/video/` | **HD true-color 24-bit `'J'`-chunk `.ani.gz` videos** (2× M4 Pro GPU) | 471 `.ani.gz` | 26.0 GB | **Live in-game** |

---

## 2. Visual Image Assets (`open-ig/images/` → `assets-hd/images/`)

### 2.1 Generic Images (`open-ig/images/generic/` — 3,873 PNGs)

| Subdirectory | Count | Typical 1× Size | Remaster Method in `assets-hd/images/` | Critical Engine Constraints |
| :--- | ---: | :--- | :--- | :--- |
| `colony/` | 2,476 | `56×27`, `114×70`, `172×114` | 2× M4 Pro GPU (`realesr-animevideov3-x2`) | Isometric diamond strips (`Tile.java` detects `hdScale` automatically); `_lights` & `_damaged` must stay exact pixel-aligned with base building. |
| `inventions/` | 829 | `204×170`, `286×197`, `*_matrix.png` | 2× M4 Pro GPU | `*_matrix.png` sprite sheets are sliced by `ImageUtils.subimage` (propagates HD scale automatically). |
| `starmap/` | 145 | `768×12` strips, `640×480` map, chrome | 2× M4 Pro GPU | 91 rotating planet strips (`ResourceLocator.getAnimation` auto-scales frame width); scrollbars & minimap use `RenderTools.logicalWidth/Height`. |
| `(root)` | 101 | `640×480`, `640×442`, `20×20` icons | **Nano Banana 4K** (9 hero screens) + 2× GPU (91 icons/chrome) | **`charset.png` MUST NOT be upscaled** (fixed-pixel glyph coordinates; replaced by `useStandardFonts=true` TrueType vector fonts). |
| `spacewar/` | 54 | `38×19`, `66×30`, `80×21` | 2× M4 Pro GPU (42 UI/FX) + **1× untouched (12 data maps)** | **`layout_1.png`–`layout_12.png` MUST stay 1× untouched** — exact RGB hex values (`0xFF00F300`, `0xFFFFBE00`, `0xFFFF7F38`) encode ship formation slots read by `BattleSpaceLayout.parse()`. |
| `equipment/` | 50 | `48×25`, `640×1` | 2× M4 Pro GPU | `EquipmentScreen` uses logical sizes for `base`, `panelTop`, `panelBottom`, and planet previews. |
| `research/` | 48 | `18×18` rolling, `620×420` panel | 2× GPU + **4× GPU** (`research_rolling.png`) | `research_rolling.png` is upscaled 4× for crisp `LoadingScreen` animation. |
| `flagship/` | 46 | `640×442` rooms (24) + icons (22) | **Nano Banana 4K** (24 rooms) + 2× GPU (22 icons) | Clickable doors/consoles in `ShipwalkScreen` & `BridgeScreen` rely on exact 1996 framing. |
| `battlefinish/` | 34 | `640×480` | **Nano Banana 4K** (34/34) | Rendered via `RenderTools.drawImageFitted` in `BattlefinishScreen`. |
| `bar/` | 32 | `640×480`, `640×442` | **Nano Banana 4K** (32/32) | `BarScreen` uses `base.width`/`base.height` (`640×442`) for dialogue choice placement. |
| `database/` | 18 | `320×200` portraits, `640×442` bg | **Nano Banana 4K** (16/16) + 2× GPU (`picture_edge`, `textpanel`) | Alien portraits require **pure `#000000` background** (except `pirates.png`). |
| `cursors/` | 14 | `32×32` → `64×64` | 2× M4 Pro GPU | `CommonResources.setupCursors` scales cursor hotspots proportionally. |
| `info/` | 13 | `620×2`, `2×420` | 2× M4 Pro GPU | Wired via `RenderTools.logicalWidth/Height` in `InfoScreen`. |
| `groundwar/` | 11 | `270×30`, `56×34` | 2× M4 Pro GPU | Tactical ground combat HUD sprites. |
| `campaign/` | 1 | `300×362` (`main_campaign_image.png`) | **Nano Banana 4K** (3:4) | Shown in `SingleplayerScreen`. |

### 2.2 Localized Images (`open-ig/images/{de,en,es,fr,hu,ru}/` — 1,639 PNGs)
- **6 languages:** `de` (272), `en` (271), `es` (271), `fr` (276), `hu` (272), `ru` (277).
- **Contents:** Localized UI buttons (`colony/`, `starmap/`, `spacewar/`, `research/`, `equipment/`, `database/`, `info/`, `bridge/`, `diplomacy/`).
- **Custom 4K Bridge Console:** `assets-hd/images/hu/bridge/messages_console.png` (`2496×1664`, transparent RGBA cutout of brushed-titanium `Vétel`/`Adás` console, rendered via 60 fps right-hinged swing in `BridgeScreen.java`).

---

## 3. Video Assets (`open-ig/install/open-ig-video-*.zip` → `assets-hd/video/`)

- **Total:** `471` `.ani.gz` animations (`~1.03 GB` original across 15 zip archives → `26.0 GB` 2× true-color HD in `assets-hd/video/`).
- **Categories:**
  - Intro / Win / Lose / Interludes: **38** (`320×200` → `640×400`)
  - Technology Animations (rotating 3D previews): **141** (`316×196` → `632×392`)
  - Messages / Bar / Diplomacy talking heads: **129** (`640×240` → `1280×480` & `320×240` → `640×480`)
  - Flagship / Bridge transitions (incl. 5 langs `de/en/fr/hu/ru`): **111**
  - Spacewar / Groundwar / Test clips: **52**
- **HD Container Format:** Custom backward-compatible `.ani.gz` extension using chunk tag `'J'` (`int32 LE length` + 24-bit RGB JPEG payload), decoded natively by patched `VideoRenderer.java` and `TechnologyVideoRenderer.java` with zero external Java libraries.

---

## 4. Audio Assets (`open-ig/audio/` — 1,186 Files, 716.8 MB — Next Iteration)

| Language / Scope | Subdirectories & Counts | Format | Notes |
| :--- | :--- | :--- | :--- |
| **`generic/`** (87 files) | `music` (9 `.ogg` + 5 `.wav`), `ui` (23), `groundwar` (17), `spacewar` (15), `interlude` (11), `lose` (6), `intro` (1) | `.wav`, `.ogg` | Shared SFX & Stargazer soundtrack (`Music.java` / `OggMusic.java` via bundled JOrbis). |
| **`hu/`** (183 files) | `messages` (94), `ui` (44), `bar` (24), `interlude` (15), `intro` (3), `test` (2), `win` (1) | `.wav` | Hungarian voiceovers & spoken UI feedback. |
| **`en/`** (183 files) | Same structure as `hu/` | `.wav` | English voiceovers. |
| **`de/`** (183 files) | Same structure (`ui` 45, `interlude` 14) | `.wav` | German voiceovers. |
| **`es/`** (183 files) | Same structure as `hu/` | `.wav` | Spanish voiceovers. |
| **`fr/`** (184 files) | Same structure (`ui` 45) | `.wav` | French voiceovers. |
| **`ru/`** (183 files) | Same structure (`messages` 93, `ui` 45) | `.wav` | Russian voiceovers. |

> **Audio Remaster Tip:** Because `Configuration.getContainersAutomatically()` scans resource containers in priority order, adding an `assets-hd/audio/` override container (mirroring `assets-hd/images/` & `assets-hd/video/`) lets you drop in remastered 44.1/48 kHz `.wav`/`.ogg` files without touching `open-ig/audio/`.

---

## 5. Game Data, XML Definitions, Maps & Subtitles (`open-ig/data/` — 856 Files)

| Path | Count | Format | Role |
| :--- | ---: | :--- | :--- |
| `data/generic/campaign/main/` | 74 | `.xml` | Core campaign definitions: `buildings.xml`, `tech.xml`, `planets.xml`, `players.xml`, `galaxy.xml`, `diplomacy.xml`, `talks.xml`, `walks.xml`, `bridge.xml`, `battle.xml`, `definition.xml`, plus localized/mission data. |
| `data/generic/campaign/main2/` | 2 | `.xml` | Alternate campaign definitions. |
| `data/generic/skirmish/human/` | 6 | `.xml` | Skirmish mode templates & tech/building overrides. |
| `data/generic/colony/` | 57 + 2 | `.map`, `.xml`, `.xsd` | 57 isometric planet surface terrain maps across 7 biomes (`cratered`, `desert`, `earth`, `frozen`, `liquid`, `neptoplasm`, `rocky`). |
| `data/generic/schemas/` | 15 | `.xsd` | Formal XML schemas validating every game definition file (`buildings.xsd`, `tech.xsd`, `planets.xsd`, `diplomacy.xsd`, `talks.xsd`, `walks.xsd`, etc.). |
| `data/generic/traits.xml` | 1 | `.xml` | Player/species trait modifiers. |
| `data/{de,en,es,fr,hu,ru}/` | 12 + 687 | `.xml`, `.sub` | Localized UI label dictionaries (`labels.xml`) and timed cutscene subtitle files (`.sub`). |

---

## 6. Custom Remaster Tooling (`tools/`)

| Script / Binary | Purpose |
| :--- | :--- |
| `tools/realesrgan/realesrgan-ncnn-vulkan` | Apple M4 Pro Metal GPU upscaler. **Always use `realesr-animevideov3-x2` / `-x4`** (NOT `x4plus`, which has an Apple Silicon Metal alpha-smearing bug on RGBA sprites). |
| `tools/upscale_batch.py` | Batch 2×/4× PNG upscaler preserving directory structure. |
| `tools/upscale_video.py` | Extracts `.ani.gz` frames, 2× GPU-upscales on M4 Pro, re-packs as 24-bit `'J'`-chunk `.ani.gz` (supports `--batch 1..5`). |
| `tools/ai_studio_batch.py` | Zero-dependency Python client for Google AI Studio (`gemini-nano-banana-3` REST API) + automatic 2× GPU upscale & queue tracking. |
| `tools/nano_banana_queue.json` | Ordered manifest of all 102 queued Nano Banana hero screens (`102/102 done`). |
| `tools/flow_ingest.py` | Helper to ingest manually downloaded Google Flow renders into `assets-hd/`. |

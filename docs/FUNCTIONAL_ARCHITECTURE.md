# Functional Architecture & Subsystem Replacement Guide

This document explains **how Open Imperium Galactica works functionally from code**, how data and frames flow through the engine, and **how to safely modify or replace individual subsystems** over the long run.

---

## 1. End-to-End Runtime Architecture

```mermaid
flowchart TD
    Startup["Startup.main()<br/>(Memory guard, checkInstall, config.load)"] --> GW["GameWindow (Swing JFrame)<br/>(Input dispatch, supersampled paint, screen stack)"]
    Startup --> CR["CommonResources<br/>(Global services, GFX, Audio, World, Timer)"]
    CR --> CFG["Configuration + ResourceLocator<br/>(assets-hd/images, assets-hd/video, zips)"]
    CR --> GFX["hu.openig.gfx.*<br/>(GFXLoader -> @Img/@Btn2/@Btn3)"]
    CR --> AUDIO["Sounds + Music / OggMusic<br/>(AudioThread + JOrbis)"]
    CR --> SIM["Simulator + AI Planners + Scripting<br/>(World state ticks on Swing Timer)"]
    GW --> SCR["Screen Stack (ScreenBase)<br/>Primary / Secondary / Movie / Statusbar"]
    SCR --> UI["hu.openig.ui.* + screen.panels.*<br/>(Custom Swing-less widget tree)"]
    SCR --> REN["RenderTools + TextRenderer + Tile<br/>(HiDPI logical-size registry + Java2D)"]
    SCR --> VID["MediaPlayer -> VideoRenderer / TechnologyVideoRenderer<br/>(Legacy 'P'/'I' + HD 24-bit 'J' chunks)"]
```

---

## 2. Core Functional Subsystems

### 2.1 Startup, Configuration & Resource Override Pipeline
- **Entry (`hu.openig.Startup`):**
  1. Checks `Runtime.getRuntime().maxMemory() >= 768 MB` (respawns JVM if too low; our launcher & Gradle use **`-Xmx4G`** to hold 4K `BufferedImage`s comfortably).
  2. Loads `open-ig-config.xml` into `Configuration`.
  3. Runs `checkInstall()` verifying 4 sentinel assets (`options_1.png`, `campaign/main/definition.xml`, `ui/achievement.wav`, `intro/intro_1.ani.gz`) across `data/`, `images/`, `audio/`, `video/`, `assets-hd/images/`, `assets-hd/video/`, or `open-ig*.zip` packs.
- **Container Priority (`Configuration.getContainersAutomatically()`):**
  1. `assets-hd/images` (or `-Dopenig.hd=<path>`) — **highest priority** (`hdAssetsLoaded = true`)
  2. `assets-hd/video` — **highest priority for `.ani.gz`**
  3. Local unpacked folders (`audio`, `data`, `images`, `video`)
  4. Release `.zip` archives (`open-ig-upgrade-*.zip`, `open-ig-images-*.zip`, `open-ig-audio-*.zip`, `open-ig-video-*.zip`)
  - **Key design property:** Any file placed in a higher-priority container overrides the matching relative path (e.g., `generic/start_1.png` or `hu/colony/button_build.png`) without modifying the original files.
- **Automatic 1× Logical-Size Registry (`ResourceLocator.java` + `RenderTools.java`):**
  - When `ResourceLocator.getImage()` loads an overridden HD PNG, it reads only the **24-byte PNG IHDR header** of the fallback 1× original to extract `(origW, origH)` and stores it in `RenderTools.LOGICAL_SIZES` (`WeakHashMap<BufferedImage, int[]>`).
  - `ImageUtils.subimage()` / `newSubimage()` and `ResourceLocator.getAnimation()` automatically propagate the logical scale when slicing sprite sheets (`*_matrix.png`, rotating planets, button strips).
  - Every UI component queries `RenderTools.logicalWidth(img)` / `logicalHeight(img)` for layout and hitboxes, and draws at full physical resolution via `RenderTools.drawImageFitted(...)` with bicubic interpolation.

### 2.2 Windowing, Input & Screen Stack (`GameWindow` & `ScreenBase`)
- **`GameWindow`** owns a single Swing `JFrame` and a custom `Surface` `JComponent` painted on the Event Dispatch Thread (EDT).
- **4-Layer Screen Stack:**
  1. **Primary screen** (`Screens`: `MAIN`, `STARMAP`, `COLONY`, `BRIDGE`, `BAR`, `SHIPWALK`, `SPACEWAR`, `BATTLE_FINISH`, `GAMEOVER`, etc.)
  2. **Secondary overlay screen** (`INFO`, `RESEARCH`, `PRODUCTION`, `EQUIPMENT`, `DATABASE`, `DIPLOMACY`, `LOAD_SAVE`, `ACHIEVEMENTS`, `ABANDON_COLONY`, etc.) — drawn over a darkened primary screen.
  3. **Statusbar** (`StatusbarScreen`) — persistent 20 px top bar + 18 px bottom bar across in-game screens.
  4. **Movie / Loading overlay** (`MovieScreen`, `LoadingScreen`).
- **Coordinate Scaling (`scaleAllScreens` & `uiScale`):**
  - Full-viewport screens (`StarmapScreen`, `PlanetScreen`, `SpacewarScreen`, `StatusbarScreen`) expand natively to full **16:9** (`getInnerWidth() × getInnerHeight()`).
  - Fixed-layout 4:3 screens (`BridgeScreen`, `BarScreen`, `ShipwalkScreen`, `DatabaseScreen`, `ResearchProductionScreen`, `EquipmentScreen`, `DiplomacyScreen`, `MainScreen`) define a `base` logical rect (`640×442` or `620×420`) and call `scaleDraw(g2, base, margin())` + `scaleMouse(e, base, margin())` to fit the viewport cleanly while keeping all mouse hitboxes aligned.
  - When `config.hdAssetsLoaded == true`, `GameWindow` renders directly into the physical HiDPI surface instead of downsampling through a 1× offscreen buffer.

### 2.3 Isometric Colony World (`Tile`, `TileCached`, `PlanetScreen`)
- Each isometric diamond base tile is **`56×27` logical pixels** (`Tile.toScreenX/Y`).
- Multi-tile buildings (`width × height` in grid cells) are sliced vertically into `width + height - 1` vertical strips (`Tile.strips`) so painter's-algorithm depth sorting interleaves buildings, roads, tanks, and explosions cleanly.
- **HD Tile Support (`Tile.java`):** Automatically detects integer `hdScale = pixelWidth / logicalWidth`, keeps `imageWidth`/`imageHeight` in 1× logical coordinates for sorting/hitboxes, slices strips at physical resolution, and maps night-time `_lights` overlays at physical resolution (`alpha` illumination lookup).

### 2.4 Video Pipeline (`MediaPlayer`, `VideoRenderer`, `TechnologyVideoRenderer`)
- Legacy `.ani.gz` format: GZIP-compressed stream with 16-byte header (`w, h, frames, fps*1000` little-endian `int32`), followed by `'P'` (256-color palette), `'I'` (indexed pixel frame), and `'X'` (EOF) chunks.
- **Patched HD `'J'`-Chunk Extension:** Both `VideoRenderer` (cutscenes, bridge, diplomacy, bar) and `TechnologyVideoRenderer` (141 rotating 3D tech previews) recognize chunk tag `'J'` (`int32 LE byteLength` + 24-bit RGB JPEG), decoding directly via `ImageIO.read(...)` into `BufferedImage` with zero external libraries.
- Subtitles are loaded from `data/<lang>/*.sub` via `SubtitleManager` and drawn over the video frame.

### 2.5 Simulation, Economy, Combat & AI (`World`, `Simulator`, `hu.openig.mechanics`)
- **Tick Loop:** `CommonResources` runs a Swing `Timer` (`doTimerTick()`), advancing game time (`World.time`) based on `SimulationSpeed` (`NORMAL`, `FAST`, `ULTRA_FAST`).
- **`Simulator.compute()`** updates every tick:
  - Colony population growth, morale, tax/trade income, energy/worker allocation (`Allocator` runs async).
  - Active research progress (`Research`), factory production queues (`Production`), building construction & auto-repair.
  - Fleet movement along starmap waypoints, fuel/radar visibility (`Radar.compute()`), and fleet/planet collision → triggers `GameWindow.startBattle()`.
- **Battles:**
  - **Interactive Spacewar (`SpacewarScreen`):** Real-time 2D movement (`SpaceWarMovementHandler`), formations parsed from exact-RGB `spacewar/layout_1–12.png` (`BattleSpaceLayout`), lasers/rockets/shields, AI via `AIDefaultSpaceBattle`.
  - **Interactive Groundwar (`PlanetScreen`):** Isometric tank/turret combat with A* pathfinding (`PathPlanner`, `GroundWarMovementHandler`) and `AIGroundwar`.
  - **Auto-Resolve (`BattleSimulator`):** Deterministic math simulation for AI-vs-AI or skipped battles.
- **AI Architecture (`AI.java`):** Each AI empire runs a clean list of modular `Planner` subclasses (`ColonyPlanner`, `EconomyPlanner`, `ResearchPlanner`, `OffensePlanner`, `StaticDefensePlanner`, `ExplorationPlanner`, `ColonizationPlanner`, `AttackPlanner`), executing actions through `DefaultAIControls` on the EDT.

### 2.6 Campaign Scripting & XML Data (`hu.openig.scripting`, `open-ig/data/`)
- **Data-Driven Definitions:** All buildings, techs, planets, players, galaxy layout, diplomacy trees, bar talks, ship walks, and bridge levels live in XML files under `open-ig/data/generic/campaign/main/` (validated by 15 `.xsd` schemas in `data/generic/schemas/`).
- **Mission Scripts:** `MainCampaignScripting` coordinates 29 individual `Mission1`–`Mission25` classes (`hu.openig.scripting.missions`) that subscribe to simulation/time/screen/talk events (`onTime`, `onTalkCompleted`, `onSpacewarFinish`, `onDiscovered`) to advance story objectives and unlock flagship levels 1 → 5.

### 2.7 Audio & Music (`hu.openig.sound`, `hu.openig.music`)
- **SFX & Voiceovers (`Sounds` + `AudioThread`):** Loads `.wav` files from `ResourceLocator` (`generic/` + active `<lang>/`) and plays via `javax.sound.sampled.SourceDataLine` on dedicated audio worker threads.
- **Background Music (`Music` + `OggMusic`):** Streams `.ogg` (via bundled `com.jcraft.jorbis`) or `.wav` tracks from `audio/generic/music/`.

### 2.8 Save / Load Persistence (`World.saveState` / `loadState`)
- Saves are GZIP-compressed XML files (`save/<profile>/*.xml.gz`) serialized via `hu.openig.utils.XElement`.
- Every entity (`Player`, `Planet`, `Building`, `Fleet`, `InventoryItem`, `Research`, `Mission*`) implements clean `save(XElement)` / `load(XElement)` methods — completely decoupled from screen/rendering code.

---

## 3. Long-Run Subsystem Replacement & Modification Playbook

If you want to evolve, modernize, or replace major parts of Open-IG over time, here is the exact coupling map and recommended strategy for each subsystem:

| Target Subsystem | Coupling Level | Key Entry Points / Seams | How to Modify or Replace Safely |
| :--- | :---: | :--- | :--- |
| **Game Balance, Tech, Buildings, Campaigns** | **Very Low** (XML-driven) | `data/generic/campaign/main/*.xml`, `dlc/` | Edit XMLs or package a new `dlc/` mod zip — zero Java changes required unless adding new mechanics. |
| **Visual Assets & Video** | **Very Low** (Container override) | `assets-hd/images/`, `assets-hd/video/`, `Configuration.java` | Drop higher-res PNGs or `'J'`-chunk `.ani.gz` videos into `assets-hd/`. Keep `spacewar/layout_1–12.png` and `charset.png` untouched. |
| **Audio & Music Remaster** *(next iteration)* | **Low** | `Configuration.java`, `Sounds.java`, `Music.java`, `OggMusic.java` | Add `assets-hd/audio` as a highest-priority container in `Configuration.getContainersAutomatically()`. Drop remastered 48 kHz `.wav`/`.ogg` files into `assets-hd/audio/`. Optional: swap `OggMusic` for a modern JavaFX/OpenAL/FFmpeg backend if you want FLAC/MP3/reverb. |
| **AI Behavior & Strategy** | **Low** (Clean `Planner` interface) | `AI.java`, `Planner.java`, `DefaultAIControls.java` | Each planner (`ColonyPlanner`, `OffensePlanner`, etc.) is self-contained and only mutates state via `AIControls`. You can replace individual planners or plug in a new `AIManager` implementation without touching UI or `World`. |
| **Campaign Missions & Story** | **Low** (`GameScripting` interface) | `GameScripting.java`, `MainCampaignScripting.java`, `scripting/missions/` | Add/modify `Mission*.java` classes or implement a new `GameScripting` class referenced in `campaign/*/definition.xml`. |
| **UI Layout / Native 16:9 Widescreen Redesign** | **Medium** | `hu.openig.ui.*`, `ScreenBase.java`, `screen/items/*Screen.java` | Screens like `StarmapScreen`, `PlanetScreen`, `SpacewarScreen` are already responsive 16:9. Converting 4:3 rooms (`Bridge`, `Bar`, `Database`, `Research`, `Equipment`) to native 16:9 requires outpainting the 4:3 backdrops to 16:9 and adjusting `base` + hotspot coordinates in each screen class. |
| **Renderer Backend (Java2D → OpenGL / LWJGL / Vulkan)** | **High** (Tightly coupled to `Graphics2D` / `BufferedImage`) | `GameWindow.java`, `RenderTools.java`, `ScreenBase.draw(Graphics2D)`, `UIComponent.draw(Graphics2D)` | All 33 screens and 23 UI widgets draw directly to `java.awt.Graphics2D`. Rather than rewriting all 33 screens at once, either: (a) keep Java2D with hardware acceleration (`-Dsun.java2d.metal=true` on macOS), or (b) introduce a `RenderContext` abstraction starting with `PlanetScreen` and `SpacewarScreen` (the only two frame-rate-heavy screens). |
| **Multiplayer / Headless Server** | **High** | `Simulator.java`, `World.java`, `CommonResources.java` | `Simulator` and `World` are mostly UI-independent, but `CommonResources` mixes Swing `Timer`/EDT calls with simulation ticks. Decoupling `World`+`Simulator` from `CommonResources` is the first prerequisite for headless/multiplayer execution. |

# Code Structure & Patch Map — Open Imperium Galactica

> **Total Java Source:** `575` `.java` files · `171,424` lines of code · `25` packages · **Zero external Maven dependencies** (bundled `com.jcraft.jogg` + `com.jcraft.jorbis` for Ogg Vorbis audio; pure JDK 11+ standard library).  
> **Build System:** Gradle (`open-ig/build.gradle`, `options.release = 11`, builds standalone runnable `open-ig/build/libs/open-ig-0.95.jar`, `-Xmx4G`).

---

## 1. Complete Package Inventory (All 25 Packages)

| Package | Files | Lines | Architectural Layer | Role |
| :--- | ---: | ---: | :--- | :--- |
| `hu.openig` | 3 | 2,958 | **Entry & Host Window** | `Startup` (JVM/install check), `GameWindow` (Swing JFrame, paint loop, input, screen routing), `GameScreens` (registry). |
| `hu.openig.screen.items` | 33 | 44,774 | **Game Screens (UI)** | Every playable screen (`PlanetScreen` 7.3K LOC, `SpacewarScreen` 5.9K, `InfoScreen` 4.6K, `StarmapScreen` 3.4K, `EquipmentScreen` 2.9K, etc.). |
| `hu.openig.model` | 171 | 28,258 | **Domain Model & Resources** | `World`, `Planet`, `Fleet`, `Player`, `Building`, `ResearchType`, `Configuration`, `ResourceLocator`, `Tile`, `TileCached`, `BattleSpaceLayout`, XML state. |
| `hu.openig.mechanics` | 33 | 14,894 | **Simulation & AI** | `Simulator` (real-time ticks), `Allocator`, `Radar`, `BattleSimulator`, `AI` + 7 planners (`ColonyPlanner`, `EconomyPlanner`, `OffensePlanner`, etc.), pathfinding. |
| `hu.openig.tools` | 47 | 9,060 | **Dev & Asset Utilities** | Offline converters, packagers, sprite/palette/XML verification tools (not needed at runtime). |
| `hu.openig.editors.ce` | 36 | 8,609 | **Campaign Editor (CE)** | Standalone Swing campaign/XML editor UI. |
| `hu.openig.scripting.missions` | 29 | 7,803 | **Campaign Missions** | Mission 1–25+ scripted story events (`Mission1`..`Mission25`, spy event, diplomacy triggers). |
| `hu.openig.utils` | 16 | 7,125 | **Core Utilities** | `XElement` (lightweight XML DOM), `ImageUtils`, `IOUtils`, `U` (collections), `Parallels`, `ConsoleWatcher`. |
| `hu.openig.screen.panels` | 24 | 5,489 | **Reusable Screen Panels** | `EquipmentConfigure`, `TechnologySlot`, `ObjectivesView`, `NotificationHistory`, `ThreePhaseButton`, `TwoPhaseButton`, `QuickPanelButton`, `VehicleList`, etc. |
| `hu.openig.editors` | 12 | 5,223 | **Map Editor** | Standalone isometric planet surface map editor. |
| `hu.openig.screen` | 10 | 4,092 | **Screen Framework & Video** | `CommonResources`, `ScreenBase`, `WalkableScreen`, `GameKeyManager`, `MediaPlayer`, `VideoRenderer`, `TechnologyVideoRenderer`, `SubtitleManager`. |
| `hu.openig.launcher` | 16 | 4,014 | **Updater / Launcher** | Standalone `open-ig-launcher.jar` downloader/updater. |
| `hu.openig.ui` | 23 | 3,677 | **Custom Swing-less UI Kit** | `UIComponent`, `UIContainer`, `UIImage`, `UIImageButton`, `UIImageFill`, `UIImageTabButton`, `UILabel`, `UIVideoImage`, `UICheckBox`, `IGCheckBox`. |
| `hu.openig.tools.ani` | 13 | 2,980 | **ANI Video Tools** | Legacy `.ani` / `.ani.gz` encoder/decoder CLI tools. |
| `hu.openig.scripting` | 3 | 2,401 | **Scripting Orchestrators** | `MainCampaignScripting`, `SkirmishScripting`, `EmptyScripting`. |
| `hu.openig.gfx` | 12 | 1,964 | **Typed GFX Registries** | Annotation-driven image loaders (`@Img`, `@Btn2`, `@Btn3`, `@Cat`) via `GFXLoader` for each subsystem (`CommonGFX`, `ColonyGFX`, `StarmapGFX`, `SpacewarGFX`, etc.). |
| `hu.openig.core` | 40 | 1,780 | **Functional Primitives** | `Action0`/`Action1`, `Func0`/`Func1`, `Location`, `ResourceType`, `Difficulty`, `SimulationSpeed`, `Pair`. |
| `hu.openig.net` | 6 | 1,695 | **Network / HTTP** | Update checker & legacy networking helpers. |
| `hu.openig.render` | 5 | 1,592 | **2D Rendering Primitives** | `RenderTools` (HiDPI logical-size registry + bicubic fitting + tiling), `TextRenderer` (bitmap + TrueType font renderer), `GenericMediumButton`, `GenericLargeButton`. |
| `hu.openig.music` | 2 | 806 | **Music Playback** | `Music` (background playlist manager), `OggMusic` (JOrbis streaming player). |
| `hu.openig.sound` | 2 | 783 | **SFX & Voice Playback** | `Sounds` (WAV clip pool), `AudioThread` (streaming audio worker for cutscenes/voiceovers). |
| `hu.openig.screen.api` | 5 | 184 | **Screen Interfaces** | Minimal screen callback interfaces (`LoadSaveScreenAPI`, `SettingsPage`, etc.). |
| `hu.openig.multiplayer` | 1 | 13 | **Placeholder** | Reserved multiplayer stub. |
| `com.jcraft.jogg` + `jorbis` | 33 | 11,250 | **Bundled 3rd-Party Codec** | Pure-Java Ogg Vorbis decoder (no native audio libs required). |

---

## 2. Largest / Most Important Runtime Classes

### Core Host & Rendering
- `hu.openig.Startup` (395L) — Entry point, JVM memory guard, `checkInstall()` resource check, `GameWindow` bootstrap.
- `hu.openig.GameWindow` (2,489L) — Top-level `JFrame`, HiDPI supersampling paint pipeline, screen stack (`primary`, `secondary`, `movie`, `statusbar`), keyboard/mouse dispatch, save/load orchestration.
- `hu.openig.screen.CommonResources` (1,386L) — Global singleton-like hub holding `Configuration`, `ResourceLocator`, all `*GFX` registries, `Sounds`, `Music`, `TextRenderer`, `World`, and simulation timer (`doTimerTick`).
- `hu.openig.render.RenderTools` (642L) — Core 2D rendering helpers + our **HiDPI `LOGICAL_SIZES` registry** (`registerLogicalSize`, `logicalWidth`, `logicalHeight`, `drawImageFitted`, `drawImageAspectFitted`, `fill`, `drawCentered`).
- `hu.openig.render.TextRenderer` (631L) — Renders either legacy `charset.png` bitmap glyphs or native Java2D TrueType fonts (`useStandardFonts=true`).

### Gameplay Screens (`hu.openig.screen.items`)
| Class | Lines | Primary Responsibility |
| :--- | ---: | :--- |
| `PlanetScreen` | 7,262 | Isometric colony view, building placement, upgrades, radar, ground battle engine, side panels (`BuildingsPanel`, `BuildingInfoPanel`, `ColonyManagementPanel`, `UpgradePanel`, `InfoPanel`). |
| `SpacewarScreen` | 5,905 | Real-time 2D space combat, ship/fighter movement, weapons/projectiles, formation layouts (`BattleSpaceLayout`), tactical HUD & command buttons. |
| `InfoScreen` | 4,588 | Multi-tab empire overview (colonies, military, financial, buildings, planets, fleets, aliens, inventions). |
| `StarmapScreen` | 3,372 | Full-screen galaxy map, rotating planets, fleets, radar rings, colonization, minimap, custom `ScrollBarPainter`. |
| `EquipmentScreen` | 2,884 | Fleet/planet ship & vehicle loadouts, slots, upgrades, `EquipmentConfigure`, `EquipmentMinimap`. |
| `SkirmishScreen` | 2,513 | Custom skirmish match setup & generator. |
| `LoadSaveScreen` | 2,346 | Save/load manager, campaign settings, audio/video options (`uiScale`, `scaleAllScreens`, `useStandardFonts`). |
| `ResearchProductionScreen` | 2,020 | Combined R&D and manufacturing queues + rotating 3D tech video preview (`TechnologyVideoRenderer`). |
| `DiplomacyScreen` | 1,631 | Alien diplomacy negotiations, stance matrix, talking-head projector animations. |
| `AchievementsScreen` | 1,428 | Achievements & empire statistics graphs. |
| `BridgeScreen` | 1,340 | Flagship bridge (Levels 1–3), message console (`Vétel`/`Adás` 4K titanium right-hinged swing), video projector, walkable hotspots. |
| `DatabaseScreen` | 1,178 | Encyclopedia: alien portraits, flagship deck maps, help topics, spy recording terminal. |
| `StatusbarScreen` | 986 | Persistent top/bottom HUD bars (credits, date, speed, notifications, objectives, quick production/research). |
| `MainScreen` / `SingleplayerScreen` / `BarScreen` / `ShipwalkScreen` / `BattlefinishScreen` / `MovieScreen` | 112–686 each | Menus, flagship bar dialogues, corridor walking transitions, battle results, fullscreen `.ani.gz` video playback. |

### Simulation, AI & Scripting
- `hu.openig.model.World` (2,700+L) — Root mutable game state (planets, fleets, players, diplomacy, battles, talks, walks, bridge, scripting, XML load/save).
- `hu.openig.mechanics.Simulator` (1,158L) — Deterministic time-step simulation (population growth, morale, taxes, production, research, fleet movement, repairs, battle triggers).
- `hu.openig.mechanics.BattleSimulator` (1,130L) — Auto-resolve math for off-screen space & ground battles.
- `hu.openig.mechanics.AI` (676L) + `Planner` (1,072L) + `ColonyPlanner` (1,096L) + `StaticDefensePlanner` (780L) + `OffensePlanner` (773L) + `ExplorationPlanner` (699L) + `AttackPlanner` (609L) + `EconomyPlanner` (559L) + `ColonizationPlanner` (481L) + `ResearchPlanner` (410L) — Modular AI decision planners.
- `hu.openig.scripting.MainCampaignScripting` (1,354L) + 29 `Mission*.java` classes — Story campaign state machine.

---

## 3. HiDPI / 4K Remaster Patch Surface (`54` Modified Files vs. Upstream)

Everything modified from upstream `ImAHungover/open-ig` is cleanly isolated in `git diff` inside `open-ig/` (`+1,065 / -511` lines across 54 files):

| Layer | Modified Files | What Was Changed |
| :--- | :--- | :--- |
| **Build & Config** (2) | `build.gradle`, `open-ig-config.xml` | JDK `options.release = 11` (compiles on OpenJDK 25), include `src/` non-Java resources, `-Xmx4G` heap, `useStandardFonts=true`. |
| **Core Engine & Resource Pipeline** (7) | `Startup.java`, `GameWindow.java`, `Configuration.java`, `ResourceLocator.java`, `RenderTools.java`, `ImageUtils.java`, `CommonResources.java` | Auto-detect `assets-hd/images` & `assets-hd/video`; read 24-byte 1× PNG IHDR header to register exact logical sizes in `RenderTools.LOGICAL_SIZES`; propagate HD scale in `ImageUtils.subimage` & `ResourceLocator.getAnimation`; enable physical-res supersampling in `GameWindow`; scale cursor hotspots proportionally. |
| **Isometric Tile & World Engine** (3) | `Tile.java`, `TileCached.java`, `World.java` | Auto-detect integer `hdScale` on isometric building/terrain strips while keeping logical `imageWidth`/`imageHeight` in 1× coordinates and slicing strips + night lightmaps at physical resolution. |
| **HD Video Decoders** (2) | `VideoRenderer.java`, `TechnologyVideoRenderer.java` | Added `'J'`-chunk 24-bit JPEG frame decoding alongside legacy `'P'`/`'I'` palette chunks. |
| **Game Screens** (22) | `BridgeScreen`, `PlanetScreen`, `SpacewarScreen`, `StarmapScreen`, `DatabaseScreen`, `ResearchProductionScreen`, `EquipmentScreen`, `BarScreen`, `ShipwalkScreen`, `DiplomacyScreen`, `InfoScreen`, `MainScreen`, `SingleplayerScreen`, `LoadSaveScreen`, `LoadingScreen`, `BattlefinishScreen`, `GameOverScreen`, `AchievementsScreen`, `AbandonColonyScreen`, `CustomBalanceScreen`, `MoveColonistsScreen`, `TraitScreen` | Wired `RenderTools.drawImageFitted` / `logicalWidth` / `logicalHeight` for backdrops, panels, buttons, overlays, and `base.setBounds`; added transparent 4K brushed-titanium `Vétel`/`Adás` right-hinged console swing in `BridgeScreen`. |
| **Panels & UI Kit** (18) | `EquipmentConfigure`, `EquipmentMinimap`, `NotificationHistory`, `ObjectivesView`, `QuickPanelButton`, `TechnologySlot`, `ThreePhaseButton`, `TwoPhaseButton`, `VehicleList`, `UIImage`, `UIImageButton`, `UIImageFill`, `UIImageTabButton`, `UIImageTabButton2`, `UIImageToggleButton`, `UIVideoImage`, `UICheckBox`, `IGCheckBox` | All reusable UI widgets size themselves by `RenderTools.logicalWidth/Height` and render via bicubic `RenderTools.drawImageFitted` / logical `RenderTools.fill`. |

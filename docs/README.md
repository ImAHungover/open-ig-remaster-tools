# Open Imperium Galactica (4K Remaster) — Engineering Documentation

> **Workspace:** `/Users/kovacslorant/Projects/imperiums-galactica`  
> **Upstream Repo:** `ImAHungover/open-ig` (Java 11 target, built with Gradle on OpenJDK 25)  
> **Codebase Size:** `575` Java files · `171,424` lines of code · `25` packages (`54` files patched for HiDPI/4K)  
> **Asset Footprint:** `5,512` PNGs (`1.3 GB` HD) · `471` `.ani.gz` FMV videos (`26 GB` HD) · `1,186` audio files (`717 MB`) · `856` XML/map/subtitle data files

---

## Documentation Index

| Document | Purpose |
| :--- | :--- |
| **[ASSET_INVENTORY.md](ASSET_INVENTORY.md)** | Complete inventory of all visual, video, audio, XML/map/DLC, and 4K override assets, plus critical engine constraints (exact-RGB data maps, fonts, Metal upscaler rules). |
| **[CODE_STRUCTURE.md](CODE_STRUCTURE.md)** | Package-by-package & class-by-class map of all 25 Java packages, top screen/engine/AI classes with line counts, and the full 54-file HiDPI/4K patch surface vs. upstream. |
| **[FUNCTIONAL_ARCHITECTURE.md](FUNCTIONAL_ARCHITECTURE.md)** | End-to-end functional documentation of how the game runs (startup, resource overrides, main loop, HiDPI rendering, video decoding, simulation, AI, scripting, audio, saves) + a **Subsystem Replacement Guide**. |
| **[GAME_MECHANICS.md](GAME_MECHANICS.md)** | Source-verified gameplay rules, formulas, and thresholds: colony morale/population/tax/revolt, worker/energy allocation, research & production math, radar & spy satellites, fleet regen & Black Market, combat rules, diplomacy acceptance, AI planners, and all 16 traits. |
| **[CAMPAIGN_STORY_AND_MISSIONS.md](CAMPAIGN_STORY_AND_MISSIONS.md)** | Complete source-verified campaign story & mission scripting reference: 5 promotion levels, galaxy `ViewLimit` bounds, `Mission` event-hook API, and all 27 scripted missions (`Mission1`–`Mission27`) for re-scripting. |
| **[DIALOGUES_AND_INTERACTIONS.md](DIALOGUES_AND_INTERACTIONS.md)** | Declarative XML narrative reference: Bar NPC dialogue state machines (`talks.xml`), all 93 Bridge messages (`bridge.xml`), Psychology test (`test.xml`), Alien diplomacy matrix (`diplomacy.xml`), and Flagship walk graphs (`walks.xml`). |
| **[DATA_CATALOG_AND_SCHEMAS.md](DATA_CATALOG_AND_SCHEMAS.md)** | Complete XML data catalog: 45 buildings, 198 tech items, 12 factions, 105 planets, 14 combat projectiles, 63 space radio chats, 25 traits, 15 XSD schemas, and the `.xml.gz` savegame structure. |
| **[UI_SCREENS_AND_CONTROLS.md](UI_SCREENS_AND_CONTROLS.md)** | Full map of all 31 UI screens (14 native 16:9 viewport vs. 17 aspect-scaled 4:3 rooms/overlays) and global/per-screen keyboard controls. |
| **[AUDIO_AND_LOCALIZATION.md](AUDIO_AND_LOCALIZATION.md)** | Inventory of all 1,186 `.wav`/`.ogg` audio & voiceover files, 6 language packs (`labels.xml` + `.sub` subtitles), and the `assets-hd/audio` remaster hook. |
| **[BUILD_AND_REMASTER_RUNBOOK.md](BUILD_AND_REMASTER_RUNBOOK.md)** | One-page operations guide: Gradle JAR build, macOS deployment, Real-ESRGAN / Nano Banana / `'J'`-chunk video remaster scripts, and Graphify code graph updates. |
| **[TOOLING_AND_CODE_GRAPH.md](TOOLING_AND_CODE_GRAPH.md)** | Real compiler-verified `jdeps` package dependency graph (Mermaid + matrix) and practical recommendations for **Graphify**, **`java2graph`**, **`jdeps`**, and refactoring tools for long-term maintenance. |

### Related Project Trackers & Guidelines
- [VISUAL_ASSET_TRACKER.md](../VISUAL_ASSET_TRACKER.md) — Phase 0–6 visual remaster completion tracker (`100%` complete).
- [NANO_BANANA_GUIDELINE.md](../NANO_BANANA_GUIDELINE.md) — Visual direction, prompt templates, and 4K post-processing pipeline for Nano Banana hero art.

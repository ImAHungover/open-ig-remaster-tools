# UI Screens, Layout Modes & Controls Reference

> **Purpose:** Complete map of all 31 screen classes in [`open-ig/src/hu/openig/screen/items/`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/), distinguishing **native 16:9 responsive screens** from **4:3 aspect-scaled rooms/overlays**, plus their keybindings — essential for future UI redesigns or widescreen outpainting.

---

## 1. Screen Stack & Scaling Model (`ScreenBase.java` & `GameWindow.java`)

- **4-Layer Rendering Order:** `Primary Screen` → `Secondary Overlay (dimmed backdrop)` → `StatusbarScreen (20 px top + 18 px bottom)` → `MovieScreen / LoadingScreen`.
- **Two Layout Modes:**
  1. **Native Full-Viewport (16:9 / arbitrary aspect):** Uses `getInnerWidth() × getInnerHeight()` directly (`StarmapScreen`, `PlanetScreen`, `SpacewarScreen`, `EquipmentScreen`, `StatusbarScreen`, `SkirmishScreen`).
  2. **4:3 Scaled (`scaleDraw(g2, base, margin())` + `scaleMouse(...)`):** Defines a fixed logical `base` rectangle (`640×442` or `620×420`) and scales proportionally to fill the viewport while keeping all click polygons and UI widgets aligned.

---

## 2. Complete Screen Inventory (31 Screens)

### 2.1 Native Full-Viewport Screens (14 Screens)

| Screen Class | `Screens` Enum | Lines | Keybindings / Notes |
| :--- | :--- | :---: | :--- |
| [`PlanetScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/PlanetScreen.java) | `COLONY` | 7,262 | Isometric colony builder + groundwar RTS (`0`–`9` groups, `A`/`M`/`B`/`C`/`D`, `DELETE`, `Arrows`, `ESC`). |
| [`SpacewarScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/SpacewarScreen.java) | `SPACEWAR` | 5,905 | Real-time 2D space combat (`0`–`9` groups, `A` attack, `J`/`V`/`W`, `BACK_SPACE`). Formations from 1× `layout_1–12.png`. |
| [`StarmapScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/StarmapScreen.java) | `STARMAP` | 3,372 | Galaxy map, radar circles, fleet/planet sidebars (`Arrows`, `PgUp`/`PgDn`, `ENTER`, `V`, `ESC`). |
| [`EquipmentScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/EquipmentScreen.java) | `EQUIPMENT` | 2,884 | Fleet/planet ship, fighter, tank, and weapon slot loadout (`ENTER`, `BACK_SPACE`). |
| [`SkirmishScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/SkirmishScreen.java) | `SKIRMISH` | 2,513 | Custom skirmish galaxy, factions, and difficulty setup (`ESC`). |
| [`StatusbarScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/StatusbarScreen.java) | `STATUSBAR` | 986 | Persistent top bar (speed, money, date, objectives toggle) + bottom notification bar + `ObjectivesView` (`TAB`). |
| [`TraitScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/TraitScreen.java) | `TRAITS` | 432 | Skirmish trait point-buy selector (`ESC`). |
| [`MoveColonistsScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/MoveColonistsScreen.java) | *(overlay)* | 428 | Inter-planet colonist transfer modal (`+`, `-`, `ESC`). |
| [`CustomBalanceScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/CustomBalanceScreen.java) | `CUSTOM_BALANCE` | 396 | Balance rule toggles (morale calc mode, etc., `ESC`). |
| [`AbandonColonyScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/AbandonColonyScreen.java) | `ABANDON_COLONY` | 345 | Colony abandonment confirmation modal (`ESC`). |
| [`MovieScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/MovieScreen.java) | `MOVIE` | 342 | Fullscreen `.ani.gz` FMV playback with subtitles (`SPACE`/`ESC` skip). |
| [`VideoScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/VideoScreen.java) | `VIDEOS` | 320 | Unlocked cutscene gallery (`ESC`). |
| [`GameOverScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/GameOverScreen.java) | `GAME_OVER` | 253 | Defeat/dismissal screen. |
| [`CreditsScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/CreditsScreen.java) / [`LoadingScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/LoadingScreen.java) | `CREDITS` / `LOADING` | 197 / 112 | Scrolling credits (`ESC`) and async asset loading screen. |

### 2.2 4:3 Scaled Rooms & Overlays (17 Screens — Candidates for Future 16:9 Outpainting)

| Screen Class | `Screens` Enum | Lines | Keybindings / Notes |
| :--- | :--- | :---: | :--- |
| [`InfoScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/InfoScreen.java) | `INFORMATION_*` | 4,588 | Multi-tab colony/fleet/financial/military/invention/diplomacy encyclopedia (`A`/`D`/`E`/`F`/`Q`, `Arrows`, `PgUp`/`PgDn`, `+`/`-`). |
| [`LoadSaveScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/LoadSaveScreen.java) | `LOAD_SAVE` | 2,346 | Save/Load slots, settings, and audio/video options (`ENTER`, `BACK_SPACE`, `ESC`). |
| [`ResearchProductionScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/ResearchProductionScreen.java) | `RESEARCH` / `PRODUCTION` | 2,020 | 3D rotating tech previews (`TechnologyVideoRenderer`), lab funding, and factory queues. |
| [`DiplomacyScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/DiplomacyScreen.java) | `DIPLOMACY` | 1,631 | Alien negotiations (`diplomacy.xml`) with stance indicators and head videos. |
| [`AchievementsScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/AchievementsScreen.java) | `ACHIEVEMENTS` | 1,428 | Achievement progress & empire statistics (`ESC`). |
| [`BridgeScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/BridgeScreen.java) | `BRIDGE` | 1,340 | Flagship bridge, right-hinged 4K transparent `messages_console.png` swing, and comm video projector (`ESC`). |
| [`DatabaseScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/DatabaseScreen.java) | `DATABASE` | 1,178 | Cabin terminal encyclopedia + Mission 15 spy recording trigger (`onRecordMessage`). |
| [`TradeScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/TradeScreen.java) | `TRADE` | 730 | Black Market buying/selling (`Up`/`Down`, `PgUp`/`PgDn`). |
| [`MainScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/MainScreen.java) | `MAIN` | 686 | Main title menu (`O` options, `ESC`). |
| [`BattlefinishScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/BattlefinishScreen.java) | `BATTLE_FINISH` | 557 | Post-battle casualties and conquest summary (`SPACE`, `ESC`). |
| [`SingleplayerScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/SingleplayerScreen.java) | `SINGLEPLAYER` | 496 | Campaign/DLC selector (`ESC`). |
| [`BarScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/BarScreen.java) | `BAR` | 405 | Flagship bar + interactive NPC dialogues (`talks.xml`, `ESC`). |
| [`ProfileScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/ProfileScreen.java) | `PROFILE` | 369 | Player profile manager (`ENTER`, `BACK_SPACE`, `ESC`). |
| [`ShipwalkScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/ShipwalkScreen.java) | `SHIPWALK` | 332 | First-person flagship corridor navigation (`walks.xml`, `ENTER`, `ESC`). |
| [`TestScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/TestScreen.java) | `TEST` | 325 | Mission 8 psychology test UI (`test.xml`). |
| [`SpyScreen.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/screen/items/SpyScreen.java) | `SPYING` | 91 | Minimal placeholder/stub screen for espionage. |

---

## 3. Global Shortcuts (`GameWindow.java`)

Handled globally before screen dispatch:
- **`F1`–`F11`:** Direct screen switching (Starmap, Colony, Equipment, Production, Research, Information, Diplomacy, Bridge, Bar, etc.).
- **`1` / `2` / `3` / `SPACE`:** Simulation speed `NORMAL` / `FAST` / `ULTRA_FAST` and Pause/Resume.
- **`TAB`:** Toggle `ObjectivesView` checklist overlay.
- **`F12` / `Ctrl+S`:** Quick screenshot / Quick save.

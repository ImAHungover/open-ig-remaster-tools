# Campaign Story & Mission Scripting Reference

> **Purpose:** Complete source-verified reference of the *Imperium Galactica* main campaign story, promotion arc, sector unlock boundaries, mission state-machine architecture, and all 27 scripted missions (`Mission1`–`Mission27`) so the entire campaign can be modified, extended, or re-scripted from scratch.

---

## 1. Two-Layer Campaign Architecture

The campaign is intentionally split into **declarative XML narrative/configuration data** and **imperative Java state machines**:

| Layer | Location | Responsibility |
| :--- | :--- | :--- |
| **Campaign Manifest** | [`scripting.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/scripting.xml) | Registers the scripting controller (`MainCampaignScripting`), all 27 `Mission` classes, galaxy `ViewLimit` bounding rectangles per rank/faction, and the full `<objectives>` tree. |
| **Scripting Controller** | [`MainCampaignScripting.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/MainCampaignScripting.java) | Implements `GameScripting` and `MissionScriptingHelper`; dispatches world events (`onTime`, `onSpacewarFinish`, `onTalkCompleted`, etc.) to all 27 `Mission` instances and persists their state into savegame XML. |
| **Mission State Machines** | [`hu/openig/scripting/missions/Mission1.java` … `Mission27.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission.java) | Each class owns one story arc or event chain (timers, fleet spawns, message triggers, cutscenes, objectives, promotions, and game-over conditions). |
| **Bridge Messages & Cutscenes** | [`bridge.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/bridge.xml) | Maps 26 outgoing (`<send>`) and 67 incoming (`<receive>`) message IDs to `.ani.gz` FMV videos and localization keys. |
| **Bar Dialogues, Test & Diplomacy** | [`talks.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/talks.xml), [`test.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/test.xml), [`diplomacy.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/diplomacy.xml) | Interactive bar conversations (4 NPCs), Dr. Reinhart's 8-question psychology test, and 9 alien race diplomacy scripts. See [`DIALOGUES_AND_INTERACTIONS.md`](file:///Users/kovacslorant/Projects/imperiums-galactica/docs/DIALOGUES_AND_INTERACTIONS.md). |
| **Localized Text** | [`en/labels.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/en/labels.xml), [`hu/labels.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/hu/labels.xml) | Human-readable objective titles, descriptions, fleet names, and test/dialogue strings keyed by `mission-*`, `messages.*`, `test.*`. |

---

## 2. Campaign Progression & Promotion Arc (Levels 1–5)

The campaign is structured into **5 Promotion Levels (Acts)** plus **2 Cross-Level Background Missions** (`Mission26`, `Mission27`). Each promotion expands the player's playable galaxy sector (`<limit-view>`), upgrades the flagship bridge/walkable rooms, unlocks gameplay mechanics (production, research, diplomacy), and activates the next act's mission set.

```mermaid
flowchart TD
    L1["Act 1 — Level 1: Lieutenant<br/>View: (225,400, 120x80)<br/>M1 Rebuild Achilles · M2 Traders · M3 Carrier · M4 Pirates · M5 Thorin"]
    L2["Act 2 — Level 2: Captain<br/>View: (180,360, 200x130)<br/>M6 Achilles Assault · M7 Traders · M8 Psych Test & Vision 1 · M9 Smuggler<br/>M10 Governor · M11 Garthog Raid · M12 Virus · M13 Benson<br/>M14 Virus Carriers · M15 Spy in Bar · M16 Money · M17 Stolen Prototype"]
    L3["Act 3 — Level 3: Commander<br/>View: (150,360, 300x130)<br/>M18 Conquer Garthogs 1-5 · M19 Zeuson Blockade<br/>M20 Vision 2 & Brian · M21 Escort Prototype Destroyer 2"]
    L4["Act 4 — Level 4: Admiral<br/>View: Unlimited Galaxy<br/>M22 Expand (+7 Planets) · M23 Final Vision, Doctor & Android Truth<br/>M24 First Contact with Dargslan"]
    L5["Act 5 — Level 5: Grand Admiral<br/>View: Unlimited · Unbound Colonization<br/>M25 Defeat the Dargslan"]
    WIN["Victory: world.env.winGame()"]
    BG["Cross-Level Monitors<br/>M26 Wife Videos 1-4 & Scaling<br/>M27 Lost-Battle Fire Limit (L1-L2)"]

    L1 -->|"M5 Complete → world.level = 2"| L2
    L2 -->|"M17 Complete → world.level = 3"| L3
    L3 -->|"M18 Complete → world.level = 4"| L4
    L4 -->|"M24 Complete → world.level = 5"| L5
    L5 -->|"M25 Complete"| WIN
    BG -.-> L1
    BG -.-> L2
    BG -.-> L3
    BG -.-> L4
```

### Galaxy Sector Boundaries (`<limit-view>` in `scripting.xml`)

Coordinates are `(x, y, width, height)` in starmap logical pixels:

| Rank / Level | Empire Playable Sector | Garthog Sector | Major Mechanics Unlocked |
| :--- | :--- | :--- | :--- |
| **Level 1 (Lieutenant)** | `225, 400, 120, 80` | `345, 360, 105, 130` | Colony management, basic fleet combat, bridge + cabin (`ship id="1"`). |
| **Level 2 (Captain)** | `180, 360, 200, 130` | `345, 360, 105, 130` | Production, fortifications, Bar & Corridor (`ship id="2"`), Psychology test, Spy recording. |
| **Level 3 (Commander)** | `150, 360, 300, 130` | `150, 360, 300, 130` | Full Garthog war, Research + Production rooms (`ship id="3"`), Lift & Window corridors. |
| **Level 4 (Admiral)** | **Unlimited** | **Unlimited** | Full galaxy exploration, all alien races active, Android plot reveal (`ship id="4"`, ref `3`). |
| **Level 5 (Grand Admiral)** | **Unlimited** | **Unlimited** | Diplomacy room (`ship id="5"`), all AI `colonizationLimit = -1`, final Dargslan war. |

Other alien races have static initial `<limit-view>` boxes during Levels 1–3:
- `Morgath`: `88, 460, 125, 116` | `Sullep`: `225, 482, 442, 175` | `Ychom`: `262, 239, 111, 108`
- `Ecalep`: `847, 557, 110, 88` | `Dargslan`: `405, 0, 597, 240` | `FreeNations`: `594, 266, 185, 157`
- `FreeTraders`: `475, 292, 83, 79` | `Dribs`: `0, 0, 105, 136`

---

## 3. How to Re-Script a Mission (Framework API)

Every mission subclasses [`Mission.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission.java) and overrides only the event hooks it needs. To create a new campaign or replace an existing mission:

1. **Declare objectives** in `scripting.xml` under `<objectives>`.
2. **Register the class** in `scripting.xml` under `<missions><mission class="..."/></missions>`.
3. **Implement a `stage` enum** (e.g., `NONE`, `WAIT`, `RUN`, `DONE`) and persist it in `save(XElement)` / `load(XElement)`.
4. **Use the inherited `Mission` helper methods:**
   - **Timers:** `addMission(String id, int hours)` + `checkMission(String id)` / `checkTimeout(String id)`
   - **Objectives:** `showObjective(String id)`, `setObjectiveState(String id, ObjectiveState.SUCCESS | FAILURE)`
   - **Messages & Media:** `incomingMessage(String id)`, `send(String id)`, `clearSend(String id)`, `world.env.playVideo(String path, Action0 onComplete)`
   - **Dialogues:** `world.currentTalk = "kelly"` (or `"phsychologist"`, `"brian"`, `"doctor"`)
   - **Progression:** `world.level = N` (triggers `onLevelChanged()` across all missions), `world.env.winGame()`, `gameover()`

### Available Event Hooks (`Mission` / `GameScripting`)

| Hook | Triggered When | Used By |
| :--- | :--- | :--- |
| `onTime()` | Every simulation time step (checks timers, fleet proximity, planet counts) | All 27 missions |
| `onLevelChanged()` | `world.level` increments (promotions 1→2→3→4→5) | M1, M6, M8, M18, M22, M25, M26 |
| `onLoaded()` | Savegame loaded (restores active UI/cutscene hooks) | M3, M5, M8, M12 |
| `onMessageSeen(String id)` | Player views an incoming/outgoing bridge message | M3, M5, M12, M14, M15, M16, M17, M23 |
| `onTalkCompleted()` | Player finishes a Bar conversation (`talks.xml`) | M8, M15, M20, M23 |
| `onRecordMessage()` | Player activates recording on the cabin Database terminal | M15 |
| `onSpacewarStart/Finish(SpacewarWorld)` | Real-time space battle starts / ends | M2–M7, M9, M11–M14, M16–M17, M19, M21, M24, M26 |
| `onAutobattleStart/Finish(BattleInfo)` | Auto-resolved battle starts / ends | M2–M7, M9, M11–M14, M16–M17, M19, M21, M24, M26 |
| `onGroundwarFinish(BattleInfo)` | Ground invasion ends | M6, M11, M24 |
| `onSpaceChat(SpacewarWorld, Chat, Node)` | In-battle radio negotiation choice selected | M4, M19 |
| `onFleetAt(Fleet, double x, double y)` | Fleet arrives at destination planet or coordinates | M9, M10, M13–M19, M21 |
| `onFleetsMoved()` | Fleet positions tick on starmap (escort proximity checks) | M5, M13 |
| `onDiscovered(Player, Fleet)` | Radar detects a hidden/enemy fleet | M5, M9, M13 |
| `onConquered(Planet, Player)` / `onLost(Planet)` | Planet changes ownership | M1, M12, M18, M24 |
| `onPlanetInfected(Planet)` / `onPlanetCured(Planet)` | Virus outbreak starts / is cured | M12, M18, M22, M25 |
| `onDeploySatellite(Planet, Player, ResearchType)` | Player deploys a spy/radar satellite | M24 |

---

## 4. Complete Mission-by-Mission Reference (Missions 1–27)

### Act 1 — Level 1: Lieutenant (`M1`–`M5`)

| Mission | Source | Objectives (`scripting.xml` → EN Title) | Summary, Key Messages & Outcomes |
| :--- | :--- | :--- | :--- |
| **Mission 1**<br/>Rebuild Achilles | [`Mission1.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission1.java) | `Mission-1`: Rebuild Achilles<br/>• `Mission-1-Task-1`: Build a Colony Hub<br/>• `Mission-1-Task-2`: Repair or rebuild damaged buildings<br/>`Mission-1-Task-4`: Handle the needs of Achilles<br/>`Mission-1-Task-3`: Handle the needs of other colonies (Naxos, San Sterling) | Initializes Level 1. Player restores Achilles (Colony Hub + power, housing, church, radar, police, fire dept, lab, spaceport) and keeps Achilles, Naxos, and San Sterling from falling. Enables Send messages `Achilles-Check`, `Naxos-Check`, `San Sterling-Check`, `Douglas-Reinforcements-Denied`. Losing a colony triggers fire/game-over. |
| **Mission 2**<br/>Protect Traders | [`Mission2.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission2.java) | `Mission-2`: Protect the traders<br/>• `Mission-2-Task-1/2/3`: Save the trader (×3) | Spawns 3 pirate ambushes on merchant convoys (`Merchant-Under-Attack-1..7`). Saving each trader awards credits; losing too many triggers `Douglas-Fire-Lost-Merchants`. Also schedules `Wife-1` (`Mission-26-Wife-1`) and chains into M3/M4. |
| **Mission 3**<br/>Escort Carrier | [`Mission3.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission3.java) | `Mission-3`: Escort carrier | Colonel Douglas (`Douglas-Carrier`) orders player to escort a friendly Carrier through pirate territory. **Reward:** `1× Shield v1.0` added to inventory. **Failure:** `Douglas-Carrier-Lost`. |
| **Mission 4**<br/>Pirate Battle | [`Mission4.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission4.java) | `Mission-4`: Resolve the Pirate battle near Naxos | Unknown ships near Naxos (`Naxos-Unknown-Ships`). Supports **in-battle radio negotiation** (`onSpaceChat`) — player can either bribe/negotiate with the pirates or destroy them. |
| **Mission 5**<br/>Defend the Thorin | [`Mission5.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission5.java) | `Mission-5`: Escort the flagship Thorin<br/>• `Mission-5-Task-1`: Meet with Admiral Tullen<br/>• `Mission-5-Task-3`: Contact Colonel for reinforcements (optional)<br/>• `Mission-5-Task-2`: Defend the flagship Thorin | Act 1 finale. First Garthog ambush against Admiral Tullen's flagship *Thorin* (`Douglas-Thorin`). Player can send `Douglas-Thorin-Reinforcements`. Ensuring *Thorin* survives triggers `Douglas-Promotion-2` and **promotes player to Level 2 (Captain)**. |

---

### Act 2 — Level 2: Captain (`M6`–`M17`)

| Mission | Source | Objectives (`scripting.xml` → EN Title) | Summary, Key Messages & Outcomes |
| :--- | :--- | :--- | :--- |
| **Mission 6**<br/>Defend Achilles | [`Mission6.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission6.java) | `Mission-6`: Defend Achilles<br/>`Mission-6-Task-1`: Handle colony needs / fortify (build Barracks)<br/>`Mission-6-Task-2`: Produce fighters, destroyers & equipment | Initializes Level 2. Garthog force launches a space + ground assault on Achilles (`Achilles-Come-Quickly`). Teaches ground defense (Barracks/tanks) and ship production. |
| **Mission 7**<br/>Garthog Raiders | [`Mission7.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission7.java) | `Mission-7`: Defend traders<br/>• `Mission-7-Task-1/2`: Save the trader (×2) | Two merchant convoys ambushed by Garthog raiders (`Merchant-Under-Attack-Garthog`). Credit rewards on survival. |
| **Mission 8**<br/>Psych Test & Vision 1 | [`Mission8.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission8.java) | `Mission-8`: Complete the test<br/>`Mission-8-Task-1`: Go to the bar and talk to Dr. Reinhart about your vision | Introduces the central **android/dream mystery**. Player must complete Dr. Catherine Reinhart's 8-question psychology test (`test.xml`) on the bridge — failing triggers `Douglas-Fire-Test` (game over). Later plays the first dream vision cutscene and unlocks `world.currentTalk = "phsychologist"` in the Bar. |
| **Mission 9**<br/>San Sterling Smuggler | [`Mission9.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission9.java) | `Mission-9`: San Sterling smuggler | Three `Unknown` trader fleets approach San Sterling (`San Sterling-Smuggler`). Player must intercept and destroy the real smuggler before it docks without killing innocent traders (`San Sterling-Smuggler-Killed`, `-Escaped`, `-Killed-Innocent`). |
| **Mission 10**<br/>Centronom Governor | [`Mission10.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission10.java) | `Mission-10`: Escort the governor of Centronom | Escort the Governor's fleet from San Sterling to Naxos (`Douglas-Centronom-Governor`). |
| **Mission 11**<br/>Random Garthog Raid | [`Mission11.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission11.java) | `Mission-11`: Imminent Garthog attack | Timed Garthog fleet + ground invasion targeting a random player colony. |
| **Mission 12**<br/>New Caroline Virus | [`Mission12.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission12.java) | `Mission-12`: Virus infection on New Caroline<br/>• `Mission-12-Task-1..5`: Quarantine & build hospitals (multi-wave)<br/>`Mission-12-Task-6`: Report multiple virus infections | Multi-stage bioweapon arc (`INITIAL_DELAY` → `FIRST_MESSAGE` → `FIRST_RUNDOWN` → `SUBSEQUENT_*`). Garthogs repeatedly infect New Caroline (`New Caroline-Garthog-Virus`, `-Again`, `-Breached`, `-Resolved`). Player quarantines the planet, builds hospitals, and sends `Douglas-Report-Viruses`. Chains directly into M14. |
| **Mission 13**<br/>Admiral Benson | [`Mission13.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission13.java) | `Mission-13`: Escort Admiral Benson | Escort Admiral Benson's fleet safely to New Caroline (`Douglas-Admiral-Benson`). Failing to meet or protect him triggers `Douglas-Admiral-Benson-Failed` / `Douglas-Fire-Benson-Miss`. |
| **Mission 14**<br/>Virus Carriers | [`Mission14.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission14.java) | `Mission-14`: Stop the virus carriers | Intercept and destroy the Garthog virus-carrier ships heading toward Empire colonies. Sends `Douglas-Virus-Carriers-Destroyed` on completion. |
| **Mission 15**<br/>The Spy | [`Mission15.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission15.java) | `Mission-15`: The spy<br/>• `Mission-15-Task-1`: Talk to Kelly in the bar<br/>• `Mission-15-Task-2`: Record the spy with cabin terminal<br/>• `Mission-15-Task-3`: Report Dr. Reinhart to Colonel | Narrative espionage arc: (1) Talk to Kelly (`world.currentTalk = "kelly"`), (2) go to Cabin → Database screen and activate recording (`world.allowRecordMessage = true` → `onRecordMessage()` catches Dr. Reinhart), (3) send `Douglas-Report-Spy` on the Bridge. |
| **Mission 16**<br/>Money Carrier | [`Mission16.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission16.java) | `Mission-16`: Escort the money carrier | Escort the Empire money transport (`Douglas-Money`) safely across the sector; supports reinforcement request (`Douglas-Reinforcements-Approved` / `-Denied`). |
| **Mission 17**<br/>Stolen Prototype | [`Mission17.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission17.java) | `Mission-17`: Stolen prototype | Act 2 finale. Garthogs steal an Empire prototype warship (`Douglas-Prototype`). Destroying the Garthog thief fleet triggers `Douglas-Prototype-Success` and **promotes player to Level 3 (Commander)**. Failing triggers `Douglas-Fire-Prototype-Lost`. |

---

### Act 3 — Level 3: Commander (`M18`–`M21`)

| Mission | Source | Objectives (`scripting.xml` → EN Title) | Summary, Key Messages & Outcomes |
| :--- | :--- | :--- | :--- |
| **Mission 18**<br/>Conquer Garthogs | [`Mission18.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission18.java) | `Mission-18`: Defeat the Garthog Empire<br/>• `Mission-18-Task-1..5`: Capture Garthog 1–5<br/>• `Mission-18-Task-6`: Recapture any lost planets | Initializes Level 3 and unlocks full-scale war against the Garthog Empire. Capturing all 5 Garthog planets (`Garthog 1`–`5`) while holding all Empire colonies triggers promotion to **Level 4 (Admiral)**. |
| **Mission 19**<br/>Blockade of Zeuson | [`Mission19.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission19.java) | `Mission-19`: Blockade of Zeuson | Rebel Governor attempts to flee Empire territory (`Douglas-Rebel-Governor`). Uses `onSpaceChat` for in-battle interaction; letting him escape triggers `Douglas-Fire-Governor`. |
| **Mission 20**<br/>Vision 2 & Brian | [`Mission20.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission20.java) | `Mission-20`: More dreams, talk to Brian | Second dream vision cutscene plays, unlocking `world.currentTalk = "brian"` in the Bar to discuss classified military robot research. |
| **Mission 21**<br/>Escort Prototype 2 | [`Mission21.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission21.java) | `Mission-21`: Escort new prototype | Escort the new Destroyer 2 prototype (`Douglas-Prototype-2`) near Centronom against a Garthog ambush. Success triggers `Prototype-Thanks`; failure sends `Douglas-Prototype-2-Failed`. |

---

### Act 4 — Level 4: Admiral (`M22`–`M24`)

| Mission | Source | Objectives (`scripting.xml` → EN Title) | Summary, Key Messages & Outcomes |
| :--- | :--- | :--- | :--- |
| **Mission 22**<br/>Age of Expansion | [`Mission22.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission22.java) | `Mission-22`: Age of expansion (colonize or conquer 7 additional planets) | Initializes Level 4 (removes galaxy `ViewLimit`, activates all alien races). Tracks player planet count until +7 colonies are acquired, then queues M24. |
| **Mission 23**<br/>Final Vision & Android Truth | [`Mission23.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission23.java) | `Mission-23`: I Robot? (talk to Doctor)<br/>`Mission-23-Task-1`: I Robot! (contact Earth robotics center) | Climax of the personal mystery arc: third vision plays → talk to the Doctor in the Bar (`world.currentTalk = "doctor"`) → unlocks outgoing Bridge message `Android` (`messages/android`), revealing the protagonist's android origin. |
| **Mission 24**<br/>First Contact | [`Mission24.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission24.java) | `Mission-24`: First contact (find the Dargslan) | Triggered via satellite recon (`onDeploySatellite`), combat, or conquest in Dargslan territory. Discovering the Dargslan **promotes player to Level 5 (Grand Admiral)**. |

---

### Act 5 — Level 5: Grand Admiral (`M25`) & Cross-Level Monitors (`M26`–`M27`)

| Mission | Source | Objectives (`scripting.xml` → EN Title) | Summary, Key Messages & Outcomes |
| :--- | :--- | :--- | :--- |
| **Mission 25**<br/>Defeat the Dargslan | [`Mission25.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission25.java) | `Mission-25`: Defeat the Dargslan | Final act. Unbinds `colonizationLimit = -1` for all AI players so the galaxy enters total war. Eliminating the Dargslan Empire plays the victory video and calls `world.env.winGame()`. |
| **Mission 26**<br/>Wife Videos & Scaling | [`Mission26.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission26.java) | *(Background — no visible objective)* | Runs across Levels 2–4: schedules personal incoming messages `Wife-2`, `Wife-3`, `Wife-4`, awards generic campaign achievements, and dynamically scales Garthog defense strength. |
| **Mission 27**<br/>Battle Loss Tracker | [`Mission27.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/scripting/missions/Mission27.java) | *(Background — no visible objective)* | Runs during Levels 1–2: monitors cumulative lost battles and triggers `Douglas-Fire-Battle` / `Douglas-Fire-Mistakes` (game over) if the player loses too many engagements. |

---

## 5. Related Documentation

- **[`DIALOGUES_AND_INTERACTIONS.md`](file:///Users/kovacslorant/Projects/imperiums-galactica/docs/DIALOGUES_AND_INTERACTIONS.md)** — Full Bar NPC dialogue state machines (`talks.xml`), all 93 Bridge messages (`bridge.xml`), Psychologist test (`test.xml`), Alien diplomacy matrix (`diplomacy.xml`), and Flagship walk graphs (`walks.xml`).
- **[`FUNCTIONAL_ARCHITECTURE.md`](file:///Users/kovacslorant/Projects/imperiums-galactica/docs/FUNCTIONAL_ARCHITECTURE.md)** — Simulation tick loop, AI, battle engines, and UI screen routing.
- **[`CODE_STRUCTURE.md`](file:///Users/kovacslorant/Projects/imperiums-galactica/docs/CODE_STRUCTURE.md)** — Full Java package map including `hu.openig.scripting`.

# Dialogues, Bridge Messages, Test, Diplomacy & Flagship Walk Reference

> **Purpose:** Exact declarative XML reference for every interactive narrative system in *Imperium Galactica* — Bar NPC state machines, all 93 Bridge video messages, Dr. Reinhart's psychology test, Alien diplomacy scripts, and Flagship room walk graphs — enabling clean re-scripting or full story replacement without guessing IDs or media paths.

---

## 1. Bar Dialogue State Machines (`talks.xml`)

Source: [`open-ig/data/generic/campaign/main/talks.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/talks.xml)  
Engine: `BarScreen.java` loads the active NPC from `world.currentTalk` and fires `onTalkCompleted()` on all missions when a transition reaches `next="end"`.

### 1.1 Dr. Catherine Reinhart — `phsychologist` (Mission 8, Level 2)
*(Note: The XML ID is intentionally spelled `phsychologist` in the original game data.)*

```mermaid
stateDiagram-v2
    [*] --> start: bar/phsychologist_100
    start --> state101: 101 "Hello Doctor. Do You have some time for me?"
    state101 --> state101: 111 About the test / 112 Dreams needing rectification
    state101 --> [*]: 121 "Thank You for Your time. I have to go now." (end)
```

| State | Portrait PNG | Choice ID | Next State | Video / Media | Player Line (EN) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `start` | `bar/phsychologist_100` | `101` | `state101` | `bar/phsychologist_101` | Hello Doctor. Do You have some time for me? |
| `state101` | `bar/phsychologist_101` | `111` | `state101` | `bar/phsychologist_111` | I'd like You to tell me about the test I had to complete. |
| `state101` | `bar/phsychologist_101` | `112` | `state101` | `bar/phsychologist_112` | I have some dreams which need rectification... |
| `state101` | `bar/phsychologist_101` | `121` | `end` | `bar/phsychologist_121` | Thank You for Your time. I have to go now. |

### 1.2 Kelly — `kelly` (Mission 15 — The Spy, Level 2)

```mermaid
stateDiagram-v2
    [*] --> start: bar/kelly_000
    start --> state001: 001 "Greetings, Kelly. What's up?"
    state001 --> state011: 011 "I see you don't really like these situations."
    state011 --> state021: 021 "What do you mean?"
    state021 --> state032: 022 "Do you think an alien slipped onto the ship?"
    state032 --> state041: 032 "I saw someone running out of my room..."
    state041 --> [*]: 041 "Thank you for your advice, Kelly." (end)
    state011 --> [*]: 041 (early exit)
    state021 --> [*]: 041 (early exit)
    state032 --> [*]: 041 (early exit)
```

| State | Portrait PNG | Choice ID | Next State | Video / Media | Player Line (EN) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `start` | `bar/kelly_000` | `001` | `state001` | `bar/kelly_001` | Greetings, Kelly. What's up? |
| `state001` | `bar/kelly_001` | `011` | `state011` | `bar/kelly_011` | I see you don't really like these situations. |
| `state011` | `bar/kelly_011` | `021` / `041` | `state021` / `end` | `bar/kelly_021` / `041` | What do you mean? / Thank you for you advice, Kelly. |
| `state021` | `bar/kelly_021` | `022` / `041` | `state032` / `end` | `bar/kelly_022` / `041` | Do you think an alien could have slipped onto the ship? / *(exit)* |
| `state032` | `bar/kelly_032` | `032` / `041` | `state041` / `end` | `bar/kelly_032` / `041` | Look, I saw someone running out of my room, which was a mess. / *(exit)* |
| `state041` | `bar/kelly_041` | `041` | `end` | `bar/kelly_041` | Thank you for you advice, Kelly. |

### 1.3 Brian — `brian` (Mission 20 — 2nd Vision & Robotics, Level 3)

| State | Portrait PNG | Choice ID | Next State | Video / Media | Player Line (EN) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `start` | `bar/brian_300` | `301` | `state301` | `bar/brian_301` | Hey Brian! Aren't You a little young for a head-tech? |
| `state301` | `bar/brian_301` | `311` | `state311` | `bar/brian_311` | Didn't know I have to do with a military tech-expert... |
| `state301` | `bar/brian_301` | `312` | `state312` | `bar/brian_312` | Do you think there is still a robot research going on? |
| `state311` | `bar/brian_311` | `321` | `state311` | `bar/brian_321` | Tell me, how does this kind of research happen? |
| `state311` | `bar/brian_311` | `323` | `state311` | `bar/brian_323` | Why did You leave development? |
| `state311` | `bar/brian_311` | `331` | `end` | `bar/brian_331` | Thank You for Your help. Enjoy your leave, Brian. |
| `state312` | `bar/brian_312` | `331` | `end` | `bar/brian_331` | Thank You for Your help. Enjoy your leave, Brian. |

### 1.4 Ship's Doctor — `doctor` (Mission 23 — Final Vision & Android Truth, Level 4)

| State | Portrait PNG | Choice ID | Next State | Video / Media | Player Line (EN) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `start` | `bar/doctor_400` | `401` / `402` | `state401` / `state402` | `bar/doctor_401` / `402` | Greetings doctor. What's the situation? / Relaxing, doc? |
| `state401` | `bar/doctor_401` | `411` | `state410` | `bar/doctor_411` | As I know You understand robots? |
| `state402` | `bar/doctor_402` | `412` | `state410` | `bar/doctor_412` | As I know You worked on robotics earlier, aren't you? |
| `state410` | `bar/doctor_411` | `421` | `state421` | `bar/doctor_421` | I'm interested in the research going on Earth. |
| `state421` | `bar/doctor_421` | `431` | `state431` | `bar/doctor_431` | I think I need to speak with him. Can you help me? |
| `state431` | `bar/doctor_431` | `441` | `state441` | `bar/doctor_441` | I must speak with the professor. It's very important.. |
| `state441` | `bar/doctor_441` | `451` | `end` | `bar/doctor_451` | Thank you doc. You helped me a lot. |

---

## 2. Bridge Message Catalog (`bridge.xml`)

Source: [`open-ig/data/generic/campaign/main/bridge.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/bridge.xml)  
All 5 ship levels map to 3 bridge visual tiers (`bridge_level_1`, `bridge_level_2`, `bridge_level_3` reused for Levels 3–5), with panel open/close animations (`messages_appear/open/close_level_1..3` and `projector_extend/retract_level_1..3`).

### 2.1 Outgoing (`<send>`) Messages — 26 Total

| Category | Message IDs | Media Pattern | Triggered By |
| :--- | :--- | :--- | :--- |
| **Colony Status Checks** (6 planets × 3 states = 18) | `{Planet}-Check`, `{Planet}-Come-Quickly`, `{Planet}-Not-Under-Attack` for `Achilles`, `Centronom`, `Naxos`, `New Caroline`, `San Sterling`, `Zeuson` | `messages/{planet}_check`, `_come_quickly`, `_not_under_attack` *(Naxos check uses `naxos_no_problem`)* | M1, M4, M6, general colony monitoring |
| **Douglas Reports & Reinforcements** (7) | `Douglas-Thorin-Reinforcements`, `Douglas-Report-Spy`, `Douglas-Report-Viruses`, `Douglas-Reinforcements-Approved`, `Douglas-Reinforcements-Denied`, `Douglas-Reinforcements-Denied-2`, `Douglas-Virus-Carriers-Destroyed` | `messages/douglas_*` | M1, M5, M6, M12, M14, M15, M16, M18 |
| **Plot Climax** (1) | `Android` | `messages/android` | M23 (after talking to `doctor`) |

### 2.2 Incoming (`<receive>`) Messages — 67 Total

| Category | Count | Message IDs | Media Pattern |
| :--- | :---: | :--- | :--- |
| **Colony Attacks & Generic Viruses** | 18 | `{Planet}-Is-Under-Attack`, `{Planet}-Under-Attack`, `{Planet}-Virus` across Achilles, Centronom, Naxos, New Caroline, San Sterling, Zeuson; plus `Naxos-Unknown-Ships`, `San Sterling-Attack-2` | `messages/{planet}_*` |
| **New Caroline Garthog Virus Arc** | 5 | `New Caroline-Garthog-Virus`, `-Again`, `-Again-Deaths`, `-Breached`, `-Resolved` | `messages/new_caroline_virus*` |
| **San Sterling Smuggler Arc** | 4 | `San Sterling-Smuggler`, `-Escaped`, `-Killed`, `-Killed-Innocent` | `messages/san_sterling_smuggler*` |
| **Wife Personal Arc** | 4 | `Wife-1`, `Wife-2`, `Wife-3`, `Wife-4` | `messages/wife_1..4` |
| **Merchant Distress Calls** | 8 | `Merchant-Under-Attack-1` .. `Merchant-Under-Attack-7`, `Merchant-Under-Attack-Garthog` | `messages/merchant_under_attack_*` |
| **Douglas Mission Orders & Promotions** | 17 | `Douglas-Admiral-Benson`, `-Failed`, `Douglas-Carrier`, `-Lost`, `Douglas-Centronom-Governor`, `Douglas-Money`, `Douglas-Prototype-2`, `-Failed`, `Douglas-Thorin`, `Douglas-Pirates`, `Douglas-Promotion-2`, `Douglas-Prototype`, `Douglas-Prototype-Success`, `Douglas-Rebel-Governor`, `Douglas-Success`, `Prototype-Thanks` | `messages/douglas_*`, `messages/prototype_escort_thanks` |
| **Douglas Dismissal / Game Over Warnings** | 11 | `Douglas-Fire-Battle`, `-Mistakes`, `-No-Order`, `-Test`, `-Lost-Merchants`, `-Lost-Planet`, `-Benson-Miss`, `-Lost-Planet-2`, `-Escort-Failed`, `-Prototype-Lost`, `-Governor` | `messages/douglas_fire_1..8_*` |

---

## 3. Dr. Reinhart's Psychology Test (`test.xml`)

Source: [`open-ig/data/generic/campaign/main/test.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/test.xml) (triggered in **Mission 8**, Level 2).  
Each of the 8 questions awards `0`, `10`, or `20` points — **except `q5/a3`, which awards `-100` points (instant failure → `Douglas-Fire-Test` game over)**.

| Q# | Question Text (EN) | `a1` (Pts) | `a2` (Pts) | `a3` (Pts) |
| :--- | :--- | :--- | :--- | :--- |
| `q1` | I lack self-confidence when it comes to relationships! Do these feelings describe your inner emotions? | Yes. I do lack confidence. (`0`) | I occasionally lack confidence. (`10`) | I am always confident in relationships. (`20`) |
| `q2` | If I need to make spur of the moment decisions, my responses are often: | Based upon logical deductions. (`20`) | Quick judgements affected by pressure. (`10`) | Off the wall assumptions. (`0`) |
| `q3` | When I have minor problematic issues, am I still optimistic? | Yes. (`20`) | Sometimes. (`10`) | Never. (`0`) |
| `q4` | Do I ever let my emotions get the better of me? | Yes. (`0`) | Sometimes. (`10`) | Never. (`20`) |
| `q5` | An inspiring piece of poetry is of more importance than the most powerful weapon. | Nothing compares to a well authored poem. (`20`) | It depends on the mood I'm in. (`0`) | **Mass destruction is the biggest thrill of all (`-100`)** |
| `q6` | I am strong enough to face my fears. | Always. (`20`) | Sometimes. (`10`) | Never. (`0`) |
| `q7` | When I get the blame for situations beyond my control, I feel | I couldn't care less. (`20`) | Concerned. (`10`) | Responsible. (`0`) |
| `q8` | Because rationality does not always get the desired response, you may have to resort to extreme measures! | At the drop of a hat. (`10`) | Only in extenuating circumstances. (`20`) | A compromise will suffice. (`0`) |

---

## 4. Alien Diplomacy Matrix (`diplomacy.xml`)

Source: [`open-ig/data/generic/campaign/main/diplomacy.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/diplomacy.xml)  
Engine: `DiplomacyScreen.java` (unlocked on Flagship Level 5 via `*diplomacy` room).

All **9 alien races** share the same 6 negotiation types, each with race-specific stance modifiers, response lines, and portrait/video assets:
- **Races:** `FreeNations`, `Morgath`, `Ychom`, `Dribs`, `Sullep`, `Dargslan`, `Ecalep`, `FreeTraders`, `Garthog`
- **Negotiation Types:** `DIPLOMATIC_RELATIONS`, `MONEY`, `TRADE`, `ALLY`, `DARGSLAN`, `SURRENDER`

---

## 5. Flagship Walk Graph (`walks.xml`)

Source: [`open-ig/data/generic/campaign/main/walks.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/walks.xml)  
Nodes prefixed with `*` open a full functional game screen (`*bridge`, `*colony`, `*starmap`, `*equipment`, `*information`, `*database`, `*production`, `*research`, `*bar`, `*diplomacy`). Non-`*` nodes are walkable interior rooms with `.ani.gz` transition videos and polygon click hotspots in 640×442 logical coordinates.

| Ship Tier | Levels | Walkable Rooms | Functional Screens Accessible |
| :--- | :---: | :--- | :--- |
| **`ship id="1"`** | 1 | `cabin` | `*bridge`, `*colony`, `*starmap`, `*equipment`, `*information`, `*database` |
| **`ship id="2"`** | 2 | `corridor_bridge`, `corridor_cabin`, `corridor_bar`, `cabin` | All Tier 1 + **`*production`**, **`*bar`** |
| **`ship id="3"`** | 3–4 (`id="4"` refs `3`) | `lift`, `production`, `equipment`, `corridor1`–`3`, `window`, `bar_front`, `cabin`, `cabin_front` | All Tier 2 + **`*research`** (from `production` room) |
| **`ship id="5"`** | 5 | All Tier 3 + `diplomacy_front` | All Tier 3 + **`*diplomacy`** (unlocked off `corridor1`, `bar_front`, `cabin_front`) |

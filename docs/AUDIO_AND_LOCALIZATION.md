# Audio, Music & Localization Reference

> **Purpose:** Complete inventory of all `1,186` audio files (`.wav`/`.ogg`), `6` language packs, `21,568` localization labels, and `687` video subtitle files — ready for a future **HD Audio/Music Remaster** or script/translation overhaul.

---

## 1. Audio Inventory (`open-ig/audio/` — 1,186 Files, 717 MB)

Engine: [`Sounds.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/sound/Sounds.java) (`AudioThread` + `javax.sound.sampled.SourceDataLine`) for SFX/voiceovers; [`Music.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/music/Music.java) + [`OggMusic.java`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/src/hu/openig/music/OggMusic.java) (`com.jcraft.jorbis`) for background music.

- **Format Split:** `1,177` `.wav` files + `9` `.ogg` music tracks.

### 1.1 Language-Independent Audio (`audio/generic/` — 87 Files)

| Folder | Files | Contents |
| :--- | :---: | :--- |
| `generic/music/` | 14 | Background music tracks (`.ogg` + `.wav` loops for starmap, colony, spacewar, groundwar, bridge, diplomacy). |
| `generic/ui/` | 23 | Button clicks, comm/message console deploy SFX (`ui/messages_deploy`, `ui/comm_deploy`), achievement chime. |
| `generic/groundwar/` | 17 | Tank movement, cannon fire, rocket launches, explosions, turret hits. |
| `generic/spacewar/` | 15 | Laser/ion/plasma/meson beams, rockets, shield impacts, ship explosions. |
| `generic/interlude/` | 11 | Cutscene soundscapes & ambient effects. |
| `generic/lose/` | 6 | Game-over / dismissal stingers. |
| `generic/intro/` | 1 | Intro music/SFX stem. |

### 1.2 Localized Voiceovers (`audio/{de,en,es,fr,hu,ru}/` — 1,099 Files)

Each of the 6 languages (`de`, `en`, `es`, `fr`, `hu`, `ru`) ships a complete voiceover pack (~183 files per language):

| Folder | Files / Lang | Contents |
| :--- | :---: | :--- |
| `<lang>/messages/` | 93–94 | Full voice tracks for all Bridge `<send>` and `<receive>` video messages (`bridge.xml`). |
| `<lang>/ui/` | 44–45 | Spoken computer alerts (*"New message"*, *"Research completed"*, *"Enemy fleet detected"*, etc.). |
| `<lang>/bar/` | 24 | Full voice tracks for all Bar NPC dialogue states (`phsychologist`, `kelly`, `brian`, `doctor`). |
| `<lang>/interlude/` | 14–15 | Promotion & dream-vision cutscene voiceovers. |
| `<lang>/intro/` | 3 | Opening intro narration tracks. |
| `<lang>/test/` | 2 | Dr. Reinhart psychology test intro/outro voiceovers. |
| `<lang>/win/` | 1 | Campaign victory narration. |

### 1.3 How to Add an HD Audio Remaster Override (Future Iteration)
1. Register `assets-hd/audio` as the highest-priority audio container in `Configuration.getContainersAutomatically()` (mirroring `assets-hd/images` and `assets-hd/video`).
2. Drop remastered 44.1/48 kHz stereo `.wav` or `.ogg` files into `assets-hd/audio/generic/...` or `assets-hd/audio/hu/...` with matching relative paths — the engine will load them automatically without modifying originals.

---

## 2. Localization & Subtitles (`open-ig/data/<lang>/`)

| Language | Code | `labels.xml` Entries | Video Subtitle Files (`*.sub`) |
| :--- | :---: | :---: | :---: |
| **English** | `en` | `3,579` | `138` |
| **Hungarian** | `hu` | `3,575` | `136` |
| **German** | `de` | `3,557` | `0` |
| **Spanish** | `es` | `3,580` | `138` |
| **French** | `fr` | `3,632` | `138` |
| **Russian** | `ru` | `3,645` | `137` |

- **`labels.xml` Key Prefixes:** `mission-*` (objectives/fleets), `messages.*` (bridge console titles), `test.*` (psychology test), `buildings.*`, `tech.*`, `flagship.moveto.*`, `message.*` (status notifications), `achievement.*`, `diplomacy.*`.
- **Subtitle Format (`*.sub`):** Loaded by `SubtitleManager.java` alongside `.ani.gz` videos; frame-indexed `{startFrame}{endFrame}Text` entries synced to the video's native FPS.

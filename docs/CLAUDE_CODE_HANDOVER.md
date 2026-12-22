# Handover Document for Claude Code — Open Imperium Galactica 4K Remaster

> **Handover Date:** 2026-12-22
> **Workspace:** `/Users/kovacslorant/Projects/imperiums-galactica`
> **Environment:** macOS Apple Silicon (M4 Pro, 24 GB RAM), 21:9 ultrawide display, Hungarian (`hu`) primary game language.

---

## 1. Repository & Deployment State

| Component | Path | Remote / Branch | Notes |
| --- | --- | --- | --- |
| Parent Tools & Docs | `/Users/kovacslorant/Projects/imperiums-galactica` | `origin/main` (`https://github.com/ImAHungover/open-ig-remaster-tools.git`) | Local commits ahead of `origin/main` (ready to push when user asks). |
| Game Engine Submodule | `open-ig/` | `origin/4k-remaster` (`https://github.com/ImAHungover/open-ig.git`) | Built JAR deployed to `/Users/kovacslorant/Documents/Games/Open-Imperium-Galactica/Documents/open-ig-4k.jar`. |
| Live HD Assets | `assets-hd/` (gitignored) | Symlinked into game install `Documents/assets-hd` | Auto-loaded at highest priority by `Configuration.getContainersAutomatically()`. |
| Video Remaster Workspace | `video-remaster/` (gitignored) | Local working dirs per cutscene | All 12 completed side-by-side comparisons symlinked in `video-remaster/00_REVIEW_COMPARISONS/`. |
| Graphify Code Graph | `graphify-out/` (gitignored) | Local AST graph (`11,950` nodes, `37,222` edges) | Use `~/.local/bin/graphify` for codebase queries. |

---

## 2. What Is 100% Complete

### A. 4K/FHD Engine, Backdrops, Audio & Documentation (Phases 1–4)
- **11-Document Engineering & Story Suite (`docs/`):** Full codebase, mechanics, campaign story/missions, dialogues, schemas, UI controls, audio/localization, and build runbook (`docs/README.md`).
- **Engine 4K/FHD & 21:9 Ultrawide Fixes (`open-ig/`):**
  - Fast bilinear `RenderTools.drawImageFitted`, HiDPI crisp text (`TextRenderer`), scaled rounded-pill subtitles (`MovieScreen.paintLabel()`).
  - Native **16:9 widescreen** playback in `MovieScreen.java` for `1280×720` Track C Veo cutscenes (while legacy 4:3 videos stay 4:3).
  - Fixed `StarmapScreen.java` click hit-testing (`logicalWidth/Height`), `BridgeScreen.java` translucent right-edge `ÜZENETEK` tab clamped to 16:9 edge on 21:9 monitors, and removed haloed `tile_1x1*.png` selection masks from `assets-hd/images/generic/colony/`.
- **12 / 12 Widescreen 4K Hero Room Backdrops:** `start_1–3`, `bridge_level_1–3`, `bar_level_2–3`, `cabin_level_1–3`, `diplomacy_normal` (4:3 backups in `assets-hd/4x3-backup/generic/`).
- **38 / 38 Flagship Cutscenes 4× Upscaled Baseline:** `1280×800` Real-ESRGAN fallback `.ani.gz` in `assets-hd/video/`.
- **444 / 444 HD Audio Tracks:** Remastered to 48 kHz 16-bit PCM WAV (`869 MB` in `assets-hd/audio/`, covering `generic/`, `hu/`, and `en/`).

### B. Track C — AI Video Cutscene Remastering (`12` Completed · `65` Veo Shots)
Full status table lives in [docs/VIDEO_REMASTER_TRACKER.md](VIDEO_REMASTER_TRACKER.md).

- **Tier 1 (2/5 Done):**
  1. `intro_1` — 30 Veo shots (`3m 23s`, 5-act Hero-Anchor locked + 6 polish fixes)
  2. `intro_3` — 10 Veo shots (`57.0s`, `--refs` locked desert robots & Humvees)
- **Tier 2 — 100% COMPLETE (10/10 Done):**
  3. `flagship_arrival` — 5 Veo shots (`33.1s`, pure blue-violet black-hole arrival)
  4. `colony_ship_arrival` — 3 Veo shots (`25.1s`, blue-violet black-hole, 2 colony ships emerging out of event horizon)
  5. `colony_ship_arrival_2` — 2 Veo shots (`15.0s`, reused black-hole opener + head-on emerging colony ship)
  6. `escort` — 5 Veo shots (`32.5s`, Start→End locked `shot_01→02` freighter reveal + consistent fleet)
  7. `merchant_attacked` — 4 Veo shots (`26.7s`, fresh v2 sleek dark-bronze interceptors + shared `escort` freighter)
  8. `merchant_destroyed` — 2 Veo shots (`15.2s`, shared freighter & bronze interceptor + stern reactor detonation)
  9. `deploy_hubble` — 1 continuous 190-frame Veo shot (`11.5s`)
  10. `deploy_satellite` — 1 continuous 190-frame Veo shot (`11.5s`)
  11. `deploy_spy_satellite_1` — 1 continuous 190-frame Veo shot (`7.3s`)
  12. `deploy_spy_satellite_2` — 1 continuous 190-frame Veo shot (`8.5s`, v3 single planetary horizon + stealth fly-away)

All 12 side-by-side comparisons are indexed at `video-remaster/00_REVIEW_COMPARISONS/01_*` through `12_*`.

---

## 3. Exact Current Stopping Point (Pick Up Here!)

We are at **Step 2** of the **5-Step Review-First Flow** for the first two **Tier 3 Story Interludes**:
1. **`take_prisoner`** (`generic/interlude/take_prisoner.ani.gz`, `40.55s`, ~6 shots)
   - 1996 original already exported with Hungarian audio: `video-remaster/take_prisoner/take_prisoner_original_1996.mp4`
2. **`spy_on_johnson`** (`generic/interlude/spy_on_johnson.ani.gz`, `29.26s`, ~4 shots)
   - 1996 original already exported with Hungarian audio: `video-remaster/spy_on_johnson/spy_on_johnson_original_1996.mp4`

**Immediate Next Action:** Ask the user for their art-direction notes on `take_prisoner` and `spy_on_johnson` (or confirm `go`), extract scene cuts locally, generate consistent 16:9 keyframes, run Veo in Google Flow (`https://flow.google.com/`), assemble live `.ani.gz` + `--compare-mp4`, and open the side-by-side comparison in QuickTime.

---

## 4. Mandatory 5-Step Review-First Video Workflow

Always follow this exact sequence for every cutscene:

1. **Export & Watch 1996 Original First (before any AI generation):**
   ```bash
   AUD=$(ls assets-hd/audio/hu/interlude/<name>.wav assets-hd/audio/generic/interlude/<name>.wav 2>/dev/null | head -n 1)
   uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 tools/export_original_mp4.py \
     --entry generic/<cat>/<name>.ani.gz \
     --audio "$AUD" \
     --out video-remaster/<name>/<name>_original_1996.mp4
   open video-remaster/<name>/<name>_original_1996.mp4
   ```
2. **Collect User Art-Direction Inputs:** Capture notes on tone, flight direction, effects, and ship/character consistency.
3. **Extract Cuts → Consistent 16:9 Keyframes → Google Flow Veo:**
   - Extract untouched 1996 cuts & frames from `open-ig/install/open-ig-video-*.zip` using `tools/storyboard_cutscene.py` (or locally via `load_ani_jpegs` + `detect_scene_cuts` when avoiding API calls).
   - Generate 1 Hero Anchor keyframe per Act/subject, then lock remaining shots to it with `--refs` (or generate keyframes directly in Google Flow's Image mode).
   - Always visually inspect generated keyframes before Veo!
   - Run Google Flow Veo (`720p`, `16:9`, `8s`, `Video -> Frames` mode — or pure `Text to Video` for single-shot `≤190 frame` orbital scenes).
4. **Assemble Live `.ani.gz` + Side-by-Side Comparison MP4:**
   ```bash
   uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 tools/assemble_cutscene.py \
     --dir video-remaster/<name> \
     --preview-mp4 video-remaster/<name>/<name>_veo_16x9_full_audio.mp4 \
     --compare-mp4 video-remaster/<name>/<name>_before_vs_after.mp4 \
     --audio "$AUD"
   ln -sf ../<name>/<name>_before_vs_after.mp4 video-remaster/00_REVIEW_COMPARISONS/<NN>_<name>_compare.mp4
   open video-remaster/<name>/<name>_before_vs_after.mp4
   ```
5. **Fine-Tune & Update Tracker:** Polish any individual shot if needed, mark `✅ Done` in `docs/VIDEO_REMASTER_TRACKER.md`, and commit.

---

## 5. Locked Visual Style & Hard-Won Lessons

- **Hyperspace Portals:** Cool **cyan-violet-white gravitational black-hole/wormhole** aesthetic (`video-remaster/flagship_arrival/02_keyframes_4k/shot_02.png`). **Never** use red concentric circles or orange/red flames; arriving ships must physically emerge *out of* the event horizon.
- **Merchant Convoy Continuity:** Reuse `video-remaster/escort/02_keyframes_4k/shot_02.png` (white-ribbed segmented merchant freighter) and `video-remaster/merchant_attacked_v2/02_keyframes_4k/shot_01.png` (sleek dark-bronze twin-nacelle pirate interceptors) whenever those ship classes appear.
- **Audio vs. Video FPS Sync:** `open-ig` `.ani.gz` headers often list `17.89 fps` while `framerates.xml` adjusts in-game speed to match `.wav` length. `assemble_cutscene.py --audio` automatically syncs preview/comparison FPS to `nframes / audio_sec`.
- **Single-Shot Orbital Cutscenes (`≤190 frames`):** Map 1:1 to one 8s (192-frame) Veo clip — zero jump cuts and zero manual uploads.
- **Start→End Frame Locking in Flow:** Great for revealing a ship from an edge (`escort` `shot_01→02`), but avoid when a long ship hull spans distant camera angles (causes hull stretching/backward motion — use independent Start-frame shots instead).
- **Avoid Franchise Words in Flow Prompts:** Words like `"starfighter"` can trigger Google Flow's third-party IP filter; use generic sci-fi terms (`"spacecraft"`, `"interceptor"`, `"carrier"`, `"freighter"`, `"aircraft"`).
- **Do NOT Retry Local LivePortrait on 1996 Talking Heads:** Previously tested (`bar/kelly_001`) and removed (`tools/liveportrait/` deleted) — 1996 `640×240` mouths (~8 dithered pixels) cause chaotic lip jitter.

---

## 6. Credentials, Quotas & Remaining Roadmap

- **Google Flow (`https://flow.google.com/`):** Topped up and active for Veo 720p video generation and Flow Image generation.
- **AI Studio API Key (`.env.local`):** Currently at `402 Payment Required` unless the user tops up via Google Cloud Billing (`https://console.cloud.google.com/billing`).
- **Remaining `21` Flagship Cutscenes (in priority order):**
  1. **Tier 3 Story Interludes:** `take_prisoner` (~6), `spy_on_johnson` (~4), `retake_prototype` (~9), `deploy_hubble_2` (~11)
  2. **Tier 3 Dreams & Demotions:** `dream_1`–`dream_4` (2–7 each), `fired_level_1` (~3), `fired_level_3` (~5)
  3. **Tier 1 Intro & Finale:** `intro_2` (`4m 50s`, ~45 shots in 5 batches), `gt_interactive_intro` (~16), `win` (`2m 10s`, ~20)
  4. **Tier 4 Level Intros:** `level_2_intro` (~16), `level_5_intro` (~15), `level_4_intro` (~20), `thorin_escort` (~22), `level_3_intro` (~38)

---

## 7. Quick-Start Prompt for Claude Code

You can start your Claude Code session in `/Users/kovacslorant/Projects/imperiums-galactica` with:
> *"Read `CLAUDE.md`, `docs/CLAUDE_CODE_HANDOVER.md`, and `docs/VIDEO_REMASTER_TRACKER.md`. Let's continue Track C video remastering starting from `take_prisoner` and `spy_on_johnson`."*

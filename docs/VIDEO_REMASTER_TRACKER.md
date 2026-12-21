# Track C — AI Video Cutscene Remaster Plan & Tracker

> **Pipeline:** Original 1996 `.ani.gz` → Real Scene-Cut Detection + Gemini Vision Action Prompts (`tools/storyboard_cutscene.py`) → Act-Locked Hero-Ref 16:9 Keyframes (Nano Banana) → Google Flow Veo 720p 16:9 → Full-Audio Synced Preview & Live `.ani.gz` (`tools/assemble_cutscene.py`).
>
> **In-Game Playback:** `MovieScreen.java` automatically renders `1280×720` Track C cutscenes at native **16:9 widescreen**, while legacy 4:3 Real-ESRGAN upscaled cutscenes continue playing at 4:3.

---

## Overall Progress

- **Track C (Veo 16:9 Remastered):** `5` completed (`intro_1`, `intro_3`, `flagship_arrival`, `colony_ship_arrival`, `colony_ship_arrival_2`) · `0` in progress
- **Fallback Baseline:** All `38` flagship story cutscenes already have 4× Real-ESRGAN upscaled `.ani.gz` (`1280×800`) in `assets-hd/video/` from Phase 3.

---

## Tier 1 — Intro Trilogy & Campaign Finale

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| ✅ Done | `generic/intro/intro_1.ani.gz` | `open-ig-video-06-0.8.zip` | 3m 24s | 30 | Act-locked 5-act remaster + 6 polish fixes (`shot_02–04, 06, 17, 19`). Live in `assets-hd/`. |
| ⏳ Pending | `generic/intro/intro_2.ani.gz` | `open-ig-video-07-0.8.zip` | 4m 50s | ~45 | Largest intro sequence; run in 4–5 batches once Flow credits are topped up. |
| ✅ Done | `generic/intro/intro_3.ani.gz` | `open-ig-video-06-0.8.zip` | 50.4s | 10 | Consistent `--refs` desert robots & Humvees + full 57.02s audio-synced preview. Live in `assets-hd/`. |
| ⏳ Pending | `generic/intro/gt_interactive_intro.ani.gz` | `open-ig-video-06-0.8.zip` | 1m 46s | ~16 | Publisher intro logo/montage. |
| ⏳ Pending | `generic/win/win.ani.gz` | `open-ig-video-01.zip` | 2m 10s | ~20 | Campaign victory finale. |

---

## Tier 2 — High-Impact Short Cutscenes (2–5 Shots Each)

Best visual payoff per Google Flow credit — seen frequently or at iconic campaign milestones.

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| ✅ Done | `generic/interlude/flagship_arrival.ani.gz` | `open-ig-video-04-0.8.zip` | 33.5s | 5 | Pure blue-violet black-hole 5-shot Veo remaster + full audio-synced preview. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/colony_ship_arrival.ani.gz` | `open-ig-video-04-0.8.zip` | 24.7s | 3 | Cool cyan-violet black-hole 3-shot Veo remaster matching `flagship_arrival` + full audio-synced preview. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/colony_ship_arrival_2.ani.gz` | `open-ig-video-04-0.8.zip` | 14.5s | 2 | Cool cyan-violet black-hole 2-shot remaster (reused black-hole opener + 5-engine colony ship). Live in `assets-hd/`. |
| ⏳ Pending | `generic/interlude/escort.ani.gz` | `open-ig-video-04-0.8.zip` | 32.4s | ~5 | Fleet escort mission cutscene. |
| ⏳ Pending | `generic/interlude/merchant_attacked.ani.gz` | `open-ig-video-04-0.8.zip` | 26.4s | ~4 | Pirates ambushing merchant convoy. |
| ⏳ Pending | `generic/interlude/merchant_destroyed.ani.gz` | `open-ig-video-04-0.8.zip` | 12.9s | ~2 | Merchant convoy destroyed. |
| ⏳ Pending | `generic/interlude/deploy_hubble.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | ~2 | Orbital telescope launch. |
| ⏳ Pending | `generic/interlude/deploy_satellite.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | ~2 | Orbital satellite launch (reused repeatedly). |
| ⏳ Pending | `generic/interlude/deploy_spy_satellite_1.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | ~2 | Spy satellite 1 launch. |
| ⏳ Pending | `generic/interlude/deploy_spy_satellite_2.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | ~2 | Spy satellite 2 launch. |

---

## Tier 3 — Mid-Size Story Interludes & Dreams (3–11 Shots Each)

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| ⏳ Pending | `generic/interlude/take_prisoner.ani.gz` | `open-ig-video-06-0.8.zip` | 39.7s | ~6 | Capturing the rebel prisoner. |
| ⏳ Pending | `generic/interlude/spy_on_johnson.ani.gz` | `open-ig-video-06-0.8.zip` | 28.8s | ~4 | Spy mission on Johnson. |
| ⏳ Pending | `generic/interlude/retake_prototype.ani.gz` | `open-ig-video-05-0.8.zip` | 58.7s | ~9 | Retaking the stolen prototype ship. |
| ⏳ Pending | `generic/interlude/deploy_hubble_2.ani.gz` | `open-ig-video-04-0.8.zip` | 1m 13s | ~11 | Deploying Hubble 2 telescope. |
| ⏳ Pending | `generic/interlude/dream_1.ani.gz` | `open-ig-video-04-0.8.zip` | 16.2s | ~2 | Campaign dream 1. |
| ⏳ Pending | `generic/interlude/dream_2.ani.gz` | `open-ig-video-04-0.8.zip` | 22.9s | ~4 | Campaign dream 2. |
| ⏳ Pending | `generic/interlude/dream_3.ani.gz` | `open-ig-video-04-0.8.zip` | 16.8s | ~3 | Campaign dream 3. |
| ⏳ Pending | `generic/interlude/dream_4.ani.gz` | `open-ig-video-04-0.8.zip` | 45.6s | ~7 | Campaign dream 4. |
| ⏳ Pending | `generic/lose/fired_level_1.ani.gz` | `open-ig-video-01.zip` | 22.4s | ~3 | Demotion/fired cutscene (Level 1). |
| ⏳ Pending | `generic/lose/fired_level_3.ani.gz` | `open-ig-video-01.zip` | 33.5s | ~5 | Demotion/fired cutscene (Level 3). |

---

## Tier 4 — Major Level Intros & Long Story Sequences (15–38 Shots Each)

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| ⏳ Pending | `generic/interlude/level_2_intro.ani.gz` | `open-ig-video-04-0.8.zip` | 1m 45s | ~16 | Promotion to Level 2 (Captain). |
| ⏳ Pending | `generic/interlude/level_3_intro.ani.gz` | `open-ig-video-05-0.8.zip` | 4m 09s | ~38 | Promotion to Level 3 (Commander). |
| ⏳ Pending | `generic/interlude/level_4_intro.ani.gz` | `open-ig-video-04-0.8.zip` | 2m 09s | ~20 | Promotion to Level 4 (Admiral). |
| ⏳ Pending | `generic/interlude/level_5_intro.ani.gz` | `open-ig-video-05-0.8.zip` | 1m 36s | ~15 | Promotion to Level 5 (Grand Admiral). |
| ⏳ Pending | `generic/interlude/thorin_escort.ani.gz` | `open-ig-video-05-0.8.zip` | 2m 22s | ~22 | Thorin escort sequence. |

---

## Standard Remaster Runbook (Per Cutscene)

1. **Detect cuts & generate Vision prompts (no keyframes yet):**
   ```bash
   uv run --with opencv-python-headless python3 tools/storyboard_cutscene.py \
     --ani assets-hd/video/generic/<cat>/<name>.ani.gz \
     --zip open-ig/install/<zip> \
     --entry generic/<cat>/<name>.ani.gz \
     --out video-remaster/<name> --skip-remaster
   ```
2. **Generate 1 Hero Anchor keyframe per Act/subject, then lock remaining shots with `--refs`:**
   ```bash
   uv run --with opencv-python-headless python3 tools/storyboard_cutscene.py \
     --ani assets-hd/video/generic/<cat>/<name>.ani.gz \
     --out video-remaster/<name> --only-shots shot_01 --force

   uv run --with opencv-python-headless python3 tools/storyboard_cutscene.py \
     --ani assets-hd/video/generic/<cat>/<name>.ani.gz \
     --out video-remaster/<name> --refs video-remaster/<name>/02_keyframes_4k/shot_01.png \
     --only-shots shot_02,shot_03,... --force
   ```
3. **Google Flow Veo Generation:** Drag `02_keyframes_4k/` (in ≤10-shot batches) into a `+ New project` in Google Flow → run Video `Frames` (`720p`, `16:9`) → download MP4s into `03_veo_outputs/shot_XX.mp4`.
4. **Assemble live `.ani.gz` + full audio-synced preview MP4:**
   ```bash
   uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 tools/assemble_cutscene.py \
     --dir video-remaster/<name> \
     --preview-mp4 video-remaster/<name>/<name>_veo_16x9_full_audio.mp4 \
     --audio assets-hd/audio/<lang>/<cat>/<name>.wav
   ```
5. **Update this tracker** (`✅ Done`) and commit tracker updates to `main`.

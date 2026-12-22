# Track C — AI Video Cutscene Remaster Plan & Tracker

> **Pipeline:** Original 1996 `.ani.gz` → Real Scene-Cut Detection + Gemini Vision Action Prompts (`tools/storyboard_cutscene.py`) → Act-Locked Hero-Ref 16:9 Keyframes (Nano Banana) → Google Flow Veo 720p 16:9 → Full-Audio Synced Preview & Live `.ani.gz` (`tools/assemble_cutscene.py`).
>
> **In-Game Playback:** `MovieScreen.java` automatically renders `1280×720` Track C cutscenes at native **16:9 widescreen**, while legacy 4:3 Real-ESRGAN upscaled cutscenes continue playing at 4:3.

---

## Overall Progress (Updated 2026-12-22)

- **Track C (Veo 16:9 Remastered, Live in `assets-hd/`):** **`12` completed** (`intro_1`, `intro_3`, **100% of Tier 2: 10/10**) · **`2` in Step 2 (1996 originals exported & awaiting art-direction inputs):** `take_prisoner`, `spy_on_johnson` · **`21` pending**
- **Unified Side-by-Side Review Folder:** `video-remaster/00_REVIEW_COMPARISONS/` (`01_intro_1_compare.mp4` through `12_deploy_spy_satellite_2_compare.mp4`, all full-audio synced `1996 Original` vs. `Veo 16:9`).
- **Fallback Baseline:** All `38` flagship story cutscenes already have 4× Real-ESRGAN upscaled `.ani.gz` (`1280×800`) in `assets-hd/video/` from Phase 3, plus 12/12 widescreen 4K UI backdrops and 444/444 48 kHz HD WAV audio tracks.

### Proven Production Rules & Style Locks
- **Hyperspace Portals (`flagship_arrival`, `colony_ship_arrival`, `colony_ship_arrival_2`):** Always use the cool **cyan-violet-white gravitational black-hole/wormhole** aesthetic — NO red concentric circles, NO orange/red flames, and ships must physically emerge *out of* the event horizon.
- **Merchant Convoy Arc (`escort` → `merchant_attacked` → `merchant_destroyed`):** All 3 share the exact same white-and-dark-grey segmented-spine merchant freighter (`escort/02_keyframes_4k/shot_02.png`) and sleek dark-bronze twin-nacelle pirate interceptors (`merchant_attacked_v2/02_keyframes_4k/shot_01.png`).
- **Short Orbital Cutscenes (`≤190 frames`):** Map 1:1 to a single continuous 8s (192-frame) Veo Text-to-Video shot — zero mid-video cuts and zero manual uploads needed.
- **Start→End Frame Locking:** Use for smooth ship reveals (`escort` `shot_01→02`), but avoid when a long ship hull could stretch between distant angles (`merchant_attacked` v2 uses clean independent Start-frame shots).
- **Tool / Quota Notes:** Google Flow is topped up (supports both Text-to-Video and Image generation). Built-in `image-generator` hit its 96h cap on Dec 21 (~resets Dec 25); AI Studio `.env.local` returns `402` unless topped up via Google Cloud Billing.

### Prioritized Next Plan
1. **Tier 3 — Story Interludes (Immediate Next):** Finish **`take_prisoner`** (`40.55s`, ~6 shots) and **`spy_on_johnson`** (`29.26s`, ~4 shots) — 1996 originals are already exported and ready for art-direction notes; then **`retake_prototype`** (~9 shots) and **`deploy_hubble_2`** (~11 shots).
2. **Tier 3 — Campaign Dreams & Demotions:** **`dream_1`–`dream_4`** (2–7 shots each) + **`fired_level_1` / `fired_level_3`** (3–5 shots each).
3. **Tier 1 — Complete Intro Trilogy & Finale:** **`intro_2`** (`4m 50s`, ~45 shots in 5 batches), **`gt_interactive_intro`** (~16 shots), and **`win`** (`2m 10s`, ~20 shots).
4. **Tier 4 — Major Level Intros & Long Sequences:** **`level_2_intro`** (~16), **`level_5_intro`** (~15), **`level_4_intro`** (~20), **`thorin_escort`** (~22), **`level_3_intro`** (~38).

---

## Review Feedback & Polish Queue

Captured during side-by-side review — held until user asks to batch-fix:

| Status | Cutscene | Timestamp / Shot | Feedback & Fix Plan |
| --- | --- | --- | --- |
| 📝 Logged | `intro_3` | `00:32` (`shot_06`) | Robot heads are inconsistent (left two have gun-turret heads, center has yellow eyes, right has small dark head). Make all 4 robots have the **exact same rounded metallic humanoid head with two glowing red eyes** matching `shot_08.png`. |
| 📝 Logged | `colony_ship_arrival` | `00:09` (`shot_02`) | Lower cylindrical colony ship has glowing blue turbine/engine lights on its **front nose** (facing left) instead of its stern. Clean up the front bow so it's a solid nose/cockpit with engine glow only at the rear. |

---

## Tier 1 — Intro Trilogy & Campaign Finale

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| ✅ Approved | `generic/intro/intro_1.ani.gz` | `open-ig-video-06-0.8.zip` | 3m 24s | 30 | Act-locked 5-act remaster + 6 polish fixes (`shot_02–04, 06, 17, 19`). **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ⏳ Pending | `generic/intro/intro_2.ani.gz` | `open-ig-video-07-0.8.zip` | 4m 50s | ~45 | Largest intro sequence; run in 4–5 batches once Flow credits are topped up. |
| ✅ Done | `generic/intro/intro_3.ani.gz` | `open-ig-video-06-0.8.zip` | 50.4s | 10 | Consistent `--refs` desert robots & Humvees + full 57.02s audio-synced preview. Live in `assets-hd/`. |
| ⏳ Pending | `generic/intro/gt_interactive_intro.ani.gz` | `open-ig-video-06-0.8.zip` | 1m 46s | ~16 | Publisher intro logo/montage. |
| ⏳ Pending | `generic/win/win.ani.gz` | `open-ig-video-01.zip` | 2m 10s | ~20 | Campaign victory finale. |

---

## Tier 2 — High-Impact Short Cutscenes (2–5 Shots Each)

Best visual payoff per Google Flow credit — seen frequently or at iconic campaign milestones.

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| ✅ Approved | `generic/interlude/flagship_arrival.ani.gz` | `open-ig-video-04-0.8.zip` | 33.5s | 5 | Pure blue-violet black-hole 5-shot Veo remaster. **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/colony_ship_arrival.ani.gz` | `open-ig-video-04-0.8.zip` | 24.7s | 3 | Cool cyan-violet black-hole 3-shot Veo remaster matching `flagship_arrival` + full audio-synced preview. Live in `assets-hd/`. |
| ✅ Approved | `generic/interlude/colony_ship_arrival_2.ani.gz` | `open-ig-video-04-0.8.zip` | 14.5s | 2 | Cool cyan-violet black-hole 2-shot remaster (head-on emergence). **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ✅ Approved | `generic/interlude/escort.ani.gz` | `open-ig-video-04-0.8.zip` | 32.4s | 5 | Hero-fleet-locked 5-shot deep-space escort remaster. **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/merchant_attacked.ani.gz` | `open-ig-video-04-0.8.zip` | 26.4s | 4 | Cross-cutscene freighter locked to `escort` + Start→End `shot_03→04` glide + 3 consistent pirate raiders. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/merchant_destroyed.ani.gz` | `open-ig-video-04-0.8.zip` | 12.9s | 2 | Cross-cutscene freighter & bronze interceptor locked to `merchant_attacked` v2 + stern reactor detonation. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/deploy_hubble.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | 1 | Single continuous 190-frame Veo 16:9 shot (unfolding telescope petals above blue planet). Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/deploy_satellite.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | 1 | Single continuous 190-frame Veo 16:9 shot (orbital relay satellite extending antennae). Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/deploy_spy_satellite_1.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | 1 | Single continuous 190-frame Veo 16:9 shot (stealth cyan-thruster spy sat past purple nebula). Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/deploy_spy_satellite_2.ani.gz` | `open-ig-video-04-0.8.zip` | 10.6s | 1 | Single continuous 190-frame Veo 16:9 shot (amber-thruster recon sat beneath inverted horizon). Live in `assets-hd/`. |

---

## Tier 3 — Mid-Size Story Interludes & Dreams (3–11 Shots Each)

| Status | Cutscene | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | ---: | ---: | --- |
| 🔄 In Progress | `generic/interlude/take_prisoner.ani.gz` | `open-ig-video-06-0.8.zip` | 39.7s | ~6 | Step 1 done (`take_prisoner_original_1996.mp4` exported with HU audio); awaiting Step 2 user notes. |
| 🔄 In Progress | `generic/interlude/spy_on_johnson.ani.gz` | `open-ig-video-06-0.8.zip` | 28.8s | ~4 | Step 1 done (`spy_on_johnson_original_1996.mp4` exported with HU audio); awaiting Step 2 user notes. |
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

## Standard Remaster Runbook (5-Step Review-First Flow)

1. **Watch the 1996 Original First (Before Any AI Generation):**
   Export the untouched 1996 cutscene with synced audio and open it in QuickTime so you can review the original pacing, camera angles, and story beats first:
   ```bash
   uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 tools/export_original_mp4.py \
     --entry generic/<cat>/<name>.ani.gz \
     --audio assets-hd/audio/<lang>/<cat>/<name>.wav \
     --out video-remaster/<name>/<name>_original_1996.mp4
   open video-remaster/<name>/<name>_original_1996.mp4
   ```
2. **Collect User Art-Direction Inputs:**
   Capture your notes on tone, visual style, ship/character consistency, flight directions, and effects (e.g., *"cool cyan-violet black hole, no red circles, no flames"*, *"ship emerging head-on out of the portal"*).
3. **Process & Remaster (Cuts → Keyframes → Google Flow Veo):**
   - Extract real scene cuts and 1996 frames into `video-remaster/<name>/01_originals/`.
   - Generate consistent, Hero-Anchor-locked 16:9 keyframes (`02_keyframes_4k/`) incorporating your exact art-direction inputs, inspect them visually, and open in Finder.
   - Drag keyframes into a `+ New project` in **Google Flow** (in ≤10-shot batches) → generate 720p 16:9 Veo clips (`Video -> Frames`) → download into `03_veo_outputs/shot_XX.mp4`.
4. **Assemble & Review Side-by-Side Comparison (`1996 Original` vs. `Veo 16:9`):**
   Always export BOTH the live `.ani.gz` and the audio-synced side-by-side comparison MP4, and open the comparison in QuickTime:
   ```bash
   uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 tools/assemble_cutscene.py \
     --dir video-remaster/<name> \
     --preview-mp4 video-remaster/<name>/<name>_veo_16x9_full_audio.mp4 \
     --compare-mp4 video-remaster/<name>/<name>_before_vs_after.mp4 \
     --audio assets-hd/audio/<lang>/<cat>/<name>.wav
   open video-remaster/<name>/<name>_before_vs_after.mp4
   ```
5. **Fine-Tune & Update Tracker:**
   - Polish any individual shot if needed and re-verify via the side-by-side comparison MP4.
   - Mark `✅ Done` in this tracker and commit to `main`.

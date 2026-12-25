# Track C — AI Video Cutscene Remaster Plan & Tracker

> **Pipeline:** Original 1996 `.ani.gz` → Real Scene-Cut Detection + Gemini Vision Action Prompts (`tools/storyboard_cutscene.py`) → Act-Locked Hero-Ref 16:9 Keyframes (Nano Banana) → Google Flow Veo 720p 16:9 → Full-Audio Synced Preview & Live `.ani.gz` (`tools/assemble_cutscene.py`).
>
> **In-Game Playback:** `MovieScreen.java` automatically renders `1280×720` Track C cutscenes at native **16:9 widescreen**, while legacy 4:3 Real-ESRGAN upscaled cutscenes continue playing at 4:3.

---

## Overall Progress (Updated 2026-12-25)

- **Track C (Veo 16:9 Remastered, Live in `assets-hd/`):** **`22` completed** (`intro_1`, `intro_3`, **100% of Tier 2: 10/10**, `take_prisoner`, `retake_prototype`, `deploy_hubble_2`, `spy_on_johnson`, `dream_1`–`dream_4`, `fired_level_1`, `fired_level_3`) · **`8` pending** (30 cutscenes in the tables below). The **Orchestrated by** column says who made each one: `5` Antigravity, `17` Claude.
- **Unified Side-by-Side Review Folder:** `video-remaster/00_REVIEW_COMPARISONS/` (`01_intro_1_compare.mp4` through `29_merchant_destroyed_remake_compare.mp4`, full-audio synced; `23`–`29` are the Dec 25 remakes and replace the older comparisons of the same cutscenes). **The 1996 half of `01`–`12` is decoded wrongly** (only changed pixels show); use `video-remaster/antigravity_review/NN_<name>_1996_vs_live.mp4` for those instead.
- **Fallback Baseline:** All `38` flagship story cutscenes already have 4× Real-ESRGAN upscaled `.ani.gz` (`1280×800`) in `assets-hd/video/` from Phase 3, plus 12/12 widescreen 4K UI backdrops and 444/444 48 kHz HD WAV audio tracks.

### Proven Production Rules & Style Locks
- **Hyperspace Portals (`flagship_arrival`, `colony_ship_arrival`, `colony_ship_arrival_2`):** Always use the cool **cyan-violet-white gravitational black-hole/wormhole** aesthetic — NO red concentric circles, NO orange/red flames, and ships must physically emerge *out of* the event horizon.
- **Merchant Convoy Arc (`escort` → `merchant_attacked` → `merchant_destroyed`):** All 3 share the exact same white-and-dark-grey segmented-spine merchant freighter (`escort/02_keyframes_4k/shot_02.png`) and sleek dark-bronze twin-nacelle pirate interceptors (`merchant_attacked_v2/02_keyframes_4k/shot_01.png`). **Changed Dec 25:** `merchant_attacked` and `merchant_destroyed` now follow the 1996 ships (`merchant_attacked_claude/02_keyframes_4k/`, `merchant_destroyed_claude/02_keyframes_4k/`); `escort` still has the old ones.
- **Short Orbital Cutscenes (`≤190 frames`):** Map 1:1 to a single continuous 8s (192-frame) Veo Text-to-Video shot — zero mid-video cuts and zero manual uploads needed.
- **Start→End Frame Locking:** Use for smooth ship reveals (`escort` `shot_01→02`), but avoid when a long ship hull could stretch between distant angles (`merchant_attacked` v2 uses clean independent Start-frame shots).
- **Long hulls on a simple path:** Veo bends them. `video-remaster/make_fired_shots.py` moves sharp still pictures along the path measured from 1996 instead (0 credits, no bending, exact timing).
- **Tool / Quota Notes:** Google Flow (checked 2026-12-25): 1,690 AI credits left (topped up by the user; 810 spent on 81 clips, 440 of them on the Dec 25 remakes), 0 monthly Flow credits, which reset Jan 18; images (Nano Banana 3, 2K) cost 0 credits but have a usage limit (reached Dec 24, no reset time shown, not lifted by credits; Nano Banana 2.1 still works then); a 720p 8s clip costs 10 on Veo 3.1 Lite or 24 on Omni 1.2 Flash. Flow defaults to x2 outputs, so set x1. Built-in `image-generator` hit its 96h cap on Dec 21 (~resets Dec 25); AI Studio `.env.local` returns `402` unless topped up via Google Cloud Billing.

### Prioritized Next Plan
1. **Tier 3 — Story Interludes:** all made; `retake_prototype`, `deploy_hubble_2`, `spy_on_johnson`, `dream_1`–`dream_4`, `fired_level_1` and `fired_level_3` await user review.
2. **User review of the seven remakes** (`23`–`29`, made Dec 25). Then decide on the "partly redo" and "small fixes" rows in "Antigravity review" below. Known flaw: `merchant_attacked` has thin black strips (about 10 rows) at the top and bottom in some scenes; `no_strips()` in `make_remake_shots.py` can crop them for free.
3. **Tier 1 — Complete Intro Trilogy & Finale:** **`intro_2`** (`4m 50s`, ~45 shots in 5 batches), **`gt_interactive_intro`** (~16 shots), and **`win`** (`2m 10s`, ~20 shots).
4. **Tier 4 — Major Level Intros & Long Sequences:** **`level_2_intro`** (~16), **`level_5_intro`** (~15), **`level_4_intro`** (~20), **`thorin_escort`** (~22), **`level_3_intro`** (~38).

---

## Review Feedback & Polish Queue

Captured during side-by-side review — held until user asks to batch-fix:

| Status | Cutscene | Timestamp / Shot | Feedback & Fix Plan |
| --- | --- | --- | --- |
| 📝 Logged | `intro_3` | `00:32` (`shot_06`) | Robot heads are inconsistent (left two have gun-turret heads, center has yellow eyes, right has small dark head). Make all 4 robots have the **exact same rounded metallic humanoid head with two glowing red eyes** matching `shot_08.png`. |
| ✅ Fixed | `colony_ship_arrival` | `00:09` (`shot_02`) | Lower cylindrical colony ship has glowing blue turbine/engine lights on its **front nose** (facing left) instead of its stern. Clean up the front bow so it's a solid nose/cockpit with engine glow only at the rear. Solved by the Dec 25 remake. |

### Antigravity review (2026-12-25, by Claude)

Checked against correctly decoded 1996 frames. The review videos Antigravity made had a broken 1996 half, so these differences could not be seen when four of the cutscenes were approved. The blue-violet portals are the user's own choice and are not counted as a fault. Stills were compared, plus cut positions; sound was not listened to. Rows marked ✅ describe the old version, which was replaced on Dec 25. Sheets and videos: `video-remaster/antigravity_review/`.

| Verdict | Cutscene | What is wrong compared with 1996 |
| --- | --- | --- |
| ✅ Remade | `colony_ship_arrival_2` | The bow turns into engines while we watch (frames 200–245). In 1996 the ship passes close by and shrinks to a dot; here it stays huge. |
| ✅ Remade | `colony_ship_arrival` | Ships face the wrong way: they fly towards the portal instead of out of it. From frame 245 they hardly move, and the closing nebula is missing. 2 added cuts. |
| ✅ Remade | `merchant_attacked` | The merchant ship is missing for the first 260 frames; 1996 cuts between hunters and prey. Raiders are a different design and nearly stand still; two of them merge around frame 194. Half the movement of 1996. |
| ✅ Remade | `deploy_spy_satellite_1` | A winged shuttle instead of the satellite seen from behind with three green engine rings. It is there from the first frame (1996: from about frame 45) and hardly flies away. |
| ✅ Remade | `deploy_satellite` | A large egg with legs instead of a small satellite crossing the picture past the sun and then the planet. |
| ✅ Swapped | `deploy_hubble` | A different telescope. The 1996 footage is the same as the last 190 frames of `deploy_hubble_2`, whose finished ending can be used (0 credits). |
| 🟠 Partly redo | `flagship_arrival` | The portal is open from the first frame (1996: about 90 frames of stars first). The flight under the hull (frames 390–480) is missing; the ship changes design between shots. 4 added cuts. `take_prisoner` reuses its shots 1–4. |
| 🟠 Partly redo | `escort` | The merchant ship comes about 50 frames early and stays about 100 frames too long; the fleet close-up lasts to frame 500 where 1996 already shows the next group, and the fleet never leaves at the end. 3 added cuts. |
| 🟠 Partly redo | `intro_3` | The space battle differs (the blue alien ship close-up is now explosions), the desert starts about 40 frames early, the green gunsight view is gone, and a modern Earth tank was added at the end. The robot heads above are still open. |
| 🟠 User's call | `intro_1` | 1996 is one unbroken camera flight; the new one is 28 separate shots, and several do not show the same place (e.g. desert vehicles at frame 2504, where 1996 shows a planet from space). Good pictures, but a different film. By far the most expensive to redo. |
| ✅ Remade | `merchant_destroyed` | Was: the opening view along the hull (frames 0–50) missing, the big blast about 15 frames early. Remade by Claude Dec 25. |
| 🟡 Small fixes | `deploy_spy_satellite_2` | The satellite comes about 35 frames early and from the left instead of the right; smoke trails in space. |

---

## Tier 1 — Intro Trilogy & Campaign Finale

| Status | Cutscene | Orchestrated by | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | --- | ---: | ---: | --- |
| ✅ Approved | `generic/intro/intro_1.ani.gz` | Antigravity | `open-ig-video-06-0.8.zip` | 3m 24s | 30 | Act-locked 5-act remaster + 6 polish fixes (`shot_02–04, 06, 17, 19`). **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ⏳ Pending | `generic/intro/intro_2.ani.gz` | — | `open-ig-video-07-0.8.zip` | 4m 50s | ~45 | Largest intro sequence; run in 4–5 batches once Flow credits are topped up. |
| ✅ Done | `generic/intro/intro_3.ani.gz` | Antigravity | `open-ig-video-06-0.8.zip` | 50.4s | 10 | Consistent `--refs` desert robots & Humvees + full 57.02s audio-synced preview. Live in `assets-hd/`. |
| ⏳ Pending | `generic/intro/gt_interactive_intro.ani.gz` | — | `open-ig-video-06-0.8.zip` | 1m 46s | ~16 | Publisher intro logo/montage. |
| ⏳ Pending | `generic/win/win.ani.gz` | — | `open-ig-video-01.zip` | 2m 10s | ~20 | Campaign victory finale. |

---

## Tier 2 — High-Impact Short Cutscenes (2–5 Shots Each)

Best visual payoff per Google Flow credit — seen frequently or at iconic campaign milestones.

| Status | Cutscene | Orchestrated by | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | --- | ---: | ---: | --- |
| ✅ Approved | `generic/interlude/flagship_arrival.ani.gz` | Antigravity | `open-ig-video-04-0.8.zip` | 33.5s | 5 | Pure blue-violet black-hole 5-shot Veo remaster. **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/colony_ship_arrival.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 24.7s | 5 (90 credits with retakes) | Remade Dec 25: portal opens on empty stars, both ships come out of it, it closes, they turn away past a nebula. One continuous shot, as in 1996. The lower ship and the nebula are bigger than in 1996; the red flares in the nebula are left out. Built by `video-remaster/make_remake_shots.py`. Live in `assets-hd/` (backup `video-remaster/colony_ship_arrival_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/colony_ship_arrival_2.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 14.5s | 4 (60 credits with retakes) | Remade Dec 25: portal, flash, the ship comes out, passes close by and shrinks to a point of light. The pan, the first look at the ship and the flight away are made in code. The portal pattern changes at frame 166. Built by `video-remaster/make_remake_shots.py`. Live in `assets-hd/` (backup `video-remaster/colony_ship_arrival_2_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Approved | `generic/interlude/escort.ani.gz` | Antigravity | `open-ig-video-04-0.8.zip` | 32.4s | 5 | Hero-fleet-locked 5-shot deep-space escort remaster. **Reviewed & Approved** side-by-side. Live in `assets-hd/`. |
| ✅ Done | `generic/interlude/merchant_attacked.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 26.4s | 14 (200 credits with retakes) | Remade Dec 25 with all ten 1996 scenes, cuts on the same frames. Not as in 1996: a big laser burst in place of single shots, short engine trails around frame 144, no shots or raider light in frames 358–403, and a quick dissolve at frame 462. Built by `video-remaster/make_remake_shots.py`. Live in `assets-hd/` (backup `video-remaster/merchant_attacked_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/merchant_destroyed.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 12.9s | 3 scenes (90 credits, 9 clips, 6 used) | Remade Dec 25 with the 1996-style ships of `merchant_attacked`, following 1996 frame by frame: along the hull with two hits (0–50), bow from below with burning pods and a raider flying off (50–130), past the bow, stern blast at 171, last fireball, wreckage. Built by `video-remaster/make_remake_shots.py`. Differences: the first ~12 frames start farther from the stern; the blast is more orange, with dark smoke at frames 211–219. Live in `assets-hd/` (backup `merchant_destroyed_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/deploy_hubble.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 10.6s | 1 (0 credits) | Swapped Dec 25: same 1996 footage as the last 190 frames of `deploy_hubble_2`, so its finished ending is used. The telescope starts bigger than in 1996. Live in `assets-hd/` (backup `video-remaster/deploy_hubble_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/deploy_satellite.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 10.6s | 1 (0 credits) | Remade Dec 25 with `video-remaster/make_satellite_shots.py`: small satellite passes the sun, turns and heads for the teal planet. It turns about 5 frames earlier than in 1996. Live in `assets-hd/` (backup `video-remaster/deploy_satellite_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/deploy_spy_satellite_1.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 10.6s | 1 (0 credits) | Remade Dec 25 with `video-remaster/make_satellite_shots.py`: satellite from behind with three green engine rings, flying to the green planet. Live in `assets-hd/` (backup `video-remaster/deploy_spy_satellite_1_claude/previous_live_antigravity.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/deploy_spy_satellite_2.ani.gz` | Antigravity | `open-ig-video-04-0.8.zip` | 10.6s | 1 | Single continuous 190-frame Veo 16:9 shot (amber-thruster recon sat beneath inverted horizon). Live in `assets-hd/`. |

---

## Tier 3 — Mid-Size Story Interludes & Dreams (3–11 Shots Each)

| Status | Cutscene | Orchestrated by | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | --- | ---: | ---: | --- |
| ✅ Done | `generic/interlude/take_prisoner.ani.gz` | Claude | `open-ig-video-06-0.8.zip` | 39.7s | 6 (4 reused + 2 new) | Frames 0–480 are the same footage as `flagship_arrival`, so its `shot_01–04` are reused; new planet-orbit ending (480–710): flagship flyover, then three blue engines receding with escorts. `shot_05` is trimmed to 113 frames so its mismatched four-engine stern never shows. Live in `assets-hd/`; awaiting user review. |
| ✅ Done | `generic/interlude/spy_on_johnson.ani.gz` | Claude | `open-ig-video-06-0.8.zip` | 28.8s | 7 | Steps 1–2 done; 7 keyframes ready in `02_keyframes_4k/`. Hard cuts at frames 230, 270, 300, 355, 445; the 230-frame POV opener needs 2 clips. `shot_01` (bridge, retimed to 56 frames) joins straight into `shot_02` (corridor run, retaken without the runner's arms). `shot_03` (Johnson looks left, then right) and `shot_04` (whip pan, built from the clip's first and last views) are trimmed. `shot_05` (86 frames kept; the camera pans with him, 1996 is locked) and `shot_07` (94 frames kept) made Dec 24. `shot_06`: both Veo takes (10 credits each) put a second Johnson in the picture, even with an end frame and a "he is the only person" prompt; `make_shot_06.py` crops the far one out of take 2 and uses its frames 48–152. He starts at middle distance and ends in a close-up, while in 1996 he comes from the far end and stays small; the user chose to keep it (Dec 24). Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/retake_prototype.ani.gz` | Claude | `open-ig-video-05-0.8.zip` | 58.7s | 6 (60 credits) | Step 1 done: original exported (1050 frames, 60.82s with Hungarian audio). Hard cuts at frames 200, 400, 750 (4 scenes; the last two need 2 clips each). Garthog Destroyers and Battleships escort the stolen prototype (`Destroyer2`). No finished footage fits. Step 2: art direction approved, 10 Start/End keyframes made in Flow (0 credits) and approved by the user Dec 24. Step 3: 6 Veo 3.1 Lite clips made Dec 24 (60 credits). `fix_shots.py` paints out a ship that faded in during `shot_02` and drops the broken end of `shot_06`. Known flaws: the battleship changes shape in `shot_05`, and the destroyer shows an extra flame at its bow in `shot_06`. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. Clips join at frames 520 and 935. Only `shot_06.png` is saved full size; the rest are in Flow, with review captures in `02_keyframes_4k/previews/`. Sheet: `keyframes_1996_vs_new.jpg`. |
| ✅ Done | `generic/interlude/deploy_hubble_2.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 1m 13s | 11 (110 credits) | Step 1 done: original exported (1304 frames, 72.17s with audio). Hard cuts at frames 59, 185, 350, 504, 593, 704, 760, 788, 988, 1114. A crane arm takes the telescope from its bay, lowers it through a floor hatch, and it flies off and unfolds. The last shot (190 frames) is the same scene as `deploy_hubble`, whose finished clip shows a different telescope; user chose the 1996 design, so the ending is remade and can also replace the one in `deploy_hubble`. Step 2: 22 Start/End keyframes made in Flow (0 credits) and approved by the user Dec 24. Step 3: 11 Veo 3.1 Lite clips made Dec 24 (110 credits), trimmed with `video-remaster/trim_clips.py` (`01=17:156 05=0:110 07=17:125 08=62:116 09=0:162`); `shot_10` retimed to the 1996 rhythm by `retime_shot_10.py`, because Veo drew a wrong, triangular telescope there (now a fast blur). Known flaws: the hatch swings up instead of sliding, and the crane arm looks tangled in `shot_02`. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review; image names per clip in `PROMPTS.md`, sheet `keyframes_1996_vs_new.jpg`. |
| ✅ Done | `generic/interlude/dream_1.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 16.2s | 4 (40 credits) | Old bridge as in `spy_on_johnson`, dissolving to the operating room. `shot_02` was made with the wrong end picture by mistake; its first 133 frames are good and are used, so Johnson is seen from the side at the window, not from behind, and the camera circles the other way. `shot_01` fades past a window that slid behind him. In `shot_03`/`shot_04` Veo put a stranger's head on the table; it is cropped out. Repairs: `video-remaster/make_dream_shots.py`. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/dream_2.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 22.9s | 2 new (20 credits), rest reused from `dream_3` | Green and red terminal text is typed in the edit (`typed_text` in `storyboard.json`), timed to 1996. `shot_03` is one still coming into focus. Veo morphed the room in `shot_05`/`shot_06`, so both are filmed with a virtual camera in a panorama of the approved stills. Repairs: `video-remaster/make_dream_shots.py`. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/dream_3.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 16.8s | 5 (50 credits) | Holds the bridge opening and the room views that `dream_2` and `dream_4` reuse. Hands and an empty room are cut from `shot_03`; the end of `shot_03` and all of `shot_05` are filmed in the panorama. Repairs: `video-remaster/make_dream_shots.py`. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/interlude/dream_4.ani.gz` | Claude | `open-ig-video-04-0.8.zip` | 45.6s | 5 new (50 credits), rest reused from `dream_3` | Johnson sees that his own right arm is a machine. A doctor walks past in `shot_03` (in 1996 only his shoes show). `shot_07`/`shot_08` are filmed tilted in the panorama. `shot_09` has a lamp with lit bulbs and some mist that 1996 does not have. Repairs: `video-remaster/make_dream_shots.py`. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/lose/fired_level_1.ani.gz` | Claude | `open-ig-video-01.zip` | 24.0s | 1 (0 credits) | One continuous shot, as in 1996. Not a Veo clip: new ship, shuttle and starfield moved along the measured 1996 path by `video-remaster/make_fired_shots.py`. The stars are new, with the 1996 density and drift. Around frame 376 the hull leaves the picture a little lower than in 1996. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |
| ✅ Done | `generic/lose/fired_level_3.ani.gz` | Claude | `open-ig-video-01.zip` | 34.4s | 1 (0 credits) | One continuous shot, made the same way. The ship enters the wider picture about 100 frames before the 1996 edge, because 16:9 shows more at the sides. Its bow looks shorter than in 1996 until about frame 260. Live in `assets-hd/` (backup `previous_live_dec19.ani.gz`); not tested in game; awaiting user review. |

---

## Tier 4 — Major Level Intros & Long Story Sequences (15–38 Shots Each)

| Status | Cutscene | Orchestrated by | Zip Source | Duration | Shots | Notes |
| --- | --- | --- | --- | ---: | ---: | --- |
| ⏳ Pending | `generic/interlude/level_2_intro.ani.gz` | — | `open-ig-video-04-0.8.zip` | 1m 45s | ~16 | Promotion to Level 2 (Captain). |
| ⏳ Pending | `generic/interlude/level_3_intro.ani.gz` | — | `open-ig-video-05-0.8.zip` | 4m 09s | ~38 | Promotion to Level 3 (Commander). |
| ⏳ Pending | `generic/interlude/level_4_intro.ani.gz` | — | `open-ig-video-04-0.8.zip` | 2m 09s | ~20 | Promotion to Level 4 (Admiral). |
| ⏳ Pending | `generic/interlude/level_5_intro.ani.gz` | — | `open-ig-video-05-0.8.zip` | 1m 36s | ~15 | Promotion to Level 5 (Grand Admiral). |
| ⏳ Pending | `generic/interlude/thorin_escort.ani.gz` | — | `open-ig-video-05-0.8.zip` | 2m 22s | ~22 | Thorin escort sequence. |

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

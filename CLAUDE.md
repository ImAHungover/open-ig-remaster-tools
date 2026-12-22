# Claude Code Project Guide — Open Imperium Galactica 4K Remaster

> **Start Here:** Read [docs/CLAUDE_CODE_HANDOVER.md](docs/CLAUDE_CODE_HANDOVER.md) and [docs/VIDEO_REMASTER_TRACKER.md](docs/VIDEO_REMASTER_TRACKER.md) before making changes.

## Workspace Layout
- **Parent repo (`main`):** `/Users/kovacslorant/Projects/imperiums-galactica` (`https://github.com/ImAHungover/open-ig-remaster-tools.git`)
- **Engine submodule (`4k-remaster`):** `open-ig/` (`https://github.com/ImAHungover/open-ig.git`)
- **Live HD assets (gitignored, symlinked into game install):** `assets-hd/` → `/Users/kovacslorant/Documents/Games/Open-Imperium-Galactica/Documents/assets-hd`
- **Track C video workspace (gitignored):** `video-remaster/` (comparisons indexed in `video-remaster/00_REVIEW_COMPARISONS/`)
- **Code graph:** `graphify-out/` — query with `~/.local/bin/graphify` before raw grep; after `.java` edits run `~/.local/bin/graphify update open-ig/src && rm -rf graphify-out && mv open-ig/src/graphify-out graphify-out`.

## Hard Rules
1. **5-Step Review-First Video Flow:** Always export & open the 1996 original (`tools/export_original_mp4.py`) → collect user art-direction notes → generate consistent keyframes & Veo clips → assemble live `.ani.gz` + side-by-side comparison (`tools/assemble_cutscene.py --compare-mp4`) → open comparison in QuickTime and update `docs/VIDEO_REMASTER_TRACKER.md`.
2. **Never commit secrets or large binaries:** `.env.local`, `assets-hd/`, `video-remaster/`, `tools/realesrgan/`, and `graphify-out/` must stay gitignored.
3. **Never touch `open-ig/images/`** or re-add excluded masks (`spacewar/layout_1–12.png`, `charset.png`, `colony/tile_1x1*.png` except `pavement`) to `assets-hd/images/`.
4. **Python & FFmpeg on this Mac:** System `ffmpeg` is not installed; always run video scripts with `uv run --offline --with imageio-ffmpeg --with opencv-python-headless python3 ...`. System `/usr/bin/python3` is 3.9.6 (no backslashes inside f-string `{...}`).
5. **macOS Java2D:** Never add `-Dsun.java2d.metal=true` (deadlocks on OpenJDK 25 macOS in `PlanetScreen.drawTiles()`).

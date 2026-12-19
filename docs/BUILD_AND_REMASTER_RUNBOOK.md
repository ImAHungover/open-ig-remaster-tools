# Build, Deployment & 4K Remaster Runbook

> **Purpose:** Repeatable one-page operations guide for building the patched Open-IG JAR, deploying to your macOS installation, re-running the 4K visual/video remaster pipelines, and refreshing the Graphify code graph.

---

## 1. Environment & Paths

| Component | Path / Version |
| :--- | :--- |
| **Project Workspace** | `/Users/kovacslorant/Projects/imperiums-galactica` |
| **Java Source & Gradle Build** | [`open-ig/build.gradle`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/build.gradle) (Java 11 target, OpenJDK 25, `-Xmx4G`) |
| **4K Asset Override Container** | `/Users/kovacslorant/Projects/imperiums-galactica/assets-hd/` (`images/` + `video/`) |
| **Installed Game & Saves** | `/Users/kovacslorant/Documents/Games/Open-Imperium-Galactica/Documents/` |
| **One-Click Launcher** | `/Users/kovacslorant/Documents/Games/Open-Imperium-Galactica/Documents/Play Open-IG 4K.command` |
| **Code Graph** | `/Users/kovacslorant/Projects/imperiums-galactica/graphify-out/` (`graphifyy` via `~/.local/bin/graphify`) |

---

## 2. Building & Running Open-IG

### Build Standalone JAR
```bash
cd /Users/kovacslorant/Projects/imperiums-galactica/open-ig
./gradlew jar
```
Output JAR: `open-ig/build/libs/open-ig-0.95.jar`.

### Run Directly from Workspace (Dev / Testing)
```bash
cd /Users/kovacslorant/Projects/imperiums-galactica/open-ig
./gradlew run
```

### Deploy Patched JAR to Your Installed Game (Preserving Saves)
```bash
cp /Users/kovacslorant/Projects/imperiums-galactica/open-ig/build/libs/open-ig-0.95.jar \
   /Users/kovacslorant/Documents/Games/Open-Imperium-Galactica/Documents/open-ig-4k.jar
cp /Users/kovacslorant/Projects/imperiums-galactica/open-ig/build/libs/open-ig-0.95.jar \
   /Users/kovacslorant/Documents/Games/Open-Imperium-Galactica/Documents/open-ig-0.95.267.jar
```
- The installed directory symlinks `assets-hd` → `/Users/kovacslorant/Projects/imperiums-galactica/assets-hd`.
- Original upstream JAR backup is preserved at `open-ig-0.95.267.jar.orig.bak`.
- Recommended `open-ig-config.xml` flags: `scaleAllScreens="true"`, `useStandardFonts="true"`.

---

## 3. 4K Visual & Video Remaster Pipelines (`tools/`)

All original assets in `open-ig/images/` and `open-ig/video/` remain untouched; outputs write strictly to `assets-hd/`.

### 3.1 Batch Image Upscaling (M4 Pro Metal GPU — Real-ESRGAN)
- Script: [`tools/upscale_batch.py`](file:///Users/kovacslorant/Projects/imperiums-galactica/tools/upscale_batch.py) (uses `tools/realesrgan/realesrgan-ncnn-vulkan`).
- **Critical Exclusions (DO NOT UPSCALE):**
  - `generic/spacewar/layout_1.png` … `layout_12.png` (exact-RGB pixel formation data maps parsed by `BattleSpaceLayout`).
  - `*/charset.png` (legacy bitmap font; replaced by `useStandardFonts=true`).

### 3.2 Hero Artwork Generation (Nano Banana / AI Studio)
- Guideline: [`NANO_BANANA_GUIDELINE.md`](file:///Users/kovacslorant/Projects/imperiums-galactica/NANO_BANANA_GUIDELINE.md)
- Queue & Scripts: [`tools/nano_banana_queue.json`](file:///Users/kovacslorant/Projects/imperiums-galactica/tools/nano_banana_queue.json), [`tools/ai_studio_batch.py`](file:///Users/kovacslorant/Projects/imperiums-galactica/tools/ai_studio_batch.py), [`tools/flow_ingest.py`](file:///Users/kovacslorant/Projects/imperiums-galactica/tools/flow_ingest.py)
- API key stored locally in `.env.local` (chmod `600`, never commit).

### 3.3 FMV & Tech Video Upscaling (2× True-Color `'J'`-Chunk `.ani.gz`)
- Script: [`tools/upscale_video.py`](file:///Users/kovacslorant/Projects/imperiums-galactica/tools/upscale_video.py)
- Decodes legacy 8-bit indexed `'P'`/`'I'` chunks, upscales frames 2× on GPU, and re-encodes as 24-bit JPEG `'J'` chunks supported by our patched `VideoRenderer.java` and `TechnologyVideoRenderer.java`.

---

## 4. Maintaining the Code Graph (`graphify`)

After modifying any `.java` source files in `open-ig/src/`:
```bash
cd /Users/kovacslorant/Projects/imperiums-galactica
~/.local/bin/graphify update open-ig/src
rm -rf graphify-out && mv open-ig/src/graphify-out graphify-out
```
Quick structural lookups (no grep needed):
```bash
~/.local/bin/graphify def Simulator
~/.local/bin/graphify callers progressPlanet
~/.local/bin/graphify outline open-ig/src/hu/openig/mechanics/Radar.java
~/.local/bin/graphify query "how does bridge console animation work"
```

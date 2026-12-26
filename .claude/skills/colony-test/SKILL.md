---
name: colony-test
description: Work on the 2.5D colony test in colony-test/ (libGDX, Java, GLSL shaders), the trial for a possible new version of Imperium Galactica. Use it whenever the user wants to start, change, fix, speed up, measure or photograph the colony test, or talks about its light, shadows, rain, roads, cars, lamps, water, smoke, trees, tanks or sharper pictures, or about adding a battle or 3D models to it, or about a 2.5D or libGDX remake, even if they only say "the test", "the colony" or "the new version". Not for the cutscene videos (docs/VIDEO_REMASTER_TRACKER.md) or the screens of the current game in open-ig/.
---

# Colony test

A small, separate program that answers one question: can the current HD pictures and the old game's
rules become a modern 2.5D game? It draws one colony with real light, shadows, weather and traffic.

**Agreed frame.** Keep to it unless the user changes it:
- Steady 60 frames per second and under 1 GB of memory on this Mac.
- The current game stays untouched. Rules come from its built jar, pictures from `assets-hd/`.
- Everything is made on this Mac at no cost. No Flow or AI Studio credits.
- Commit only when asked.

## Files

| File | Holds |
|---|---|
| `src/Colony.java` | The colony: map, 14 buildings, roads, tanks, path search and fighting with the old rules. No randomness. Also `selfCheck`, which plays two whole battles. |
| `src/ColonyTest.java` | Drawing, camera, keys, traffic, weather, the picture run |
| `src/Effects.java` | What a battle leaves behind: explosions, smoke, sparks, fires, their light, burnt ground, damage of buildings |
| `src/hu/openig/model/PlainTile.java` | Lets the old rules use tiles without loading AWT pictures |
| `shaders/lit.frag` | Nearly all light: sun and building shadows, lamps, wet reflections, ground, asphalt, water, mist |
| `shaders/fire.frag` | Fireballs, flames and shock waves, made of noise, so they need no pictures |
| `shaders/glow.frag`, `bright`, `blur`, `final` | Lit windows, bloom, rain, film colours |
| `shaders/noise.glsl` | Put in front of every shader; `noise()` reads a texture on unit 3 |
| `make_details.py` | Makes `details/`: Real-ESRGAN for buildings, landscape, tanks, ships; drawn roads, cars, lamps, smoke |

`details/`, `shots/` and `build/` are gitignored and can be made again.

## Commands

From the repository root:

```bash
sh open-ig/gradlew -p colony-test run                       # the user's own start command
sh .claude/skills/colony-test/scripts/window.sh open        # start it yourself; prints a mark
sh .claude/skills/colony-test/scripts/window.sh close MARK  # close that window
sh .claude/skills/colony-test/scripts/window.sh list        # who has what open, with memory
sh .claude/skills/colony-test/scripts/check.sh              # rules, clicks, pictures, speed, memory
uv run --offline --with opencv-python-headless python3 colony-test/make_details.py   # about 2 minutes
```

Run `make_details.py` on a fresh checkout, after `assets-hd/` changes and after adding a building.
If the jar is missing: `sh open-ig/gradlew -p open-ig jar`.

Keys: drag to move, wheel to zoom, left click selects a tank, right click sends it, T time of day,
N +2 hours, R rain, E effects on or off.
Battle: B starts it (again), A gives orders to all tanks or one, right click on an enemy attacks it.

## Windows belong to whoever opened them

The user plays with the test while you work on it. Their window and yours look the same in `pgrep`,
and once a window of the user's was killed in the middle of a session because it was taken for an
old one of ours. So open yours with `window.sh open`, keep the mark, and close by that mark only. A window
with "no mark" is the user's, even if it is old or slows the measurement down. Don't close it;
say that the speeds are too low because of it, or ask the user to close it.

## Way of working

1. Look at `shots/close.jpg` before planning. Faults hide in the zoomed-out sheets.
2. Change one thing at a time in the shader or in `make_details.py`.
3. Run `check.sh`, then look at `close.jpg`, `battle.jpg`, `sheet0.jpg` and `sheet1.jpg` with your own eyes.
   A shader that compiles can still look wrong.
4. Compare with the numbers below. A drop needs a reason.
5. For the user: a before/after picture from the same places, the measured numbers, and what you
   could not check. Still pictures say nothing about movement, so say so. Then open the new version.

Last measured on an M4 Pro at 2560x1440 (26 December 2026):

| | Frames per second | Slowest 1 % |
|---|---|---|
| Evening | 104 | 12.2 ms |
| Night with rain | 135 | 10.9 ms |
| Effects off | 575 | 5.2 ms |
| Battle, evening | 99 | 13.2 ms |

Memory in the picture run: 827 to 930 MB, 964 to 980 MB at the highest moment.
**It is near its limit**, so new pictures need room made for them first.

## Geometry

World units are 1996 pixels, y points down. For a cell (x, y):

    screenX = 30x - 28y        screenY = -12x - 15y

Corners from there: left (0,12), top (30,0), right (58,15), bottom (28,27); middle (29, 13.5).
Smaller x and smaller y are nearer to the viewer. `gx`, `gy` and `behind` in `ColonyTest.java`
do this already.

## Lessons that cost time

**Pictures and memory**
- `lit.frag` reads every building from one texture, so all pictures must fit in one atlas (8192 x 3456).
  "needs all pictures in one texture" means it is full. Pictures are packed highest first; without
  that order they don't fit even in 8192 x 4096.
- Each unused row of the atlas counts about three times, because the driver keeps its own copies.
  To change the height, try values upwards until it starts.
- The driver keeps extra copies only of uploaded textures. `drawn()` uploads in strips and draws them into
  the atlas, which saved 81 MB without loss. DXT5 saved more but left dots and a green tint; BC7 does not
  exist in this Mac's OpenGL 2.1.
- `PixmapPacker.dispose()` leaves the pages of a finished atlas in memory. Dispose their pixmaps after upload.
- A bigger city needs another way to load pictures, for example compressed textures or several
  atlases. Say that before promising more building types.

**Look**
- Clear parts of the HD pictures hold white or old colours. Multiply colour with alpha first
  (`multiplied`), or bright edges appear.
- Fine dark lines in a shader (cracks in asphalt) turn into black worms on the screen. Use soft stains.
- Switching lights off in square cells cuts lamps in half. Fade them with soft noise.
- Several lamps on one spot burn out to white. Add them up apart and press them down together.
- Sharpening cleans edges but invents no detail. Old pictures such as the power plant stay rough;
  tell the user, don't promise more.
- Lightning is one soft flash every 11 seconds. Never make it flicker: that can cause seizures.
- Explosions come slowly one after the other and stay below white, for the same reason.
- Flames need a ragged lower edge. A straight one looks like a cut-out triangle, and several in a row like a bar.
- Smoke of a building belongs in the drawing order right before whatever hides the building (`after`).
- Trees on one cell stand up, so they are blocks in the drawing order, not flat ground. Skip those
  on cells where a building stands.

**Rules**
- The old path search looks at the whole map (up to 25 ms) when the goal can't be reached. `free()` gives it
  the nearest free cell instead; the longest step in a battle is then 0.6 ms.
- The fusion plant has 900 points instead of the old 2400, or one tank shoots at it for six minutes.
- Six defenders against five attackers: left alone the colony wins, running away loses. After changes to
  tanks or map, read the two battle lines of `selfCheck` again; one tank more or less turns the result.

**Machine**
- `realesrgan` or another program on the graphics chip halves the speeds. Look with `pgrep -fl realesrgan`,
  don't stop it if another session started it, and measure again later.
- macOS needs `-XstartOnFirstThread` and `java.awt.headless=true`; both are in `build.gradle`.
- OpenGL 2.1, so GLSL 120: no integer textures, loops only with constant length (`HOUSES`, `LAMPS`).
- The `Unsafe` and "Unsupported JNI version" lines are LWJGL 3.3.3 complaining about Java 25. Harmless so far.
- Gradle stays at "75% EXECUTING" while the window is open. Exit value 143 means somebody stopped
  the program from outside; it is no crash.

## Not decided

Ideas only, start none without a yes: one tank as a real 3D model, sounds, more kinds of units,
the same test in jMonkeyEngine for comparison.

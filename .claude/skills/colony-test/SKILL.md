---
name: colony-test
description: Work on the 2.5D colony test in colony-test/ (libGDX, Java, GLSL shaders), the trial for a possible new version of Imperium Galactica. Use it whenever the user wants to start, change, fix, speed up, measure or photograph the colony test, or talks about its light, shadows, rain, roads, cars, lamps, water, smoke, trees, tanks, vehicles, guns, battles, sounds, star map, planets, fleets, radar or sharper pictures, or about adding 3D models to it, or about a 2.5D or libGDX remake, even if they only say "the test", "the colony" or "the new version". Not for the cutscene videos (docs/VIDEO_REMASTER_TRACKER.md) or the screens of the current game in open-ig/.
---

# Colony test

A small, separate program that answers one question: can the current HD pictures and the old game's
rules become a modern 2.5D game? It draws a colony with real light, shadows, weather and traffic: either the
showcase city, made up for the test, or any planet from one of the user's saved games.
On the player's own planets one can build, upgrade, repair, switch off and demolish, with money, energy and workers.
On every planet there can be a full ground battle: attack a foreign one, or let another people attack an own one.
It starts with the star map of the newest save, where the whole galaxy goes on: planets, fleets, radar, computer players, missions.

**Agreed frame.** Keep to it unless the user changes it:
- Steady 60 frames per second and under 1 GB of memory on this Mac.
- The current game stays untouched. Rules come from its built jar, pictures from `assets-hd/`.
- The user's saved games are only read, never written. Test special cases with a copy (see below).
- Everything is made on this Mac at no cost. No Flow or AI Studio credits.
- Commit only when asked.

## Files

| File | Holds |
|---|---|
| `src/Colony.java` | The colony: map, buildings, roads, the armies that can fight (`armies`, `battle`). Building: `choice`, `build`, `upgrade`, `demolish`, `turn`, `pass`. Also `selfCheck`, which reads every planet of every save, builds on each of the player's and fights 81 battles, without a window. |
| `src/hu/openig/mechanics/Rules.java` | One planet in an otherwise empty `World` of the old game, so that its own `Planet`, `Simulator` and `Allocator` do the counting |
| `src/hu/openig/screen/items/GroundWar.java` | The battle rules. It extends the old game's own `PlanetScreen`, whose vehicles, guns, rockets, mines and computer player it runs without a window |
| `src/hu/openig/model/Galaxy.java` | The old game's `World` with a whole campaign, loaded without pictures |
| `src/hu/openig/mechanics/Realm.java` | A saved game that goes on in memory: one `step()` is a game minute. Lends a planet to `Rules` (`planet`) and takes it back (`put`) |
| `src/StarMap.java` | The star map: its drawing, camera, clicks, orders for fleets, what the player may know |
| `src/Battle.java` | Vehicles, guns, shells and wrecks on the screen, their sounds, and the player's orders |
| `src/Panels.java` | Building with the mouse: list, building in the hand, info panel, money and supplies |
| `src/ColonyTest.java` | Drawing, camera, keys, traffic, weather, the list of planets, the picture runs (`script`, `tour`, `planetBattle`, `mapTour`) |
| `src/Effects.java` | What a battle leaves behind: explosions, smoke, sparks, fires, their light, burnt ground, damage of buildings |
| `src/hu/openig/model/PlainTile.java` | Lets the old rules use tiles without loading AWT pictures |
| `shaders/lit.frag` | Nearly all light: sun and building shadows, lamps, wet reflections, ground, asphalt, water, mist |
| `shaders/fire.frag` | Fireballs, flames and shock waves, made of noise, so they need no pictures |
| `shaders/space.frag`, `globe.frag`, `ring.frag` | Star map: nebula, stars, grid and limits; turning planets with sun, air and city lights; radar |
| `shaders/glow.frag`, `bright`, `blur`, `final` | Lit windows, bloom, rain, film colours |
| `shaders/noise.glsl` | Put in front of every shader; `noise()` reads a texture on unit 3 |
| `make_details.py` | Makes `details/`: Real-ESRGAN for the buildings of all 8 peoples, tall landscape of all 7 kinds of planet, all vehicles and guns, ships; flat maps of the planets out of the 64 turning pictures; drawn roads, cars, lamps, smoke. Makes only what is missing, so it can be stopped and started. |

`details/`, `shots/` and `build/` are gitignored and can be made again.

## Commands

From the repository root:

```bash
sh open-ig/gradlew -p colony-test run                       # the user's own start command
sh .claude/skills/colony-test/scripts/window.sh open        # start it yourself; prints a mark
sh .claude/skills/colony-test/scripts/window.sh close MARK  # close that window
sh .claude/skills/colony-test/scripts/window.sh list        # who has what open, with memory
sh .claude/skills/colony-test/scripts/check.sh              # rules, clicks, pictures, speed, memory; "rules", "city", "planets", "battles" or "map" for one part
uv run --offline --with opencv-python-headless python3 colony-test/make_details.py   # 25 minutes from nothing
```

Run `make_details.py` on a fresh checkout. After changes in `assets-hd/`, delete the pictures concerned from
`details/` first, or it keeps the old ones. Without `details/` a building shows its softer HD picture.
If the jar is missing: `sh open-ig/gradlew -p open-ig jar`.

Special cases (damaged, unfinished, crowded planets): put a changed copy of a save into an empty folder and start with
`JAVA_TOOL_OPTIONS=-Dsaves=FOLDER`.

Star map: click chooses, double click or Enter opens a planet, right click sends the chosen fleet (Shift: one more place), A attack, S stop,
Tab next fleet, Esc nothing chosen.
Keys everywhere: M star map (in the list: of that save), P list of planets (Left/Right for older and newer saves), drag to move, wheel to zoom, T time of day,
N +2 hours, R rain, E effects on or off, L sound.
Own planets: B list of buildings, click selects or puts down (Shift: several), right click or Esc cancels, U upgrade, H repair, O on/off,
Backspace demolish, F six times faster (about the normal speed of the old game).
Battle: G list of armies (in the showcase city also B), left click selects (Shift: more), A all, right click drives or attacks a vehicle
or a building, Shift + right click fights on the way, S stop, X lays a mine or blows up a kamikaze tank, Q leaves a foreign planet,
K lets the computer lead.

## Windows belong to whoever opened them

The user plays with the test while you work on it. Their window and yours look the same in `pgrep`,
and once a window of the user's was killed in the middle of a session because it was taken for an
old one of ours. So open yours with `window.sh open`, keep the mark, and close by that mark only. A window
with "no mark" is the user's, even if it is old or slows the measurement down. Don't close it;
say that the speeds are too low because of it, or ask the user to close it.

## Way of working

1. Look at `shots/close.jpg` before planning. Faults hide in the zoomed-out sheets.
2. Change one thing at a time in the shader or in `make_details.py`.
3. Run `check.sh`, then look at `close.jpg`, `battle.jpg`, `war.jpg`, `map.jpg`, `sheet0.jpg` and `sheet1.jpg` with your own eyes.
   A shader that compiles can still look wrong.
4. Compare with the numbers below. A drop needs a reason.
5. For the user: a before/after picture from the same places, the measured numbers, and what you
   could not check. Still pictures say nothing about movement, so say so. Then open the new version.

Last measured on an M4 Pro at 2560x1440 (26 December 2026), nothing else on the graphics chip:

| | Frames per second | Slowest 1 % |
|---|---|---|
| Showcase city, evening | 147 | 11.5 ms |
| Night with rain | 199 | 9.5 ms |
| Effects off | 503 | 4.3 ms |
| Battle in the showcase city, evening | 150 to 240 | 9 to 11 ms |
| Biggest planet (46 buildings), evening | 99 | 12.1 ms |
| Small own planet (19 buildings), evening | 147 | 11.5 ms |
| Battles on planets, about 20 vehicles | 144 to 221 | 8 to 12 ms |
| Star map, near and far | 590 to 635 | 5 to 6 ms |

Memory at the highest moment: showcase city 877 MB, tour of 7 planets with building 922 MB, four battles on four planets one after the
other 915 MB, star map with three visits, a battle and an older save 938 MB. **That is close to the limit of 1 GB**, so new pictures need room made for them first. Taking a building in the hand whose picture is not loaded
yet stops the picture for up to 0.35 s; putting it down takes 4 ms.

## Geometry

World units are 1996 pixels, y points down. For a cell (x, y):

    screenX = 30x - 28y        screenY = -12x - 15y

Corners from there: left (0,12), top (30,0), right (58,15), bottom (28,27); middle (29, 13.5).
Smaller x and smaller y are nearer to the viewer. `gx`, `gy` and `behind` in `ColonyTest.java`
do this already.

## Lessons that cost time

**Pictures and memory**
- `lit.frag` reads every building from one texture (the atlas, 8192 x 3776, about 124 MB). Only pictures that the open
  planet uses go in. Of 2046 planets in 33 saves only 6 need more; `arrange` packs their big pictures a little smaller.
- The atlas is made once and used again for each planet. Making a new one each time let memory climb to 1330 MB,
  because the driver gives old textures back much too late, even after `dispose` and `glFinish`.
- Make all sizes (mipmap levels) of the atlas right when it is made. Added later, even by `glGenerateMipmap`, the driver
  copies the whole atlas to main memory and leaves it there: 125 MB. `footprint -p PID` shows it as "Malloc Large".
- The driver keeps extra copies only of uploaded textures. `fill()` uploads in strips and draws them into
  the atlas, so no copies stay. DXT5 left dots and a green tint; BC7 does not exist in this Mac's OpenGL 2.1.

- The star map borrows the texture of the vehicles (`Battle.atlas()`), because both are never seen together. A texture of its own took it to 1052 MB.
- `-XX:TieredStopAtLevel=1` (only the simple Java compiler) saves 50 to 100 MB. The speed stays the same, because the graphics chip does the work.

**Star map and the living galaxy**
- The 1996 planets are no true spheres. `GLOBES` in `make_details.py` holds a fitted middle and radius for each; without them the maps get smeared.
- The old code waits for films, sounds and messages to end (`Action0`). `Realm` shows none, but must still call their end one minute later,
  or missions stop and repeat themselves for ever.
- Old classes may write files: `Profile.save()` made a folder `save/` here. It is switched off, and `selfCheck` fails if a new file appears.
- An empty list instead of the real one (chats, talks) is no harmless saving: the traders divided by its size.
- `selfCheck` lets all saves go on for three days and allows no exception at all. If one comes, look for what `Realm` leaves out before blaming the old game.
- Radar ranges are only set by `getStatistics()`, which `look()` calls.
- `ownPlanets()` can be empty: the computer players do attack, and an idle player loses.
- The font is drawn from a Mac font at the start, because the one in libGDX lacks "ő" and "ű".

**Light on many buildings**
- Going through all buildings and lamps for each pixel is too slow with 46 buildings. `lists()` cuts the screen into
  40 x 24 patches and writes down for each which buildings and lamps can reach it; `item(k)` in `lit.frag` reads that.
  This also made the showcase city about one and a half times as fast. Lists hold 24 buildings and 32 lamps; the longest so far are 15 and 23. The picture runs stop when one is too short.
- Writing to a texture (`glTexSubImage2D`) needs it bound in the active unit. In the wrong order the lists landed in
  the shadow picture, and the city got striped shadows without any error message.

**Saved games**
- `hp` and `build` count in money (the price), not in the points of a battle. `build` below the price means unfinished: it is drawn rising from the ground.
- At the start of the story Achilles is badly damaged. Damage from a save shows as soot and thin smoke; flames belong to buildings hit in a battle (`fires(n)`).
- Paved cells are kept as landscape features with their own tile; the yellow frames in them are right.

**Building**
- Don't write prices, limits or income again. `Rules` runs the old code; stubs (`nobody`) stand for the rest of the game.
  Proof that it is the same: energy and workers of each building on the player's planets come out as saved, and a day on Achilles brings 4123 cr where the save says 4124.
- The old rules go in steps of ten minutes, 144 a day, and money comes at midnight. One day lasts 90 s here, 15 s with F.
- `look()` changes when a building comes, goes, is finished or switched; then `scene()` puts the picture together again. Nothing else has to tell the view.
- The other planets of the player bring what they brought in the save. They are not simulated.
- A visit is written back into the running galaxy (`Realm.put`). It is all lost when the window closes or another save is opened, because saves are never written.
  Only the showcase city has no galaxy behind it.
- An unfinished building must not cast its shadow on its own site (`inside` in `lit.frag`), or a hard dark band appears.

**Look**
- Clear parts of the HD pictures hold white or old colours. Multiply colour with alpha first
  (the blend in `fill()`), or bright edges appear.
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

**Battles**
- `GroundwarManager` in the old game is unfinished. The real rules are in `PlanetScreen`, so `GroundWar` extends that.
  Don't give a method there a name that `PlanetScreen` has: an own `attack(unit, building)` once replaced the old one, and battles never ended.
- The damage of a shot counts about 0.3 s after `fired`. The shells on the screen only show it; they decide nothing.
- Guns exist only during a battle. In peace the garrison is parked by `deploy()`.
- A computer attacker that has only helpers left (radar, mine layer, paralizer) retreats, or the battle never ends.
- Army sizes come from `fair`, so that both sides have a chance. The garrison is filled up to 8 vehicles, because most planets in the saves
  have none or few. What the player has researched in the newest save (light tanks) mostly loses against alien fortresses; the list also
  offers all human vehicles and the alien ones.
- After a change to rules or armies read the "battles on them" line of `selfCheck`: about half should be won by the attackers.
- Vehicles have their own texture (4096 x 2048, made at the first battle or garrison). Only sheets in use go in.
- A fallen building stays in `ruins`; `houses` holds it too, sorted by `id`, so that the numbers of the others don't change.
- Not more than one headlight where vehicles stand close together, or a patch gets more lamps than its list holds.
- Sound is off in the picture runs; they only check that all 14 files load and play, at volume 0.

**Machine**
- `realesrgan` or another program on the graphics chip halves the speeds. Look with `pgrep -fl realesrgan`,
  don't stop it if another session started it, and measure again later.
- A sleeping screen gives a NullPointerException in `glfwGetMonitorPos`. `caffeinate -u -t 3` wakes it; `check.sh` does that.
- macOS needs `-XstartOnFirstThread` and `java.awt.headless=true`; both are in `build.gradle`.
- OpenGL 2.1, so GLSL 120: no integer textures, loops only with constant length (`HOUSES`, `LAMPS`).
- The `Unsafe` and "Unsupported JNI version" lines are LWJGL 3.3.3 complaining about Java 25. Harmless so far.
- Gradle stays at "75% EXECUTING" while the window is open. Exit value 143 means somebody stopped
  the program from outside; it is no crash.

## Road map

Step 1, any planet of a saved game, step 2, building, step 3, whole ground battles, and the star map of step 4 are done.
Still to come, each only on the user's yes: space battles, research, videos.

Known limits: battles between fleets, and of fleets for planets, are worked out by the old game's automatic battle and only shown as news;
nothing can be saved; it rains on moons and ice planets too, human cars and lamps stand in alien cities, and the list shows
all planets, also those the player has not found yet.

Ideas only: one tank as a real 3D model, the same test in jMonkeyEngine for comparison.

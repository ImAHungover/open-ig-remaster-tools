"""Redraw battle pictures at 2x from the 1996 originals, all local, no credits.

A ship strip shows the same ship from above at 64 angles. Neighbouring angles are turned into place and
combined, which recovers detail that a single 1996 frame does not have and removes the dot pattern.
Tanks and guns have too few angles for that: they are enlarged frame by frame like the colony buildings.
Explosions and energy shots get a soft rim instead of the 1996 dots, beams a glow instead of a dark edge.
Planets keep their 1996 grain. In the star background each star is drawn anew and the clouds are smoothed.

uv run --offline --with opencv-python-headless python3 tools/remaster_battle.py OUT_DIR inventions/spaceships/fighters/fighter_1_rotate ...
"""
import subprocess
import sys
import tempfile
from functools import partial
from pathlib import Path

import cv2
import numpy as np

from remaster_colony import ESRGAN, MODELS, PAD, bleed, dedither, ground, restore, unchecker

SRC = Path(__file__).resolve().parent.parent / "open-ig/images/generic"
ANGLES = 64
EXPLOSIONS = {  # frames, see ExplosionType.java
    "explosion_1": 11, "explosion_2": 11, "explosion_3": 18, "explosion_4": 30, "explosion_hit": 5,
    "explosion_blue_mini": 3, "explosion_gray": 29, "explosion_green": 38, "explosion_red": 19, "explosion_yellow": 16,
    "explosion_yellow_mini": 5, "rocket_explosions": 9, "rocket_explosions_2": 9}
BEAMS = "ion_projectile_rotate", "plasma_projectile_rotate", "laser_1_rotate", "laser_2_rotate", "laser_3_rotate", "laser_4_rotate"
UP = 4  # working size


def split(a, nx, ny):
    h, w = a.shape[0] // ny, a.shape[1] // nx
    return [a[y * h:y * h + h, x * w:x * w + w] for y in range(ny) for x in range(nx)]


def join(cells, nx):
    return np.vstack([np.hstack(cells[i:i + nx]) for i in range(0, len(cells), nx)])


def premultiply(a):
    a = a.astype(np.float32)
    return np.dstack([a[..., :3] * a[..., 3:] / 255, a[..., 3]])


def turn(f, steps, centre, k=1):
    """Turn a frame by a number of angle steps. The centre is given in 1996 pixels from the middle of the frame."""
    h, w = f.shape[:2]
    m = cv2.getRotationMatrix2D(((w - 1) / 2 + centre[0] * k, (h - 1) / 2 + centre[1] * k), -steps * 360 / ANGLES, 1)
    return cv2.warpAffine(f, m, (w, h), flags=cv2.INTER_LINEAR)


def misfit(frames, step, centre):
    return np.mean([np.abs(turn(frames[i], step, centre) - frames[(i + step) % ANGLES]).mean() for i in range(0, ANGLES, 3)])


def pivot(frames):
    grid = np.arange(-2, 2.01, .5)
    return min(((x, y) for x in grid for y in grid), key=lambda c: misfit(frames, 4, c) + misfit(frames, 1, c))


def combine(frames, rounds=6, reach=4):
    """Find the picture that, turned and shrunk, gives all neighbouring 1996 frames (iterative back-projection)."""
    centre = pivot(frames)
    near = misfit(frames, 1, centre)
    # some ships change more between angles: their farther neighbours count less
    weight = {k: np.exp(-(k / 2) ** 2 / 2) * (near / misfit(frames, abs(k), centre)) ** 2 if k else 1. for k in range(-reach, reach + 1)}
    h, w = frames[0].shape[:2]
    out = []
    for i in range(ANGLES):
        x = cv2.resize(frames[i], (w * UP, h * UP), interpolation=cv2.INTER_CUBIC)
        for _ in range(rounds):
            step = 0
            for k, g in weight.items():
                seen = cv2.resize(turn(x, k, centre, UP), (w, h), interpolation=cv2.INTER_AREA)
                miss = cv2.resize(frames[(i + k) % ANGLES] - seen, (w * UP, h * UP), interpolation=cv2.INTER_LINEAR)
                step = step + g * turn(miss, -k, centre, UP)
            x = np.clip(x + step / sum(weight.values()), 0, 255)
        out.append(x)
    return out


def finish(x):
    """Shrink to 2x with a clean edge and plain (not premultiplied) colors."""
    h, w = x.shape[:2]
    x = cv2.resize(x, (w * 2 // UP, h * 2 // UP), interpolation=cv2.INTER_AREA)
    solid = np.maximum(x[..., 3:], 1)
    color = np.where(x[..., 3:] > 40, x[..., :3] * 255 / solid, 0)
    alpha = np.clip((x[..., 3:] - 127) * 1.8 + 127, 0, 255)
    alpha[x[..., 3:] <= 40] = 0
    return np.clip(np.dstack([color, alpha]), 0, 255)


def enlarge(cells):
    """Real-ESRGAN on all frames of one picture at once, as a sheet with room around each frame. Returns them at 4x."""
    nx = int(np.ceil(np.sqrt(len(cells))))
    pads = [cv2.copyMakeBorder(c, PAD, PAD, PAD, PAD, cv2.BORDER_REPLICATE) for c in cells]
    pads += [pads[0]] * (-len(pads) % nx)
    with tempfile.TemporaryDirectory() as tmp:
        cv2.imwrite(tmp + "/in.png", np.clip(join(pads, nx), 0, 255).round().astype(np.uint8))
        subprocess.run([str(ESRGAN / "realesrgan-ncnn-vulkan"), "-i", tmp + "/in.png", "-o", tmp + "/out.png", "-n", MODELS[0],
                        "-s", "4"], check=True, cwd=ESRGAN, stderr=subprocess.DEVNULL)
        big = cv2.imread(tmp + "/out.png").astype(np.float32)
    p = PAD * 4
    return [c[p:-p, p:-p] for c in split(big, nx, len(pads) // nx)][:len(cells)]


def solid(f):
    return (f[..., 3] > 127).any()


def ships(cells):
    two = [finish(x) for x in combine([premultiply(f) for f in cells])]
    big = enlarge([bleed(f) for f in two])
    return [np.dstack([cv2.resize(q, f.shape[1::-1], interpolation=cv2.INTER_AREA) * .75 + f[..., :3] * .25, f[..., 3]])
            for f, q in zip(two, big)]


def shadow(f):
    """The mine layer floats over a checkerboard of dots: take it apart into the vehicle and a half see-through shadow."""
    m = np.pad(f[..., 3] > 127, 1).astype(int)
    side = m[:-2, 1:-1] + m[2:, 1:-1] + m[1:-1, :-2] + m[1:-1, 2:]
    dots = (f[..., 3] > 127) & (side == 0)
    size = f.shape[1] * 2, f.shape[0] * 2
    alpha = cv2.resize(cv2.GaussianBlur(dots.astype(np.float32), (0, 0), 1.2), size, interpolation=cv2.INTER_CUBIC)
    alpha = cv2.GaussianBlur(np.clip((alpha - .12) / .26, 0, 1) * .5, (0, 0), .8)[..., None]
    return np.where(dots[..., None], 0, f), f[dots][:, :3].sum(0) / max(dots.sum(), 1), alpha


def tanks(cells):
    parts = [shadow(f) for f in cells]
    if min(p[2].sum() for p in parts) > 100:
        out = []
        for r, (_, color, low) in zip(tanks([p[0] for p in parts]), parts):
            top = r[..., 3:] / 255
            alpha = top + low * (1 - top)
            out.append(np.dstack([(r[..., :3] * top + color * low * (1 - top)) / np.maximum(alpha, .01), alpha * 255]))
        return out
    big = enlarge([dedither(unchecker(bleed(f))) for f in cells])
    return [restore(f, q, True) for f, q in zip(cells, big)]


def explosions(cells):
    """Dark dots around a cloud become a soft rim, thin bright sparks stay crisp."""
    def grow(x, sigma):
        x = cv2.GaussianBlur(x.astype(np.float32), (0, 0), sigma, borderType=cv2.BORDER_CONSTANT)
        return cv2.resize(x, None, fx=2, fy=2, interpolation=cv2.INTER_CUBIC)

    out = []
    for f, q in zip(cells, enlarge([dedither(unchecker(bleed(f))) for f in cells])):
        mask = f[..., 3] > 127
        bright = mask & (f[..., :3].max(2) > 90)
        size = f.shape[1] * 2, f.shape[0] * 2
        plain = cv2.resize(bleed(f), size, interpolation=cv2.INTER_CUBIC)
        cloud = np.clip(grow(mask, 1.5) * 2 - 1, 0, 1)[..., None]
        color = cv2.resize(q, size, interpolation=cv2.INTER_AREA) * cloud + plain * (1 - cloud)
        color += cv2.GaussianBlur(plain, (0, 0), 5) - cv2.GaussianBlur(color, (0, 0), 5)
        rim = np.maximum(grow(mask, 1), np.clip(grow(bright, .5) * 1.5 - .15, 0, 1))
        out.append(np.dstack([color, np.clip(rim, 0, 1) * 255]))
    return out


def beams(cells):
    """All angles show the same straight beam: make one clean beam and turn it. The 1996 dark edge is its glow,
    the darker the color, the more it lets through."""
    frames = [premultiply(f) for f in cells]
    centre = pivot(frames)
    beam = sum(turn(x, -i, centre, UP) for i, x in enumerate(combine(frames))) / ANGLES
    beam = cv2.GaussianBlur(beam, (0, 0), sigmaX=UP * .7, sigmaY=.5)
    y, x = np.indices([n * 2 for n in cells[0].shape[:2]])
    edge = np.clip((np.minimum.reduce([x, y, x.max() - x, y.max() - y]) + .5) / 3, 0, 1)[..., None]  # tips fade, not cut off
    out = []
    for i in range(ANGLES):
        x = turn(beam, i, centre, UP)
        x = cv2.resize(x, None, fx=2 / UP, fy=2 / UP, interpolation=cv2.INTER_AREA)
        light = x[..., :3].max(2, keepdims=True)
        alpha = np.clip(light * 1.4, 0, 255) * edge
        out.append(np.dstack([np.clip(x[..., :3] * 255 / np.clip(light * 1.4, 1, 255), 0, 255), alpha]))
    return out


def planet(cells, dots=False):
    """The enlarger draws thick lines into the surface: keep the 1996 grain. The rim becomes one smooth curve.
    Only the Earth-like planet is made of dots instead of grain: softened first, the enlarger draws good clouds from it."""
    a = cells[0]
    h, w = a.shape[:2]
    mask = a[..., 3] > 127
    inner = cv2.erode(np.pad(mask, 1, mode="edge").astype(np.uint8), np.ones((3, 3)), iterations=2)[1:-1, 1:-1, None]
    c = bleed(np.dstack([a[..., :3], inner * 255]), 24)  # without the dark pixels along the rim
    c = np.where(inner, c, cv2.GaussianBlur(c, (0, 0), 3))
    c = cv2.GaussianBlur(unchecker(c, True), (0, 0), .7) if dots else dedither(c)
    c = cv2.copyMakeBorder(c, PAD * 2, PAD * 2, PAD * 2, PAD * 2, cv2.BORDER_REFLECT)
    q = enlarge([c if dots else unchecker(c, True)])[0]
    if not dots:
        q = cv2.copyMakeBorder(q, PAD * 4, PAD * 4, PAD * 4, PAD * 4, cv2.BORDER_REPLICATE)
        q = ground(np.dstack([c, np.full(c.shape[:2], 255, np.float32)]), q)[PAD * 4:-PAD * 4, PAD * 4:-PAD * 4]
    q = cv2.resize(q[PAD * 8:-PAD * 8, PAD * 8:-PAD * 8], (w * 2, h * 2), interpolation=cv2.INTER_AREA)
    rows = np.flatnonzero(mask.any(1))
    left = mask[rows].argmax(1).astype(np.float64)
    curve = np.polyval(np.polyfit(rows, left, 6), (np.arange(h * 2) + .5) / 2 - .5)
    assert np.abs(np.polyval(np.polyfit(rows, left, 6), rows) - left).max() < 3
    alpha = np.clip(np.arange(w * 2)[None] + 1 - curve[:, None] * 2, 0, 1)
    alpha[:rows[0] * 2] = alpha[rows[-1] * 2 + 2:] = 0
    return [np.dstack([q, alpha * 255])]


def stars(cells):
    """Every star of the 1996 picture is drawn anew as a small round point, over clouds without the dot pattern."""
    c = unchecker(cells[0][..., :3].astype(np.float32), True)
    h, w = c.shape[:2]
    clouds = cv2.medianBlur(np.clip(c, 0, 255).round().astype(np.uint8), 5).astype(np.float32)
    over = np.clip(c - clouds, 0, None)
    light = over.max(2)
    peak = (light == cv2.dilate(light, np.ones((3, 3)))) & (light > 20)
    big = np.zeros((h * 8, w * 8, 3), np.float32)
    for y, x in np.argwhere(peak):
        y0, y1, x0, x1 = max(y - 1, 0), min(y + 2, h), max(x - 1, 0), min(x + 2, w)
        part = light[y0:y1, x0:x1]
        cy, cx = (np.average(g, weights=part) for g in np.mgrid[y0:y1, x0:x1])  # between pixels: no grid
        big[min(int(cy * 8 + 4), h * 8 - 1), min(int(cx * 8 + 4), w * 8 - 1)] += over[y0:y1, x0:x1].sum((0, 1)) * 48
    points = cv2.resize(cv2.GaussianBlur(big, (0, 0), 3.2), (w * 2, h * 2), interpolation=cv2.INTER_AREA)
    clouds = cv2.GaussianBlur(cv2.resize(cv2.GaussianBlur(clouds, (0, 0), 1.1), (w * 2, h * 2), interpolation=cv2.INTER_CUBIC), (0, 0), 1.5)
    r = clouds + points
    r += c.mean((0, 1)) - r.mean((0, 1))
    r += np.random.default_rng(1).random((h * 2, w * 2, 1), np.float32) - .5  # hides banding
    return [r]


def main(out, names):
    for name in names:
        a = cv2.imread(str(SRC / (name + ".png")), cv2.IMREAD_UNCHANGED)
        base = name.split("/")[-1]
        turning = a.shape[1] == ANGLES * a.shape[0]
        draw, nx, ny = ((explosions, EXPLOSIONS[base], 1) if base in EXPLOSIONS else
                        (explosions, 1, 12) if base.endswith("_projectile_matrix") else
                        (tanks, 16, 3) if base == "rocket_matrix" else
                        (beams, ANGLES, 1) if base in BEAMS else
                        (partial(planet, dots=base == "spacewar_earth"), 1, 1) if base.startswith("spacewar_") else
                        (stars, 1, 1) if base == "battle_background" else
                        (tanks, 16, 5) if base.endswith("_matrix") else
                        (ships, ANGLES, 1) if turning else (tanks, 1, 1))  # stations do not turn
        cells = split(a, nx, ny)
        used = [i for i, f in enumerate(cells) if a.shape[2] == 3 or solid(f)]
        assert draw not in (ships, beams) or len(used) == ANGLES, name
        done = dict(zip(used, draw([cells[i] for i in used])))
        empty = np.zeros((cells[0].shape[0] * 2, cells[0].shape[1] * 2, a.shape[2]), np.float32)
        r = join([done.get(i, empty) for i in range(len(cells))], nx)
        assert r.shape == (a.shape[0] * 2, a.shape[1] * 2, a.shape[2]), name
        target = Path(out, name + ".png")
        target.parent.mkdir(parents=True, exist_ok=True)
        cv2.imwrite(str(target), np.clip(r, 0, 255).round().astype(np.uint8))
        print(name, flush=True)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])

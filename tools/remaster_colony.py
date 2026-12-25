"""Redraw colony pictures at 2x from the 1996 originals, all local, no credits.

The 1996 art mixes colors with a dot pattern that normal upscaling turns into noise. This script
removes the pattern, fills the transparent area with nearby colors (no dark or pale rims),
enlarges with Real-ESRGAN and restores the 1996 outline and average colors.

uv run --offline --with opencv-python-headless python3 tools/remaster_colony.py OUT_DIR buildings/human roads/human
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import cv2
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "open-ig/images/generic/colony"
ESRGAN = ROOT / "tools/realesrgan"
MODELS = "realesrgan-x4plus", "realesrgan-x4plus-anime"
PAD = 8


def bleed(a, n=12):
    """Spread the solid colors into the transparent area."""
    m = (a[..., 3] > 127).astype(np.float32)
    c = a[..., :3].astype(np.float32) * m[..., None]
    k = np.ones((3, 3), np.float32)
    for _ in range(n):
        s = cv2.filter2D(c, -1, k, borderType=cv2.BORDER_CONSTANT)
        w = cv2.filter2D(m, -1, k, borderType=cv2.BORDER_CONSTANT)
        new = (m == 0) & (w > 0.5)
        c[new] = s[new] / w[new][:, None]
        m[new] = 1
    c[m == 0] = c[m > 0].mean(0)
    return c


def unchecker(c, stripes=False, sigma=1.5):
    """Subtract a regular checker pattern: flip the sign of every second pixel, so that only the pattern is smooth.
    With stripes also every second row and column: only for ground, on buildings those are real grilles."""
    y, x = np.indices(c.shape[:2])
    for phase in (x + y, x, y) if stripes else (x + y,):
        sign = (phase % 2 * 2 - 1).astype(np.float32)[..., None]
        c = c - sign * cv2.GaussianBlur(c * sign, (0, 0), sigma)
    return c


def dedither(c, passes=2, limit=70):
    """Average pixels in a checker or one-pixel stripe pattern, leave real edges alone."""
    def diff(a, b):
        return np.abs(a - b).max(2)
    for _ in range(passes):
        p = np.pad(c, ((1, 1), (1, 1), (0, 0)), mode="edge")
        side = [p[1:-1, :-2], p[1:-1, 2:], p[:-2, 1:-1], p[2:, 1:-1]]
        diag = [p[:-2, :-2], p[:-2, 2:], p[2:, :-2], p[2:, 2:]]
        mean = sum(side) / 4
        w = (np.clip(1 - np.maximum.reduce([diff(v, mean) for v in side]) / 40, 0, 1)
             * np.clip(1 - np.maximum.reduce([diff(v, c) for v in diag]) / 40, 0, 1)
             * np.clip((limit * 1.6 - diff(c, mean)) / (limit * .6), 0, 1))
        c = c + (w * .5)[..., None] * (mean - c)
    return c


def ground(a, photo):
    """Sand and grass keep their 1996 grain, the enlarger would draw lines into them. It only helps on trees and rocks."""
    c = cv2.copyMakeBorder(unchecker(bleed(a), True), PAD, PAD, PAD, PAD, cv2.BORDER_REPLICATE)
    c = cv2.resize(c, None, fx=4, fy=4, interpolation=cv2.INTER_CUBIC)
    c += (c - cv2.GaussianBlur(c, (0, 0), 4)) * .25
    g = c.mean(2)
    contrast = cv2.GaussianBlur(np.abs(g - cv2.GaussianBlur(g, (0, 0), 12)), (0, 0), 10)
    w = np.clip((contrast - 12) / 20, 0, .6)[..., None]
    return np.clip(c * (1 - w) + photo * w, 0, 255)


def keep_grain(path):
    """Ground, and alien roads: the enlarger joins their dotted lines into broken dashes."""
    return path.parent.parent.name == "surfaces" or path.parent.parent.name == "roads" and path.parent.name != "human"


def outline(solid, smooth):
    """The 1996 outline at 2x, smoothed by at most one pixel. Ground tiles must fit exactly: not smoothed."""
    n = np.repeat(np.repeat(solid.astype(np.uint8), 2, 0), 2, 1)
    if not smooth:
        return n.astype(np.float32)
    h, w = solid.shape
    m = cv2.resize(np.pad(solid.astype(np.float32), PAD, mode="edge"), None, fx=4, fy=4, interpolation=cv2.INTER_CUBIC)
    m = (cv2.GaussianBlur(m, (0, 0), 2.2) > .5).astype(np.float32)[PAD * 4:-PAD * 4, PAD * 4:-PAD * 4]
    m = cv2.resize(m, (w * 2, h * 2), interpolation=cv2.INTER_AREA)
    k = np.ones((3, 3), np.uint8)
    return np.where(cv2.erode(n, k, borderValue=1) > 0, 1, np.where(cv2.dilate(n, k) == 0, 0, m))


def lights(a):
    """Light maps are single glowing pixels: only soften them. Colors are premultiplied, as Tile.addLight expects."""
    h, w = a.shape[:2]
    m = (a[..., 3:] > 127).astype(np.float32)
    big = cv2.resize(np.dstack([a[..., :3] * m, m * 255]), (w * 2, h * 2), interpolation=cv2.INTER_NEAREST)
    return np.clip(cv2.GaussianBlur(big, (0, 0), .6, borderType=cv2.BORDER_CONSTANT) * 1.15, 0, 255)


def sharpest(photo, drawn):
    """The photo model looks better but melts strong dot patterns into blur: use the drawing model there."""
    def detail(x):
        x = x.astype(np.float32).mean(2)
        return cv2.GaussianBlur(np.abs(x - cv2.GaussianBlur(x, (0, 0), 4)), (0, 0), 14) + .5
    w = np.clip((.75 - detail(photo) / detail(drawn)) / .2, 0, 1)
    w = cv2.GaussianBlur(cv2.dilate(w, np.ones((25, 25))), (0, 0), 8)[..., None]
    return photo * (1 - w) + drawn * w


def restore(a, big, smooth):
    """Bring the enlarged colors back to the 1996 average and cut out the outline."""
    h, w = a.shape[:2]
    q = cv2.resize(big, (w * 2, h * 2), interpolation=cv2.INTER_AREA).astype(np.float32)
    old = cv2.resize(bleed(a), (w * 2, h * 2), interpolation=cv2.INTER_LINEAR)
    q += cv2.GaussianBlur(old, (0, 0), 5) - cv2.GaussianBlur(q, (0, 0), 5)
    return np.dstack([np.clip(q, 0, 255), outline(a[..., 3] > 127, smooth) * 255])


def main(out, folders):
    with tempfile.TemporaryDirectory() as tmp:
        small = Path(tmp, "small")
        small.mkdir()
        jobs = {}
        for f in sorted(p for d in folders for p in (SRC / d).glob("*.png")):
            if f.parent.parent.name == "surfaces" and not f.name.startswith("tile_"):
                continue  # backdrops of other screens, not tiles
            a = cv2.imread(str(f), cv2.IMREAD_UNCHANGED)
            if a.ndim < 3 or a.shape[2] < 4:
                a = cv2.cvtColor(a, cv2.COLOR_GRAY2BGRA if a.ndim < 3 else cv2.COLOR_BGR2BGRA)
            target = Path(out) / f.relative_to(SRC)
            target.parent.mkdir(parents=True, exist_ok=True)
            if f.stem.endswith("_lights"):
                cv2.imwrite(str(target), lights(a).round().astype(np.uint8))
                continue
            name = "%04d.png" % len(jobs)
            jobs[name] = a, target
            p = cv2.copyMakeBorder(dedither(unchecker(bleed(a))), PAD, PAD, PAD, PAD, cv2.BORDER_REPLICATE)
            cv2.imwrite(str(small / name), np.clip(p, 0, 255).round().astype(np.uint8))
        for model in MODELS:
            Path(tmp, model).mkdir()
            subprocess.run([str(ESRGAN / "realesrgan-ncnn-vulkan"), "-i", str(small), "-o", str(Path(tmp, model)),
                            "-n", model, "-s", "4"], check=True, cwd=ESRGAN, stderr=subprocess.DEVNULL)
        for name, (a, target) in jobs.items():
            pair = [cv2.imread(str(Path(tmp, model, name))) for model in MODELS]
            for q in pair:
                assert q is not None and q.shape[:2] == ((a.shape[0] + 2 * PAD) * 4, (a.shape[1] + 2 * PAD) * 4), target
            q = ground(a, pair[0]) if keep_grain(target) else sharpest(*pair)
            r = restore(a, q[PAD * 4:-PAD * 4, PAD * 4:-PAD * 4], target.parent.parent.name == "buildings")
            cv2.imwrite(str(target), r.round().astype(np.uint8))
        print(len(jobs), "pictures redrawn")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])

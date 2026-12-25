"""Rebuild the star map galaxy at 4x from the 1996 picture.

Same galaxies, arms and stars in the same places: the dithering is smoothed away, dust and
star-cloud detail is generated where the 1996 picture is bright, and each star is drawn anew.
Run: uv run --offline --with numpy --with opencv-python-headless python3 tools/make_starmap_background.py --out FILE
"""
import argparse

import cv2
import numpy as np

SRC = "open-ig/images/generic/starmap/background.png"
K = 4


def fbm(h, w, cell, octaves, rng, ridged=False):
    total, amp, norm = np.zeros((h, w), np.float32), 1.0, 0
    for _ in range(octaves):
        g = rng.standard_normal((int(h / cell) + 4, int(w / cell) + 4)).astype(np.float32)
        v = cv2.resize(g, None, fx=cell, fy=cell, interpolation=cv2.INTER_CUBIC)
        oy, ox = rng.integers(0, max(1, int(cell)), 2)
        v = v[oy:oy + h, ox:ox + w]
        total += amp * ((0.8 - np.abs(v)) if ridged else v)
        norm += amp
        amp *= 0.72
        cell = max(cell / 2, 1)
    return total / norm


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--enlarged", default="video-remaster/starmap_claude/old_2x/background.png", help="the plain 2x enlargement of the 1996 picture")
    a = ap.parse_args()
    rng = np.random.default_rng(4)
    src = cv2.imread(SRC)[..., :3].astype(np.float32)
    h, w = src.shape[:2]
    H, W = h * K, w * K

    # stars: small, clearly brighter than what surrounds them
    lum = cv2.GaussianBlur(src.max(2), (0, 0), 0.9)
    local = cv2.medianBlur(np.clip(lum, 0, 255).astype(np.uint8), 31).astype(np.float32)
    peak = (lum == cv2.dilate(lum, np.ones((7, 7)))) & (lum - local > 22) & (local < 60)
    stars = [(x, y, lum[y, x] - local[y, x]) for y, x in np.argwhere(peak)]
    hide = np.zeros((h, w), np.uint8)
    for x, y, b in stars:
        cv2.circle(hide, (int(x), int(y)), 5 if b < 60 else 8, 255, -1)
    clean = cv2.inpaint(src.astype(np.uint8), hide, 4, cv2.INPAINT_TELEA)

    # two passes: strong smoothing for the empty sky; the 2x enlargement, which kept the dust lanes, for the arms
    soft = cv2.resize(cv2.GaussianBlur(clean.astype(np.float32), (0, 0), 7), (W, H), interpolation=cv2.INTER_CUBIC)
    big = cv2.imread(a.enlarged)[..., :3]
    big = cv2.inpaint(big, cv2.resize(hide, (w * 2, h * 2), interpolation=cv2.INTER_NEAREST), 5, cv2.INPAINT_TELEA)
    mid = cv2.GaussianBlur(cv2.resize(big.astype(np.float32), (W, H), interpolation=cv2.INTER_CUBIC), (0, 0), 1.5)
    mid += 0.45 * (mid - cv2.GaussianBlur(mid, (0, 0), 9)) + 0.25 * (mid - cv2.GaussianBlur(mid, (0, 0), 30))
    m = np.clip((cv2.GaussianBlur(mid.max(2), (0, 0), 12) - 41) / 14, 0, 1)[..., None]
    base = soft * (1 - m) + mid * m

    # detail is drawn out along the arms (direction of least change), so it does not hide them
    g = cv2.GaussianBlur(base.max(2), (0, 0), 6)
    gx, gy = cv2.Sobel(g, cv2.CV_32F, 1, 0), cv2.Sobel(g, cv2.CV_32F, 0, 1)
    jxx, jyy, jxy = (cv2.GaussianBlur(v, (0, 0), 22) for v in (gx * gx, gy * gy, gx * gy))
    ang = 0.5 * np.arctan2(2 * jxy, jxx - jyy) + np.pi / 2
    noise = fbm(H, W, 26, 5, rng)
    gridx, gridy = np.meshgrid(np.arange(W, dtype=np.float32), np.arange(H, dtype=np.float32))
    streak = noise.copy()
    for sign in (1, -1):
        px, py = gridx.copy(), gridy.copy()
        dx, dy = sign * np.cos(ang).astype(np.float32), sign * np.sin(ang).astype(np.float32)
        for _ in range(6):
            vx, vy = cv2.remap(dx, px, py, 1), cv2.remap(dy, px, py, 1)
            px += 3 * vx
            py += 3 * vy
            streak += cv2.remap(noise, px, py, 1, borderMode=cv2.BORDER_REFLECT)
    streak /= streak.std()
    fine = fbm(H, W, 10, 4, rng)
    fine /= fine.std()

    glow = np.clip((cv2.GaussianBlur(base.max(2), (0, 0), 3) - 42) / 70, 0, 1)
    arm = np.sqrt(glow) * (1 - 0.9 * np.clip((glow - 0.35) / 0.45, 0, 1))
    img = base * np.exp(arm * (0.13 * streak + 0.09 * fine))[..., None]
    img *= (1 + 0.12 * fbm(H, W, 420, 4, rng))[..., None]

    # unresolved star dust, denser in the arms
    dust = np.zeros((H, W), np.float32)
    n = 60000
    ys, xs = rng.integers(0, H, n), rng.integers(0, W, n)
    keep = rng.random(n) < 0.05 + 0.95 * arm[ys, xs]
    dust[ys[keep], xs[keep]] = rng.pareto(2.6, keep.sum()).clip(0, 5) * 60
    dust = cv2.GaussianBlur(dust, (0, 0), 0.75)
    img += dust[..., None] * np.array([1.0, 0.82, 0.88], np.float32)

    # the 1996 stars, sharp core and soft halo
    r = 40
    yy, xx = np.mgrid[-r:r + 1, -r:r + 1].astype(np.float32)
    d2 = xx * xx + yy * yy
    for x, y, b in stars:
        s = min(b, 130) / 130
        spot = 235 * (0.35 + 0.65 * s) * np.exp(-d2 / (2 * (1.3 + 1.9 * s) ** 2)) + 70 * s * np.exp(-np.sqrt(d2) / (3 + 5 * s))
        cx, cy = int(x * K + K / 2), int(y * K + K / 2)
        y0, y1, x0, x1 = max(0, cy - r), min(H, cy + r + 1), max(0, cx - r), min(W, cx + r + 1)
        img[y0:y1, x0:x1] += spot[y0 - cy + r:y1 - cy + r, x0 - cx + r:x1 - cx + r, None] * np.array([1, 0.80, 0.86], np.float32)

    img += rng.random((H, W, 1), np.float32) - 0.5  # hides banding in the dark sky
    img = np.clip(img + 0.5, 0, 255).astype(np.uint8)
    drift = abs(img.mean((0, 1)) - src.mean((0, 1)))
    assert img.shape == (H, W, 3) and drift.max() < 6, drift  # names and icons must stay as readable as before
    cv2.imwrite(a.out, img)
    print(img.shape, len(stars), "stars, brightness change", drift.round(1))


if __name__ == "__main__":
    main()

"""Draw the turning star map planets anew (64 steps, light from the right as in 1996).

The 1996 strips are 30 px dithered balls, too small to enlarge. Colours are taken from them,
the ground is generated on a sphere, so the turn closes without a jump.
The ground moves right to left, as in 1996.
Run: uv run --offline --with numpy --with opencv-python-headless python3 tools/make_starmap_planets.py --out DIR
"""
import argparse
import os

import cv2
import numpy as np

SRC = "open-ig/images/generic/starmap/planets/planet_%s_%dx%d.png"
SIZES = (5, 6, 7, 8, 9, 10, 12, 13, 15, 17, 20, 24, 30)
STEPS = 64
SS = 3  # supersampling


def noise3(p, seed):
    """Smooth value noise at points p (..., 3)."""
    rng = np.random.default_rng(seed)
    n = 32
    grid = rng.random((n, n, n), np.float32)
    i = np.floor(p).astype(int)
    f = p - i
    f = f * f * f * (f * (f * 6 - 15) + 10)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (np.abs(1 - dx - f[..., 0]) * np.abs(1 - dy - f[..., 1]) * np.abs(1 - dz - f[..., 2]))
                out = out + w * grid[(i[..., 0] + dx) % n, (i[..., 1] + dy) % n, (i[..., 2] + dz) % n]
    return out * 2 - 1


def fbm(p, freq, octaves, seed, ridged=False):
    total, amp, norm = 0, 1.0, 0
    for o in range(octaves):
        v = noise3(p * freq + 7.3 * o, seed + o)
        total = total + amp * ((1 - 2 * np.abs(v)) if ridged else v)
        norm += amp
        amp *= 0.55
        freq *= 2.03
    return total / norm


def craters(p, count, rmin, rmax, seed):
    rng = np.random.default_rng(seed)
    h = np.zeros(p.shape[:-1])
    for _ in range(count):
        c = rng.normal(size=3)
        c /= np.linalg.norm(c)
        r = rmin * (rmax / rmin) ** (rng.random() ** 2.2)
        d = np.arccos(np.clip(p @ c, -1, 1)) / r
        h += r * (np.where(d < 1, d * d - 1, 0) * 0.9 + 0.55 * np.exp(-((d - 1) / 0.22) ** 2))
    return h


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return a + (b - a) * t[..., None]


def rgb(*c):
    return np.array(c, float) / 255


def surface(kind, p):
    """Return colour (h, w, 3) and height for sphere points p."""
    warp = p + 0.25 * np.stack([fbm(p, 2, 3, 900 + k) for k in range(3)], -1)
    big = fbm(warp, 1.7, 6, 11)
    fine = fbm(p, 9, 4, 50)
    lat = np.abs(p[..., 1])
    if kind == "earth":
        land = smooth(-0.02, 0.05, big + 0.05)
        ground = mix(rgb(112, 122, 84), rgb(166, 142, 112), smooth(-0.25, 0.3, fbm(p, 4, 4, 23)))
        col = mix(mix(rgb(38, 78, 120), rgb(78, 128, 152), smooth(-0.3, 0, big)), ground, land)
        cloud = smooth(0.02, 0.42, fbm(warp * [1, 1.7, 1], 2.6, 6, 77) + 0.1)
        ice = smooth(0.80, 0.90, lat + 0.12 * fine)
        return mix(mix(col, rgb(228, 236, 240), ice), rgb(240, 242, 245), cloud * 0.85), 0.05 * land * (big + 0.3 * fine) * (1 - cloud)
    if kind == "desert":
        band = fbm(warp * [1, 2.4, 1], 2.2, 6, 31)
        col = mix(rgb(126, 88, 26), rgb(214, 170, 62), smooth(-0.45, 0.4, band + 0.25 * fine))
        ridge = fbm(warp, 3, 5, 37, True)
        return mix(col, rgb(236, 206, 128), smooth(0.35, 0.7, band) * 0.7), 0.05 * ridge + 0.02 * fine
    if kind == "cratered":
        h = craters(p, 170, 0.035, 0.30, 5)
        col = mix(rgb(122, 58, 48), rgb(196, 110, 94), smooth(-0.4, 0.4, big + 0.3 * fine))
        return np.clip(col * (1 + 1.6 * h[..., None]), 0, 1), 1.0 * h + 0.012 * fine
    if kind == "rocky":
        ridge = fbm(warp, 2.4, 6, 41, True)
        t = smooth(-0.12, 0.14, fbm(warp, 1.5, 5, 45))
        col = mix(rgb(128, 98, 34), rgb(112, 122, 132), t)
        return col * (0.72 + 0.5 * smooth(-0.3, 0.6, ridge))[..., None], 0.10 * ridge + 0.02 * fine
    if kind == "ice":
        crack = fbm(warp, 3.2, 6, 61, True)
        col = mix(rgb(150, 172, 186), rgb(226, 236, 242), smooth(-0.35, 0.35, big))
        return mix(col, rgb(92, 128, 156), smooth(0.45, 0.75, crack) * 0.75), -0.035 * crack + 0.012 * fine
    if kind == "liquid":
        swirl = fbm(warp + 0.35 * np.stack([fbm(warp, 3, 3, 500 + k) for k in range(3)], -1), 2.4, 6, 71)
        col = mix(rgb(0, 74, 122), rgb(24, 158, 200), smooth(-0.35, 0.35, swirl))
        return mix(col, rgb(170, 226, 238), smooth(0.24, 0.55, swirl) * 0.7), 0.012 * swirl
    h = fbm(warp, 2.1, 6, 81, True)  # alien (neptoplasm)
    vein = smooth(0.12, 0.55, h) * smooth(0.95, 0.35, lat)
    col = mix(rgb(96, 46, 34), rgb(168, 92, 70), smooth(-0.4, 0.4, big))
    return mix(col, rgb(240, 200, 170), vein * 0.9), 0.09 * h + 0.02 * fine


def sphere_map(kind, h=512):
    """Colour and relief light on a longitude/latitude map; relief is lit later per frame."""
    lat = (0.5 - (np.arange(h) + 0.5) / h) * np.pi
    lon = (np.arange(2 * h) + 0.5) / (2 * h) * 2 * np.pi
    lon, lat = np.meshgrid(lon, lat)
    p = np.stack([np.cos(lat) * np.sin(lon), np.sin(lat), np.cos(lat) * np.cos(lon)], -1)
    col, hgt = surface(kind, p)
    step = 2 * np.pi / (2 * h)
    dlon = (np.roll(hgt, -1, 1) - np.roll(hgt, 1, 1)) / (2 * step) / np.maximum(np.cos(lat), 0.15)
    dlat = -np.gradient(hgt, step, axis=0)
    return col.astype(np.float32), np.stack([dlon, dlat], -1).astype(np.float32)


def strip(maps, kind, px):
    col, slope = maps
    H, W = col.shape[:2]
    n = px * SS
    c = (np.arange(n) + 0.5) / n * 2 - 1
    x, y = np.meshgrid(c, -c)
    rr = x * x + y * y
    R = 1 - 0.5 / px  # keep the soft edge inside the picture
    inside = rr < R * R
    x, y = x / R, y / R
    z = np.sqrt(np.clip(1 - x * x - y * y, 0, 1))
    sun = np.array([0.86, 0.12, 0.50])
    sun /= np.linalg.norm(sun)
    lat = np.arcsin(np.clip(y, -1, 1))
    lon0 = np.arctan2(x, z)
    cl = np.maximum(np.cos(lat), 1e-3)
    east = np.stack([z / cl, 0 * x, -x / cl], -1)
    north = np.stack([-y * x / cl, cl, -y * z / cl], -1)
    nrm = np.stack([x, y, z], -1)
    my = ((0.5 - lat / np.pi) * H - 0.5).astype(np.float32)
    frames = []
    for k in range(STEPS):
        mx = ((lon0 + 2 * np.pi * k / STEPS) / (2 * np.pi) * W - 0.5) % W
        args = (mx.astype(np.float32), my, cv2.INTER_LINEAR)
        a = cv2.remap(col, *args, borderMode=cv2.BORDER_WRAP)
        s = cv2.remap(slope, *args, borderMode=cv2.BORDER_WRAP)
        q = nrm - s[..., :1] * east - s[..., 1:] * north
        q /= np.linalg.norm(q, axis=-1, keepdims=True)
        base = nrm @ sun
        light = np.clip(q @ sun, 0, 1) * smooth(-0.10, 0.25, base)
        out = a * (0.035 + 1.18 * light)[..., None]
        air = {"earth": (0.45, 0.65, 1), "liquid": (0.3, 0.75, 1), "ice": (0.6, 0.8, 1), "desert": (1, 0.8, 0.45)}.get(kind)
        if air:
            out += np.array(air) * ((1 - z) ** 3 * smooth(-0.05, 0.6, base) * 0.45)[..., None]
        out = np.clip(out, 0, 1) * inside[..., None]
        al = cv2.resize(inside.astype(np.float32), (px, px), interpolation=cv2.INTER_AREA)
        c3 = cv2.resize(out.astype(np.float32), (px, px), interpolation=cv2.INTER_AREA) / np.maximum(al, 1e-4)[..., None]
        frames.append(np.dstack([c3[..., ::-1], al]))
    return np.clip(np.hstack(frames) * 255 + 0.5, 0, 255).astype(np.uint8)


def make(job):
    kind, out, scale = job
    maps = sphere_map(kind)
    for s in SIZES:
        img = strip(maps, kind, s * scale)
        assert img.shape == (s * scale, s * scale * STEPS, 4)
        cv2.imwrite(os.path.join(out, os.path.basename(SRC % (kind, s, s))), img)
    return kind


if __name__ == "__main__":
    from multiprocessing import Pool
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--scale", type=int, default=2)
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)
    with Pool(4) as pool:
        for k in pool.imap(make, [(k, a.out, a.scale) for k in ("earth", "desert", "cratered", "rocky", "ice", "liquid", "alien")]):
            print("done", k)

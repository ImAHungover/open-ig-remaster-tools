"""Makes the sharper pictures of the colony test in colony-test/details (4 picture dots per 1996 dot).

Buildings and roads of all peoples, big pieces of landscape of all planets, vehicles, guns, ships and the planets of the star map are enlarged with
Real-ESRGAN on this Mac; human roads, cars, street lamps and smoke are drawn here. It makes only what is missing,
so it can be stopped and started again. After changes in assets-hd delete the old pictures in details/ first.

    uv run --offline --with opencv-python-headless python3 colony-test/make_details.py
"""
import glob
import re
import subprocess
import tempfile
from pathlib import Path

import cv2
import numpy as np

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
HD = ROOT / "assets-hd/images/generic"
OUT = HERE / "details"
DATA = ROOT / "open-ig/data/generic/campaign/main"
PLANETS = tuple(d.name + "_" for d in (HD / "colony/surfaces").iterdir())
ESRGAN = ROOT / "tools/realesrgan"
U, V = np.array([30., -12.]), np.array([28., 15.])  # one cell to the upper right and to the lower right


def save(name, rgb, alpha):
    a = np.clip(alpha, 0, 1)[..., None]
    cv2.imwrite(str(OUT / (name + ".png")), np.dstack([np.clip(rgb, 0, 255), a * 255]).round().astype(np.uint8))


# ---- enlarged pictures ----

def sources():
    """Name -> picture, for everything that gets enlarged."""
    result = {}
    xml = (DATA / "buildings.xml").read_text()
    for f in sorted(set(re.findall(r"image=['\"](colony/buildings/\w+/\w+)['\"]", xml))):
        result["_".join(f.split("/")[-2:])] = HD / (f + ".png")
    for f in sorted(HD.glob("colony/roads/*/road_*.png")):
        if f.parent.name != "human" and not f.stem.endswith("_lights"):
            result[f.parent.name + "_" + f.stem] = f
    for d in sorted((HD / "colony/surfaces").iterdir()):
        used = set()
        for m in (DATA / "surfaces").glob(d.name + "_*.xml"):
            used |= set(re.findall(r"id=['\"](\d+)", m.read_text()))
        for f in sorted(d.glob("tile_*.png")):
            if str(int(f.stem[-3:])) in used:
                a = cv2.imread(str(f), -1)
                if a.shape[0] > 60:  # higher than one flat cell
                    result[d.name + "_" + f.stem] = f
    result = {n: cv2.imread(str(f), -1) for n, f in result.items() if not (OUT / (n + ".png")).exists()}
    view = (HERE / "src/ColonyTest.java").read_text()
    for sheet, column in set(re.findall(r'\{ "((?:cruisers|fighters)/\w+)", [\d.]+f, [\d.]+f, (\d+)', view)):
        a = cv2.imread(str(HD / "inventions/spaceships" / (sheet + ".png")), -1)
        n = a.shape[0]
        result["ship_%s%s" % (Path(sheet).name, column)] = a[:, int(column) * n:(int(column) + 1) * n]
    stars = (HERE / "src/StarMap.java").read_text()
    for sheet in sorted(set(re.findall(r'"((?:cruisers|battleships)/\w+_rotate)"', stars))):
        a = cv2.imread(str(HD / "inventions/spaceships" / (sheet + ".png")), -1)
        result["ship_" + Path(sheet).name] = a[:, :a.shape[0]]  # the one that looks to the right
    result["unit_mine"] = cv2.imread(str(HD / "groundwar/mine.png"), -1)
    rocket = cv2.imread(str(HD / "inventions/weapons/vehicles/rocket_matrix.png"), -1)
    result["unit_rocket_matrix"] = turns(rocket[:rocket.shape[0] // 3], 60, 60)
    for f in set(re.findall(r'(?:normal|alternative|image)="(inventions/(?:weapons|buildings/military)[^"]*_matrix)"', (DATA / "battle.xml").read_text())):
        a = cv2.imread(str(HD / (f + ".png")), -1)
        a = a[:a.shape[0] // 5].copy()  # only the row that does not fire
        if "mine_layer" in f:
            a[41:] = 0  # it hovers over a painted shadow
        result["unit_" + Path(f).name] = turns(a, 136, 78) if "gun" in f else turns(a, 84, 72)
    return {n: p for n, p in result.items() if not (OUT / (n + ".png")).exists()}


def turns(row, w, h):
    """The 16 directions of a vehicle or gun, less of the empty space around it, in two rows of eight."""
    n, high = row.shape[1] // 16, row.shape[0]
    x, y = (n - w) // 2, (high - h) // 2
    cells = [row[y:y + h, k * n + x:k * n + x + w] for k in range(16)]
    return np.vstack([np.hstack(cells[:8]), np.hstack(cells[8:])])


def enlarge(pictures):
    pad = 16
    with tempfile.TemporaryDirectory() as tmp:
        a, b = Path(tmp, "in"), Path(tmp, "out")
        a.mkdir()
        b.mkdir()
        for name, p in pictures.items():
            assert p.shape[2] == 4, name
            # give clear dots the nearest solid colour, or every edge gets a white or black rim
            clear = cv2.copyMakeBorder((p[..., 3] < 128).astype(np.uint8), pad, pad, pad, pad, cv2.BORDER_CONSTANT, value=1)
            # the outermost dots of the pictures are often pale: take the colour from one dot further in
            inner = clear if not name.startswith(PLANETS + ("ship", "unit")) else cv2.dilate(clear, np.ones((3, 3), np.uint8))
            _, label = cv2.distanceTransformWithLabels(inner, cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
            at = np.zeros(label.max() + 1, int)
            ys, xs = np.where(inner == 0)
            at[label[ys, xs]] = ys * label.shape[1] + xs
            rgb = cv2.copyMakeBorder(p[..., :3], pad, pad, pad, pad, cv2.BORDER_REPLICATE)
            cv2.imwrite(str(a / (name + ".png")), rgb.reshape(-1, 3)[at[label]])
        subprocess.run([str(ESRGAN / "realesrgan-ncnn-vulkan"), "-i", str(a), "-o", str(b), "-n", "realesrgan-x4plus", "-s", "4",
                        "-m", str(ESRGAN / "models")], check=True, stderr=subprocess.DEVNULL)
        for name, p in pictures.items():
            big = cv2.imread(str(b / (name + ".png")))
            h, w = p.shape[:2]
            rgb = cv2.resize(big, None, fx=.5, fy=.5, interpolation=cv2.INTER_AREA)[pad * 2:(pad + h) * 2, pad * 2:(pad + w) * 2].astype(np.float32)
            shape = (p[..., 3] >= 128).astype(np.uint8)
            if name.startswith(("ship", "unit")):  # these carry a pale or dark rim
                shape = cv2.erode(cv2.copyMakeBorder(shape, 1, 1, 1, 1, cv2.BORDER_CONSTANT), np.ones((3, 3), np.uint8))[1:-1, 1:-1]
            solid = cv2.copyMakeBorder(shape.astype(np.float32), 4, 4, 4, 4, cv2.BORDER_REPLICATE)
            soft = cv2.resize(cv2.GaussianBlur(solid, (0, 0), 1.0), None, fx=2, fy=2, interpolation=cv2.INTER_CUBIC)[8:-8, 8:-8]
            alpha = np.clip((soft - .5) * 2.4 + .5, 0, 1)
            if name.startswith(PLANETS):
                alpha = alpha * melt(rgb, alpha)
            save(name, rgb, alpha)


def melt(rgb, alpha):
    """Lets the sand or grass around a bush fade out, so its square floor does not show."""
    lab = cv2.cvtColor((rgb / 255).astype(np.float32), cv2.COLOR_BGR2LAB)
    lab = cv2.GaussianBlur(lab, (0, 0), 3)
    inside = cv2.distanceTransform((cv2.copyMakeBorder(alpha, 1, 1, 1, 1, cv2.BORDER_CONSTANT) > .5).astype(np.uint8), cv2.DIST_L2, 5)[1:-1, 1:-1]
    rim = (inside > 2) & (inside < 12)
    floor = np.median(lab[rim], axis=0)
    like = np.exp(-((np.linalg.norm((lab - floor) * [.6, 1, 1], axis=2) / 13) ** 2))
    fade = np.clip((inside - 1) / 26, 0, 1)
    fade = fade * fade * (3 - 2 * fade)
    return 1 - np.clip(like * 1.5, 0, 1) * (1 - fade)


# ---- roads ----

def road(name):
    """One road cell seen from the side: pavement, kerb, orange line, lane lights. s counts along, all lengths in cells."""
    scale = 16
    x, y = np.meshgrid((np.arange(60 * scale) + .5) / scale - 1, (np.arange(29 * scale) + .5) / scale - 1)
    y = y - 12
    det = U[0] * V[1] - U[1] * V[0]
    u = (x * V[1] - y * V[0]) / det
    v = (y * U[0] - x * U[1]) / det
    side = {"west": u, "east": 1 - u, "north": v, "south": 1 - v}
    along = {"west": v, "east": v, "north": u, "south": u}
    open_ = [s for s in side if s in name] if name != "road_cross" else list(side)
    d = np.full(u.shape, 9.)  # distance to the pavement's outer edge
    s = np.zeros(u.shape)
    for k in side:
        if k not in open_:
            s = np.where(side[k] < d, along[k], s)
            d = np.minimum(d, side[k])
    for a in ("north", "south"):
        for b in ("west", "east"):
            p, q = side[a], side[b]
            if a not in open_ and b not in open_:  # round bend
                r = .42
                near = (p < r) & (q < r)
                d = np.where(near, r - np.hypot(r - p, r - q), d)
            elif a in open_ and b in open_:  # only the corner of the neighbour's pavement
                c = np.hypot(np.maximum(p, 0), np.maximum(q, 0))
                s = np.where(c < d, .08, s)
                d = np.minimum(d, c)
    aa = .5 / 16
    step = lambda e, t: np.clip((t - e) / aa + .5, 0, 1)
    band = lambda a, b, t: step(a, t) * (1 - step(b, t))
    rgb = np.empty(u.shape + (3,))
    rgb[:] = (118, 106, 98)
    # lane middle a little lighter, gutter darker
    rgb *= (1 - .16 * np.exp(-((d - .17) / .05) ** 2))[..., None]

    def paint(color, mask):
        rgb[:] = rgb * (1 - mask[..., None]) + np.array(color, float) * mask[..., None]

    pavement = 1 - step(.145, d)
    paint((158, 156, 152), pavement)
    slab = np.minimum(np.abs((s * 5 + .5) % 1 - .5) / 5, np.abs(d - .06))
    paint((122, 120, 118), pavement * (1 - step(.006, slab)) * .8)
    paint((196, 194, 188), band(.112, .145, d))
    paint((62, 58, 56), band(.145, .162, d))
    line = band(.205, .235, d)
    paint((30, 160, 240), line * .92)
    glow = np.zeros(u.shape + (3,))

    def light(color, mask):
        glow[:] = np.maximum(glow, np.array(color, float) * mask[..., None])

    soft = lambda t, w: np.exp(-(t / w) ** 2)
    light((20, 130, 255), np.maximum(band(.208, .232, d), .30 * soft(d - .22, .045)))
    if len(open_) == 2 and (set(open_) == {"north", "south"} or set(open_) == {"west", "east"}):
        across, on = (u, v) if "north" in open_ else (v, u)
        dash = band(.30, .70, (on * 2) % 1)
        paint((205, 208, 210), band(.489, .511, across) * dash * .75)
        stud = np.hypot(across - .5, ((on * 4) % 1 - .5) / 4)
        light((200, 190, 40), np.maximum(1 - step(.020, stud), .35 * soft(stud, .05)))
    else:
        for k in open_:  # an arrow head that points out of the crossing
            t, w = side[k], along[k] - .5
            arrow = band(.13, .29, t) * (1 - step(0, np.abs(w) - (t - .13) * .55))
            paint((30, 160, 240), arrow * .9)
            light((20, 130, 255), arrow * .9)
    inside = np.minimum(np.minimum(u, 1 - u), np.minimum(v, 1 - v))
    alpha = np.clip(inside / aa + 1.5, 0, 1)  # reaches a hair over the edge, so no gap shows
    small = lambda p: cv2.resize(p, None, fx=.25, fy=.25, interpolation=cv2.INTER_AREA)
    save("human_" + name, small(rgb), small(alpha))
    glow = small(glow)
    # lights: colours already multiplied with alpha, like the 1996 light pictures
    cv2.imwrite(str(OUT / ("human_" + name + "_lights.png")), np.dstack([glow, glow.max(axis=2)]).round().astype(np.uint8))


# ---- star map ----

# radius and middle of the turning surface: the old pictures are no true spheres, with these values all 64 agree best
GLOBES = {"earth": (28.5, 34.45), "desert": (28.9, 33.18), "rocky": (29., 32.12), "cratered": (29.3, 32.5), "ice": (27.6, 35.5),
          "liquid": (27.5, 35.13), "alien": (28.5, 34.45)}


def globe(name):
    """A map of the whole planet from the 64 pictures of its turn; the shader makes a round one of it again."""
    strip = cv2.imread(str(HD / ("starmap/planets/planet_%s_30x30.png" % name)))
    n = strip.shape[0]
    frames = np.stack([strip[:, k * n:(k + 1) * n] for k in range(64)]).astype(np.float32)
    # the light that is painted into the pictures is what stays the same in the whole turn
    light = cv2.GaussianBlur(frames.mean(axis=(0, 3)), (0, 0), 2)
    frames = np.clip(.82 * frames / np.maximum(light / light.max(), .2)[None, ..., None], 0, 255)
    w, h = 384, 192
    r, middle = GLOBES[name]
    lon, lat = np.meshgrid((np.arange(w) + .5) / w * 2 * np.pi, np.pi / 2 - (np.arange(h) + .5) / h * np.pi)
    total, weight = np.zeros((h, w, 3), np.float32), np.zeros((h, w, 1), np.float32)
    for k in range(64):
        a = (lon - k * 2 * np.pi / 64 + np.pi) % (2 * np.pi) - np.pi
        x, y = np.cos(lat) * np.sin(a), np.sin(lat)
        f = cv2.remap(frames[k], (middle + r * x).astype(np.float32), (n / 2 - .5 - r * y).astype(np.float32), cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE)
        m = (np.exp(-((a - .15) / .13) ** 2) * (np.abs(a) < 1) + 1e-6).astype(np.float32)[..., None]  # only from the bright middle
        total += f * m
        weight += m
    mean = total / weight
    a = np.hstack([mean[:, -32:], mean, mean[:, :32]])  # so that both ends fit together after enlarging
    return np.dstack([np.clip(a, 0, 255), np.full(a.shape[:2], 255.)]).round().astype(np.uint8)


def starmap():
    if not (OUT / "space.png").exists():  # half as big: it is only fog, the shader makes the stars
        a = cv2.imread(str(HD / "starmap/background.png"))
        a = cv2.resize(cv2.medianBlur(a, 5), None, fx=.5, fy=.5, interpolation=cv2.INTER_AREA)
        cv2.imwrite(str(OUT / "space.png"), a)
    names = [n for n in GLOBES if not (OUT / ("globe_%s.png" % n)).exists()]
    if names:
        enlarge({"globe_" + n: globe(n) for n in names})
        for n in names:
            f = str(OUT / ("globe_%s.png" % n))
            a = cv2.imread(f)[:, 64:-64]
            top = a[2:3].mean(axis=1, keepdims=True), a[-3:-2].mean(axis=1, keepdims=True)
            for k in range(24):  # one colour at each pole
                a[k] = a[k] * (k / 24) + top[0] * (1 - k / 24)
                a[-1 - k] = a[-1 - k] * (k / 24) + top[1] * (1 - k / 24)
            cv2.imwrite(f, a)


# ---- cars and lamps ----

def project(p):
    """Ground right/down in cells and height to 1996 dots."""
    p = np.asarray(p, float)
    return p[..., :1] * U - p[..., 1:2] * V - p[..., 2:3] * np.array([0, 27.])


def solid(canvas, faces, turn, centre, scale):
    """Paints convex solids: only the faces that look at the camera, brighter towards the sun at the upper left."""
    c, s = np.cos(turn), np.sin(turn)
    sun = np.array([-.35, .45, .82])
    for pts, color, shine in faces:
        p = np.array(pts, float)
        p = np.stack([p[:, 0] * c - p[:, 1] * s, p[:, 0] * s + p[:, 1] * c, p[:, 2]], axis=1)
        q = project(p) * scale + centre
        n = np.cross(p[1] - p[0], p[2] - p[0])
        n = n / (np.linalg.norm(n) + 1e-9)
        # the camera looks from the lower side of the picture: smaller x and smaller y are nearer
        if n @ np.array([-.55, -.55, .63]) <= 0:
            continue
        light = .42 + .62 * max(0, n @ (sun / np.linalg.norm(sun))) + shine * max(0, n[2]) ** 3
        rgb = np.clip(np.array(color[::-1], float) * light, 0, 255)
        cv2.fillPoly(canvas, [np.round(q * 16).astype(np.int32)], (*rgb, 255), cv2.LINE_AA, 4)


def box(x0, x1, w0, w1, z0, z1, top, color, shine=.1):
    """A box from x0 to x1 whose roof is shorter at both ends (top) and w1 instead of w0 wide."""
    a = [(x0, -w0, z0), (x1, -w0, z0), (x1, w0, z0), (x0, w0, z0)]
    b = [(x0 + top[0], -w1, z1), (x1 - top[1], -w1, z1), (x1 - top[1], w1, z1), (x0 + top[0], w1, z1)]
    faces = [([a[i], a[(i + 1) % 4], b[(i + 1) % 4], b[i]], color, shine) for i in range(4)]
    return faces + [(b, color, shine)]


def cars():
    size, up = 24, 16  # 1996 dots, painted dots per 1996 dot
    paints = [(226, 230, 236), (196, 52, 40), (44, 92, 176), (238, 178, 40)]
    for i, paint in enumerate(paints):
        sheet = []
        for k in range(32):
            c = np.zeros((size * up, size * up, 4), np.float32)
            at = np.array([size * up / 2, size * up * .6])
            t = k * 2 * np.pi / 32
            solid(c, box(-.19, .19, .075, .085, .025, .055, (0, 0), (34, 36, 42)), t, at, up)
            solid(c, box(-.21, .22, .092, .078, .05, .105, (.015, .05), paint, .25), t, at, up)
            solid(c, box(-.13, .10, .072, .052, .105, .165, (.05, .085), (38, 58, 78), .5), t, at, up)
            solid(c, box(-.085, .02, .054, .050, .160, .172, (.008, .01), paint, .25), t, at, up)
            sheet.append(cv2.resize(c, (size * 4, size * 4), interpolation=cv2.INTER_AREA))
        c = np.vstack([np.hstack(sheet[r * 8:r * 8 + 8]) for r in range(4)])
        a = c[..., 3:] / 255
        save("car%d" % i, c[..., :3] / np.maximum(a, .01), a[..., 0])


def lamp():
    up = 32
    c = np.zeros((36 * up, 20 * up, 4), np.float32)
    foot = np.array([10., 33.])
    line = lambda a, b, w, col: cv2.line(c, tuple(np.int32((foot + a) * up * 16)), tuple(np.int32((foot + b) * up * 16)), (*col, 255), int(w * up), cv2.LINE_AA, 4)
    cv2.ellipse(c, tuple(np.int32(foot * up)), (int(1.7 * up), int(.85 * up)), 0, 0, 360, (70, 66, 62, 255), -1, cv2.LINE_AA)
    line(np.array([0, 0]), np.array([0, -26.]), .95, (74, 70, 66))
    line(np.array([-.22, -1]), np.array([-.22, -26.]), .3, (150, 146, 140))
    line(np.array([0, -26.]), np.array([0, -28.5]), .7, (110, 106, 100))
    for s in (-1, 1):
        line(np.array([0, -27.5]), np.array([s * 4.2, -28.9]), .6, (96, 92, 88))
        cv2.ellipse(c, tuple(np.int32((foot + [s * 5.0, -28.7]) * up)), (int(2.1 * up), int(.8 * up)), 0, 0, 360, (120, 116, 110, 255), -1, cv2.LINE_AA)
        cv2.ellipse(c, tuple(np.int32((foot + [s * 5.0, -28.3]) * up)), (int(1.7 * up), int(.5 * up)), 0, 0, 360, (225, 240, 250, 255), -1, cv2.LINE_AA)
    c = cv2.resize(c, (20 * 8, 36 * 8), interpolation=cv2.INTER_AREA)
    a = c[..., 3:] / 255
    save("lamp", c[..., :3] / np.maximum(a, .01), a[..., 0])


def smoke():
    rnd = np.random.default_rng(3)
    n = 128
    for i in range(3):
        f = np.zeros((n, n), np.float32)
        for o, w in ((4, .5), (8, .28), (16, .15), (32, .07)):
            f += w * cv2.resize(rnd.random((o, o), np.float32), (n, n), interpolation=cv2.INTER_CUBIC)
        y, x = np.mgrid[:n, :n]
        r = np.hypot(x - n / 2 + .5, y - n / 2 + .5) / (n / 2)
        a = np.clip(1.25 - r * 1.25 - (1 - f) * .75, 0, 1) * np.clip((1 - r) * 5, 0, 1)
        a = np.clip(a * 1.9, 0, 1)
        dy = cv2.GaussianBlur(f, (0, 0), 3)
        shade = 215 + 170 * (np.roll(dy, -5, axis=0) - np.roll(dy, 5, axis=0))
        save("smoke%d" % i, np.repeat(np.clip(shade, 120, 255)[..., None], 3, axis=2), a)


def lights():
    """Round lamps instead of square dots; the colours are already multiplied with alpha."""
    for f in sorted(HD.glob("colony/*/*/*_lights.png")):
        to = OUT / (f.parent.name + "_" + f.name)
        if f.parents[1].name in ("buildings", "roads") and not to.exists():
            a = cv2.imread(str(f), -1).astype(np.float32)
            a = np.clip(cv2.GaussianBlur(a, (0, 0), .85) * 1.45, 0, 255)
            a[..., 3] = np.maximum(a[..., 3], a[..., :3].max(axis=2))
            cv2.imwrite(str(to), a.round().astype(np.uint8))


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    for f in sorted(glob.glob(str(HD / "colony/roads/human/road_*.png"))):
        if not f.endswith("_lights.png") and not (OUT / ("human_" + Path(f).name)).exists():
            road(Path(f).stem)
    if not (OUT / "smoke2.png").exists():
        cars()
        lamp()
        smoke()
    lights()
    starmap()
    pictures = sources()
    names = sorted(pictures)
    for i in range(0, len(names), 40):  # in parts, so that a stop loses little
        print(i, "of", len(names), flush=True)
        enlarge({n: pictures[n] for n in names[i:i + 40]})
    print(len(list(OUT.iterdir())), "pictures")

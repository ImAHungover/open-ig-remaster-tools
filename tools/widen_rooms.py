"""Join a 4:3 ship room and a wide picture of it so that the room keeps its exact 1996 place and size.

The game draws the middle of a wide picture over the 640x442 click areas, so the 4:3 room must fill that part
unchanged. Only the two sides come from the wide picture, enlarged and moved until they continue the room.

uv run --offline --with opencv-python-headless python3 tools/widen_rooms.py ROOM_DIR WIDE_DIR OUT_DIR name1 name2 ...
"""
import sys
from pathlib import Path

import cv2
import numpy as np

W, H = 2688, 1536
RW = round(640 * H / 442)  # width of the room inside the wide picture
X = (W - RW) // 2
FADE = 90


def place(room, wide):
    """Transform that puts the wide picture onto the room."""
    sift, grey = cv2.SIFT_create(6000), lambda p: cv2.createCLAHE(3, (8, 8)).apply(cv2.cvtColor(p, cv2.COLOR_BGR2GRAY))
    (ka, da), (kb, db) = (sift.detectAndCompute(grey(p), None) for p in (wide, room))
    good = [m for m, n in cv2.BFMatcher().knnMatch(da, db, k=2) if m.distance < .75 * n.distance]
    a, b = np.float32([ka[m.queryIdx].pt for m in good]), np.float32([kb[m.trainIdx].pt for m in good]) + (X, 0)
    t, ok = cv2.findHomography(a, b, cv2.RANSAC, 8)
    if t is None or ok.sum() < 40:
        raise SystemExit(f"the pictures do not match ({0 if ok is None else ok.sum()} common points)")
    return t, int(ok.sum())


def join(room, wide):
    room = cv2.resize(room, (RW, H), interpolation=cv2.INTER_AREA)
    t, points = place(room, wide)
    side = cv2.warpPerspective(wide, t, (W, H), flags=cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE)
    cover = cv2.warpPerspective(np.full(wide.shape[:2], 255, np.uint8), t, (W, H))
    base = side.copy()
    base[:, X:X + RW] = room
    # bend the sides a little so that lines meet at the joint, fading out towards the outer edge
    g = [cv2.cvtColor(p, cv2.COLOR_BGR2GRAY) for p in (base, side)]
    flow = cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_MEDIUM).calc(*g, None)
    x = np.arange(W)
    for edge, sign in ((X, 1), (X + RW - 1, -1)):
        depth = (x - edge) * sign  # how far inside the room
        d = cv2.GaussianBlur(np.median(flow[:, (depth > 8) & (depth < FADE)], axis=1), (1, 481), 80, borderType=cv2.BORDER_REPLICATE)[:, None]
        near = depth < FADE
        out = d * np.clip(1 + depth[near] / X, 0, 1)[None, :, None]
        u = np.clip(depth[near] / FADE, 0, 1)[None, :, None]
        flow[:, near] = out * (1 - u) + flow[:, near] * u
    gy, gx = np.mgrid[:H, :W].astype(np.float32)
    side = cv2.remap(side, gx + flow[..., 0], gy + flow[..., 1], cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE).astype(np.float32)
    # same light and colour on both sides of the joint
    low = lambda p: cv2.GaussianBlur(p.astype(np.float32), (0, 0), 30) + 4
    ratio = np.ones((H, W, 3), np.float32)
    ls, lr = low(side[:, X:X + RW]), low(room)
    ratio[:, :X + FADE] = (lr[:, 20] / ls[:, 20])[:, None]
    ratio[:, X + RW - FADE:] = (lr[:, -20] / ls[:, -20])[:, None]
    side = np.clip(side * np.clip(cv2.GaussianBlur(ratio, (0, 0), 12), .5, 2), 0, 255)
    a = np.zeros(W, np.float32)
    a[X:X + RW] = np.clip(np.minimum(np.arange(RW), np.arange(RW)[::-1]) / FADE, 0, 1)
    a = (a * a * (3 - 2 * a))[None, :, None]
    full = np.zeros((H, W, 3), np.float32)
    full[:, X:X + RW] = room
    return np.uint8(np.round(full * a + side * (1 - a))), points, float((cover[:, x < X] > 0).mean() + (cover[:, x >= X + RW] > 0).mean()) / 2, t


def main():
    rooms, wides, out = map(Path, sys.argv[1:4])
    out.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[4:]:
        room, wide = (cv2.imread(str(d / f"{name}.png")) for d in (rooms, wides))
        pic, points, cover, t = join(room, wide)
        mid = cv2.resize(room, (RW, H), interpolation=cv2.INTER_AREA)[:, FADE:-FADE]
        assert np.array_equal(pic[:, X + FADE:X + RW - FADE], mid)
        cv2.imwrite(str(out / f"{name}.png"), pic)
        print(f"{name}: {points} common points, sides filled {cover:.0%}, wide picture enlarged {np.sqrt(abs(np.linalg.det(t[:2, :2]))):.2f}x", flush=True)


if __name__ == "__main__":
    main()

"""Make the wide diplomacy_active.png: the wide diplomacy_normal.png, dimmed as in 1996, plus the projector beam.

The room itself is the same picture, so nothing jumps when the beam is switched on.
uv run --offline --with opencv-python-headless python3 tools/diplomacy_beam.py OLD_DIR WIDE_DIR OUT.png
"""
import sys

import cv2
import numpy as np

W, H, SIDE = 2688, 1536, 232
# The beam in the 640x442 room of 1996: top left, top right, bottom right, bottom left
BEAM = np.float32([[220, 0], [422, 0], [356, 346], [285, 346]])


def main(old_dir, wide_dir, out):
    old = [cv2.imread(f"{old_dir}/diplomacy_{n}.png") for n in ("normal", "active")]
    room = cv2.imread(f"{wide_dir}/diplomacy_normal.png")
    assert room is not None and room.shape[:2] == (H, W), "diplomacy_normal.png must be the wide picture"
    h, w = old[0].shape[:2]
    sx, sy = (W - 2 * SIDE) / 640, H / 442

    # How much darker each part of the 1996 room gets; under the beam it is guessed from the parts around it
    grey = [cv2.cvtColor(p, cv2.COLOR_BGR2GRAY).astype(np.float32) for p in old]
    clear = np.ones((h, w), np.uint8)
    cv2.fillPoly(clear, [np.int32(BEAM * (w / 640, h / 442))], 0)
    clear = cv2.erode(clear, np.ones((7, 7)))
    weight = clear * (grey[0] > 25).astype(np.float32)
    soft = [cv2.GaussianBlur(p * weight, (0, 0), 14) for p in grey]
    wide_soft = [cv2.GaussianBlur(p * weight, (0, 0), 60) for p in grey]
    dim = np.clip((soft[1] + .2 * wide_soft[1] + .05) / (soft[0] + .2 * wide_soft[0] + .05), .35, 1)
    dim = cv2.resize(dim, (W - 2 * SIDE, H), interpolation=cv2.INTER_CUBIC)
    dim = cv2.copyMakeBorder(dim, 0, 0, SIDE, SIDE, cv2.BORDER_REPLICATE)
    lamps = cv2.cvtColor(room, cv2.COLOR_BGR2HSV)  # the light strips stay fully lit
    lamp = cv2.GaussianBlur(((lamps[..., 2] > 170) & (lamps[..., 1] > 60) & (lamps[..., 0] > 80)).astype(np.float32), (0, 0), 3)
    dim = dim + (1 - dim) * lamp
    pic = room * dim[..., None]

    # The beam: see-through, a little brighter at its edges and fading out inside the projector
    poly = BEAM * (sx, sy) + (SIDE, 0)
    mask = np.zeros((H, W), np.uint8)
    cv2.fillPoly(mask, [np.int32(poly)], 255)
    cx, cy = poly[2:, 0].mean(), poly[2, 1]
    cv2.ellipse(mask, (int(cx), int(cy)), (int((poly[2, 0] - poly[3, 0]) / 2), 20), 0, 0, 360, 255, -1)
    inside = cv2.distanceTransform(mask, cv2.DIST_L2, 5)
    mask = cv2.GaussianBlur(mask, (0, 0), 1.5).astype(np.float32) / 255
    y = np.arange(H, dtype=np.float32)[:, None] / cy
    alpha = mask * (.40 + .14 * np.exp(-inside / 14)) * np.clip((1.05 - y) / .10, 0, 1)
    pic = pic * (1 - alpha[..., None]) + np.float32([150, 142, 52]) * alpha[..., None]
    cv2.imwrite(out, np.uint8(np.clip(pic + .5, 0, 255)))


if __name__ == "__main__":
    main(*sys.argv[1:])

#!/bin/sh
# Rules, clicks, 14 pictures, speed and memory of the colony test, in about a minute.
# Results: colony-test/shots/sheet0.jpg (day), sheet1.jpg (night, rain, close), close.jpg (100 % cut-outs), battle.jpg
here=$(cd "$(dirname "$0")" && pwd)
cd "$here/../../../../colony-test" || exit 1
open=$(sh "$here/window.sh" list)
[ -n "$open" ] && printf 'NOTE: these windows share the graphics chip, so the speeds below are too low:\n%s\n' "$open"
sh ../open-ig/gradlew -p . selfCheck -q || exit 1
rm -f shots/shot_*.png # else a failed start leaves old pictures that look like new ones
sh ../open-ig/gradlew -p . run -q --args="shots" 2>&1 | grep -E "rror|Exception|at |pixels|frames|clicks|Java memory|phys_foot" | head -50
[ -f shots/shot_14.png ] || { echo "FAILED: not all 14 pictures were made"; exit 1; }
uv run --offline --with opencv-python-headless python3 -c "
import cv2,numpy as np
a=[cv2.imread(f'shots/shot_{i}.png') for i in range(1,15)]
o=[cv2.resize(i,(1280,720),interpolation=cv2.INTER_AREA) for i in a]
for k in (0,4): cv2.imwrite(f'shots/sheet{k//4}.jpg',np.vstack([np.hstack(o[i:i+2]) for i in (k,k+2)]),[1,90])
cv2.imwrite('shots/battle.jpg',np.vstack([np.hstack(o[i:i+2]) for i in (8,10,12)]),[1,92])
cv2.imwrite('shots/close.jpg',np.vstack([np.hstack([a[0][850:1390,700:1660],a[7][300:840,900:1860]]),np.hstack([a[6][300:840,0:960],a[4][700:1240,1500:2460]])]),[1,92])"

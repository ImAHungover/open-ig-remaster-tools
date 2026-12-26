#!/bin/sh
# Rules, clicks, pictures, speed and memory of the colony test: the showcase city, then 7 planets of the newest
# saved game, then 4 battles on its planets, then the star map. About two minutes. The runs come one after the other, because they measure speed.
# "check.sh rules", "check.sh city", "check.sh planets", "check.sh battles" or "check.sh map" does one of them only.
# Results in colony-test/shots/: sheet0.jpg (day), sheet1.jpg (night, rain, close), close.jpg (100 % cut-outs),
# battle.jpg, planets0.jpg and planets1.jpg (day and night), planet_list.png, building.jpg (build_1.png to build_6.png),
# war.jpg (battles on planets, war_*.png), map.jpg (star map, map_*.png)
here=$(cd "$(dirname "$0")" && pwd)
cd "$here/../../../../colony-test" || exit 1
open=$(sh "$here/window.sh" list)
[ -n "$open" ] && printf 'NOTE: these windows share the graphics chip, so the speeds below are too low:\n%s\n' "$open"
case "$1" in ''|rules) sh ../open-ig/gradlew -p . selfCheck -q || exit 1 ;; esac
[ "$1" = rules ] && exit
part() { [ -z "$1" ] || [ "$1" = "$2" ]; }
caffeinate -u -t 3 # a sleeping screen means no window at all
run() {
  caffeinate -d sh ../open-ig/gradlew -p . run -q --args="$1" 2>&1 | grep -E "rror|Exception|at |opened|atlas|put down|room|pixels|frames|clicks|longest|sounds|OK|map[,:]|yours|left|beaten|Java memory|phys_foot" | head -60
}
# old pictures go first, else a failed start leaves some that look like new ones
if part "$1" city; then
  rm -f shots/shot_*.png
  run shots
  [ -f shots/shot_14.png ] || { echo "FAILED: not all 14 pictures were made"; exit 1; }
fi
if part "$1" planets; then
  rm -f shots/planet_*.png shots/build_*.png
  run "shots planets"
  [ -f shots/planet_3_night.png ] || { echo "FAILED: fewer than 3 planets"; exit 1; }
  [ -f shots/build_6.png ] || { echo "FAILED: building"; exit 1; }
fi
if part "$1" battles; then
  rm -f shots/war_*.png
  run "shots battles"
  [ -f shots/war_4_c.png ] || { echo "FAILED: battles on planets"; exit 1; }
fi
if part "$1" map; then
  rm -f shots/map_*.png
  run "shots map"
  [ -f shots/map_lost.png ] || { echo "FAILED: star map"; exit 1; }
fi
uv run --offline --with opencv-python-headless python3 -c "
import cv2,glob,numpy as np
small=lambda i:cv2.resize(i,(1280,720),interpolation=cv2.INTER_AREA)
def save(name,rows): cv2.imwrite(f'shots/{name}.jpg',np.vstack([np.hstack(r) for r in rows]),[1,91])
if '$1' in ('','city'):
    a=[cv2.imread(f'shots/shot_{i}.png') for i in range(1,15)]
    o=[small(i) for i in a]
    for k in (0,4): save(f'sheet{k//4}',[o[i:i+2] for i in (k,k+2)])
    save('battle',[o[i:i+2] for i in (8,10,12)])
    save('close',[[a[0][850:1390,700:1660],a[7][300:840,900:1860]],[a[6][300:840,0:960],a[4][700:1240,1500:2460]]])
if '$1' in ('','planets'):
    n=len(glob.glob('shots/planet_*_night.png'))
    p=[[small(cv2.imread(f'shots/planet_{i}_{k}.png')) for k in ('day','night')] for i in range(1,n+1)]
    for k in range(0,n,4): save(f'planets{k//4}',p[k:k+4])
    b=[small(cv2.imread(f'shots/build_{i}.png')) for i in range(1,7)]
    save('building',[b[i:i+2] for i in (0,2,4)])
if '$1' in ('','battles'):
    w=[small(cv2.imread(f'shots/war_{i}.png')) for i in ('1_a','2_a','3_b','4_b','1_guns','2_guns')]
    save('war',[w[i:i+2] for i in (0,2,4)])
if '$1' in ('','map'):
    m=[small(cv2.imread(f'shots/map_{i}.png')) for i in ('all','home','planet','fleet','list','lost')]
    save('map',[m[i:i+2] for i in (0,2,4)])"

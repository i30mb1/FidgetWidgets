#!/bin/sh
# the whole export: scenery, sprites, gifts (keys in $1, default all), stills; then matting, meta and checks
cd "$(dirname "$0")/.."
KEYS=${1:-closed,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31}
F='X4000\|holly\|export [0-9]\|digits \|gift '
python tools/run.py "job=export&ss=2" --timeout 600 2>&1 | grep -v "$F"
python tools/run.py "job=sprites&ss=2" --timeout 600 2>&1 | grep -v "$F"
rm -f raw/g/meta_*.json
python tools/run.py "job=gifts&ss=2&keys=$KEYS" --timeout 900 2>&1 | grep -v "$F"
python tools/run.py "job=shots&ss=2" --timeout 300 2>&1 | grep -v "$F"
python tools/matte.py --ss 2 && python tools/sprites.py --ss 2 && python tools/verify.py --ss 2

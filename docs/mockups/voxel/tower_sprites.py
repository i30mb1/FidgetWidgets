"""Sprites of the "Tower" widget: a slab of every width 1..14 in three tones, and a small cube for the egg.
python tower_sprites.py <assets dir>  ->  slab_<tone>_<w>.webp, cube_<tone>.webp, meta.json (sizes in drawing units, 2 px each)."""
import sys, os, json, math
from PIL import Image
import voxel2 as v

N, ANGLE, SIZE, K, GROUND = 16, 35, 520, 17.0, 0.6      # K: pixels per voxel
PX = 2.0                                                 # pixels per drawing unit
TONES = {'light': '#ecebe6', 'mid': '#a9a8a6', 'red': '#ff3b41'}
FULL = 14

def proj(x, y, z):
    th = math.radians(ANGLE); ct, st = math.cos(th), math.sin(th); ce, se = math.cos(v.E), math.sin(v.E)
    x -= N / 2; y -= N / 2
    return SIZE / 2 + (x * ct - y * st) * K, SIZE * GROUND + (x * st + y * ct) * K * se - z * K * ce

def slab(w, col):
    m = v.Model(N); m.box(0, 1, 0, w - 1, FULL, 1, col)
    return v.cubes_lit(m, ANGLE, SIZE, K, ground=GROUND, bare=True)

def main(out):
    os.makedirs(out, exist_ok=True)
    box = slab(FULL, TONES['light']).getbbox()
    box = (box[0] - 2, box[1] - 2, box[2] + 2, box[3] + 2)
    for tone, col in TONES.items():
        for w in range(1, FULL + 1):
            slab(w, col).crop(box).save(f'{out}/slab_{tone}_{w}.webp', quality=92, method=6)
    cubes = {}
    for tone, col in TONES.items():
        m = v.Model(N); m.box(6, 6, 0, 9, 9, 3, col)
        im = v.cubes_lit(m, ANGLE, SIZE, K, ground=GROUND, bare=True)
        im = im.crop(im.getbbox()); im.save(f'{out}/cube_{tone}.webp', quality=92, method=6)
        cubes = {'w': im.width / PX, 'h': im.height / PX}
    o = proj(0, 0, 0); ax = proj(1, 0, 0); up = proj(0, 0, 2)
    top = proj(FULL / 2, (1 + FULL + 1) / 2, 2)          # the middle of a full slab's top face
    meta = {
        'w': (box[2] - box[0]) / PX, 'h': (box[3] - box[1]) / PX,
        'stepX': (ax[0] - o[0]) / PX, 'stepY': (ax[1] - o[1]) / PX,      # one voxel along the slab's way, on the screen
        'rise': (o[1] - up[1]) / PX,                                      # one floor up
        'topX': (top[0] - box[0]) / PX, 'topY': (top[1] - box[1]) / PX,   # that middle, inside the sprite
        'full': FULL, 'cube': cubes,
    }
    json.dump(meta, open(f'{out}/meta.json', 'w'), indent=1)
    print(meta)

if __name__ == '__main__':
    main(sys.argv[1])

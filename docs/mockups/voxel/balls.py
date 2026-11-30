"""Voxel balls that turn by themselves: the magic 8-ball and the snow globe (atlas board 24).

python balls.py <outdir>      36 frames of each, a full turn, as sheets eight_<state>.png / globe.png
"""
import math
import os
import sys

import numpy as np
from PIL import Image

import voxel2 as V

N = 32


def eight(window='eight'):
    """A black ball on a little wooden stand; on one side a white disc with an 8, or the blue answer window."""
    m = V.Model(N)
    cx, cy, cz, r = 16, 16, 17, 12.5
    m.ellipsoid(cx, cy, cz, r, r, r, '#262632', p=2.0)
    # a faint checker of two blacks, so the cubes read
    m.paint(lambda x, y, z: (x + y + z) % 2 == 0, '#2e2e3c')
    # the stand: a ring of wood under the ball
    g = np.indices((N, N, N)).astype(np.float32) + 0.5
    ring = (np.hypot(g[0] - cx, g[1] - cy) < 8.5) & (np.hypot(g[0] - cx, g[1] - cy) > 5.0) & (g[2] < 5.5) & (g[2] > 2)
    base = (np.hypot(g[0] - cx, g[1] - cy) < 9.5) & (g[2] < 2.5)
    m.a |= ring | base
    m.c[ring] = V.rgb('#8a5a32')
    m.c[base] = V.rgb('#6e4426')
    # the window faces -y (towards the camera at angle 0)
    d = np.stack([g[0] - cx, g[1] - cy, g[2] - cz], axis=-1)
    dist = np.linalg.norm(d, axis=-1) + 1e-6
    front = (-d[..., 1] / dist) > math.cos(math.radians(34))
    surface = m.a & (dist > r - 2.2) & (dist < r + 1)
    win = front & surface
    if window == 'eight':
        m.c[win] = V.rgb('#f2f0ea')
        # the 8: two rings on the window, in the x-z plane
        for (zc, rr) in ((cz + 2.6, 2.2), (cz - 2.4, 2.6)):
            ringm = win & (np.abs(np.hypot(g[0] - cx, g[2] - zc) - rr) < 0.75)
            m.c[ringm] = V.rgb('#1d1d26')
    else:
        m.c[win] = V.rgb('#14205a')
        tri = win & (g[2] < cz + 3.5) & (g[2] > cz - 4.5) & (np.abs(g[0] - cx) < (g[2] - (cz - 4.5)) * 0.62)
        m.c[tri] = V.rgb('#2d4bc8')
    return m


def globe():
    """A snow globe: a wooden base, a snowy ground, a little house with a red roof and lit window, a fir tree, a snowman; the glass is drawn over it later."""
    m = V.Model(N)
    cx, cy = 16, 16
    g = np.indices((N, N, N)).astype(np.float32) + 0.5
    rr = np.hypot(g[0] - cx, g[1] - cy)
    base = (rr < 11.5) & (g[2] < 4.5)
    m.a |= base
    m.c[base] = V.rgb('#7a4a28')
    m.paint(lambda x, y, z: (z == 4) & (np.hypot(x + 0.5 - cx, y + 0.5 - cy) > 10.2), '#c9a24a')   # a gold band
    snow = (rr < 10.5) & (g[2] >= 4.5) & (g[2] < 6.5 + 1.2 * np.cos(rr / 10.5 * 1.57))
    m.a |= snow
    m.c[snow] = V.rgb('#eef3f8')
    # the house
    m.box(10, 15, 6, 16, 20, 11, '#c88050')
    for i in range(4):
        m.box(9 + i, 14, 12 + i, 17 - i, 21, 12 + i, '#b8352a')
    m.box(12, 14, 7, 13, 14, 9, '#ffd36a')        # the lit window
    m.box(15, 14, 6, 15, 14, 9, '#5a3a20')        # the door
    m.box(15, 18, 13, 15, 18, 16, '#6a6a72')      # the chimney
    m.box(10, 15, 11, 16, 20, 11, '#f4f8fb')      # snow on the eaves
    # the fir tree
    for k, (z0, rad) in enumerate(((7, 4.2), (11, 3.3), (15, 2.4), (18, 1.4))):
        t = (np.hypot(g[0] - 21, g[1] - 11) < rad) & (g[2] >= z0) & (g[2] < z0 + 3.2)
        m.a |= t
        m.c[t] = V.rgb('#2e7a4a' if k % 2 == 0 else '#3b8f56')
        tip = t & (g[2] >= z0 + 2.2) & (np.hypot(g[0] - 21, g[1] - 11) > rad - 1.1)
        m.c[tip] = V.rgb('#eef3f8')
    m.box(21, 11, 6, 21, 11, 7, '#5a3a20')
    m.put(21, 11, 21, '#ffd34d')
    # a snowman
    m.ellipsoid(20.5, 20.5, 8, 2.2, 2.2, 2.2, '#f7f9fb', p=2.2)
    m.ellipsoid(20.5, 20.5, 11.2, 1.6, 1.6, 1.6, '#f7f9fb', p=2.2)
    m.put(20, 19, 11, '#ff8a1e')
    return m


def sheet(frames, path):
    w = frames[0].width
    out = Image.new('RGBA', (w * 6, w * 6), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        out.paste(f, ((i % 6) * w, (i // 6) * w))
    out.save(path)


def main():
    outdir = sys.argv[1]
    os.makedirs(outdir, exist_ok=True)
    size = 260
    only = sys.argv[2] if len(sys.argv) > 2 else None
    for name, model, ground, scale in (('eight_eight', eight('eight'), 0.84, size / 40), ('eight_answer', eight('answer'), 0.84, size / 40), ('globe', globe(), 0.74, size / 50)):
        if only and name != only:
            continue
        frames = []
        for i in range(36):
            im = V.cubes_lit(model, i * 10, size, scale, ground=ground, bg=(16, 16, 20))
            frames.append(im)
            print(name, i, flush=True)
        sheet(frames, os.path.join(outdir, name + '.png'))


if __name__ == '__main__':
    main()

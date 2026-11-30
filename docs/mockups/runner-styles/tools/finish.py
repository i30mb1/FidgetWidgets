"""Turns what the page saved (export_<s>/*.png + raw/raw.json) into the contract set: trims glow halos, makes the
bottom row of the bird its lowest solid point, cuts face_ouch.png out of raw/torso_ouch.png, draws runner_shadow.png,
writes meta.json.

  python tools/finish.py a      python tools/finish.py b
Always run it on a FRESH page export (it trims sprites in place)."""
import glob, json, os, sys
from PIL import Image, ImageChops, ImageDraw, ImageFilter
import numpy as np

s = sys.argv[1]
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'export_' + s)
STYLE = {
    'a': dict(ink='#F3F0E9', dim='#9A9891', accent='#FF3B41', score='right', shadow=((0, 0, 0), 150)),
    'b': dict(ink='#FFFFFF', dim='#E4D6FF', accent='#FFD24A', score='right', shadow=((34, 12, 70), 120)),
}[s]
raw = json.load(open(os.path.join(OUT, 'raw', 'raw.json')))
P = lambda n: os.path.join(OUT, n + '.png')
im = lambda n: Image.open(P(n)).convert('RGBA')


def trim(n, thr, bottom_thr=None):
    """crop sprite n to the pixels with alpha >= thr (bottom edge: bottom_thr), shifting its points."""
    i = im(n); a = np.asarray(i.getchannel('A'))
    ys, xs = np.where(a >= thr)
    x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
    if bottom_thr:
        y1 = np.where(a >= bottom_thr)[0].max()
    i = i.crop((x0, y0, x1 + 1, y1 + 1))
    if bottom_thr:                                  # fade what is left of the halo just above the cut
        px = np.asarray(i).copy(); h = px.shape[0]; F = 10
        for k in range(F):
            row = px[h - 1 - k]; halo = row[:, 3] < 128
            row[halo, 3] = (row[halo, 3] * (k / F)).astype(np.uint8)
        i = Image.fromarray(px, 'RGBA')
    px = np.asarray(i).copy().astype(np.float32); hh, ww = px.shape[:2]; F = 14      # feather the halo at the crop edges: no box
    ramp = np.ones((hh, ww), np.float32)
    for k in range(min(F, ww // 2)):
        ramp[:, k] = np.minimum(ramp[:, k], k / F); ramp[:, ww - 1 - k] = np.minimum(ramp[:, ww - 1 - k], k / F)
    for k in range(min(F, hh // 2)):
        ramp[k, :] = np.minimum(ramp[k, :], k / F)
        if not bottom_thr:
            ramp[hh - 1 - k, :] = np.minimum(ramp[hh - 1 - k, :], k / F)
    halo = px[:, :, 3] < 96
    px[:, :, 3] = np.where(halo, px[:, :, 3] * ramp, px[:, :, 3])
    i = Image.fromarray(px.astype(np.uint8), 'RGBA')
    i.save(P(n))
    r = raw[n]; r['rect'] = {'x': r['rect']['x'] + int(x0), 'y': r['rect']['y'] + int(y0), 'w': i.width, 'h': i.height}
    r['pts'] = {k: [v[0] - int(x0), v[1] - int(y0)] for k, v in r['pts'].items()}


for n in ('plane', 'scrap', 'star', 'dust', 'ob_small', 'ob_tall', 'ob_wide', 'cloud_a', 'cloud_b', 'bird_wing'):
    trim(n, 10)
trim('bird_body', 10, bottom_thr=128)

# face_ouch: where the crashed torso differs from the normal one
t, o = im('torso'), Image.open(os.path.join(OUT, 'raw', 'torso_ouch.png')).convert('RGBA')
d = np.asarray(ImageChops.difference(t, o)).max(axis=2)
ys, xs = np.where(d > 10)
x0, x1, y0, y1 = max(0, xs.min() - 2), min(t.width - 1, xs.max() + 2), max(0, ys.min() - 2), min(t.height - 1, ys.max() + 2)
face = o.crop((x0, y0, x1 + 1, y1 + 1)); face.save(P('face_ouch'))

# runner_shadow: a soft ellipse
col, alpha = STYLE['shadow']
sh = Image.new('L', (150, 26), 0); ImageDraw.Draw(sh).ellipse([22, 7, 128, 19], fill=alpha); sh = sh.filter(ImageFilter.GaussianBlur(5))
shadow = Image.new('RGBA', sh.size, col + (0,)); shadow.putalpha(sh); shadow.save(P('runner_shadow'))

R = lambda n: raw[n]['rect']
pt = lambda n, k: raw[n]['pts'][k]
size = lambda n: {'w': R(n)['w'], 'h': R(n)['h']}
T = raw['torso']['pts']
limb = lambda n: {**size(n), 'px': pt(n, 'pivot')[0], 'py': pt(n, 'pivot')[1], 'ax': T[n][0], 'ay': T[n][1]}
ob = lambda n: {**size(n), 'bx': pt(n, 'base')[0], 'by': pt(n, 'base')[1]}
meta = {
    'frame': 1560, 'groundY': 618,
    'ink': STYLE['ink'], 'dim': STYLE['dim'], 'accent': STYLE['accent'], 'score': STYLE['score'],
    'strips': {n: {'y': R(n)['y'], 'h': R(n)['h']} for n in ('far', 'mid', 'ground', 'front')},
    'clouds': {n: size(n) for n in ('cloud_a', 'cloud_b')},
    'puppet': {
        'torso': {**size('torso'), 'feetX': T['feet'][0], 'feetY': T['feet'][1]},
        'arm_back': limb('arm_back'), 'arm_front': limb('arm_front'), 'leg_back': limb('leg_back'), 'leg_front': limb('leg_front'),
        'face_ouch': {'w': face.width, 'h': face.height, 'ax': int(x0), 'ay': int(y0)},
        'shadow': {'w': shadow.width, 'h': shadow.height},
    },
    'obstacles': {
        'ob_small': ob('ob_small'), 'ob_tall': ob('ob_tall'), 'ob_wide': ob('ob_wide'),
        'bird_body': {**size('bird_body'), 'cx': pt('bird_body', 'centre')[0], 'cy': pt('bird_body', 'centre')[1]},
        'bird_wing': {**size('bird_wing'), 'px': pt('bird_wing', 'pivot')[0], 'py': pt('bird_wing', 'pivot')[1], 'ax': pt('bird_body', 'wing')[0], 'ay': pt('bird_body', 'wing')[1]},
    },
    'plane': size('plane'), 'dust': size('dust'), 'star': size('star'), 'scrap': size('scrap'),
}
json.dump(meta, open(os.path.join(OUT, 'meta.json'), 'w'), indent=1)
for n in ['sky', 'far', 'mid', 'ground', 'front']:
    assert im(n).width == 1560, n
for n in ['sky', 'far', 'mid', 'ground', 'front']:               # seam: first column against last column
    a = np.asarray(im(n)).astype(int); print('seam', n, 'mean abs diff col0/col-1:', round(float(np.abs(a[:, 0] - a[:, -1]).mean()), 2), ' col0/col1:', round(float(np.abs(a[:, 0] - a[:, 1]).mean()), 2))
print('bird low point (after trim) at', pt('bird_body', 'low'), 'sprite h', R('bird_body')['h'])
print(json.dumps(meta))

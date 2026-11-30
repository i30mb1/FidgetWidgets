"""Turn the raw crops (raw/sp, raw/g: written by ?job=sprites and ?job=gifts) into the widget sprites and meta.json.

  python tools/sprites.py [--ss N]

Every sprite is rendered alone over flat black and flat white (alpha = 1 - (W - B) / (W0 - B0), colour = B / alpha: no
halo); door, digits: also the scene without (S) and with (C) it, and the darkening C / S beside the sprite is baked in
as its small shadow. Digits of one family share one rect size; a slot is that rect moved to the slot's centre.
"""
import glob, json, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT = os.path.join(ROOT, 'raw'), os.path.join(ROOT, 'export')
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 1
EPS = 0.03


def load(path, ss=SS):
    a = np.asarray(Image.open(path).convert('RGB'), dtype=np.float32) / 255.0
    if ss > 1:
        h, w, _ = a.shape
        a = a[:h // ss * ss, :w // ss * ss].reshape(h // ss, ss, w // ss, ss, 3).mean(axis=(1, 3))
    return a


def save_rgba(rgb, alpha, path):
    px = np.dstack([np.clip(np.rint(rgb * 255), 0, 255), np.clip(np.rint(alpha * 255), 0, 255)]).astype(np.uint8)
    Image.fromarray(px, 'RGBA').save(path, optimize=True)


def bbox(mask, pad=1):
    ys, xs = np.where(mask)
    if len(xs) == 0:
        return None
    h, w = mask.shape
    return int(max(0, xs.min() - pad)), int(max(0, ys.min() - pad)), int(min(w, xs.max() + 1 + pad)), int(min(h, ys.max() + 1 + pad))


def dilate(m, n=1):
    for _ in range(n):
        p = np.pad(m, 1)
        m = p[1:-1, 1:-1] | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
    return m


B0, W0 = load(os.path.join(RAW, 'B0.png')), load(os.path.join(RAW, 'W0.png'))


def matte(base, r):
    """(rgb, alpha) of the thing alone, from base_B.png / base_W.png (crop r of the frame)."""
    B, W = load(base + '_B.png'), load(base + '_W.png')
    h, w = B.shape[:2]
    b0, w0 = B0[r['y']:r['y'] + h, r['x']:r['x'] + w], W0[r['y']:r['y'] + h, r['x']:r['x'] + w]
    span = np.maximum(w0 - b0, 0.05)
    A = np.clip(1.0 - ((W - B) / span).mean(axis=2), 0.0, 1.0)
    A[A < 0.012] = 0.0
    A[A > 0.988] = 1.0
    rgb = np.where(A[..., None] > 0, np.clip((B - b0 * (1 - A[..., None])) / np.maximum(A[..., None], 1e-4), 0, 1), 0.0)
    return rgb, A


def shadow(base, A, gain=1.25):
    """(rgb, alpha) of the darkening the thing adds to the scene beside itself: C / S where it does not cover."""
    S, Cc = load(base + '_S.png'), load(base + '_C.png')
    drop = np.clip((S - Cc) / (S + EPS), 0, 1).max(axis=2)
    drop[(S - Cc).max(axis=2) < 2.0 / 255] = 0
    sa = np.clip(drop * gain, 0, 1)
    sc = np.where(sa[..., None] > 0, np.clip((Cc - S * (1 - sa[..., None])) / np.maximum(sa[..., None], 1e-4), 0, 1), 0.0)
    if A is not None:      # under and right at the thing nothing is known: grow the known shadow inward a few pixels
        known = ~dilate(A > 0, 2)
        sa = np.where(known, sa, 0.0); sc = np.where(known[..., None], sc, 0.0)
        for _ in range(6):
            pk = np.pad(known, 1); pa = np.pad(sa, 1); pc = np.pad(sc, ((1, 1), (1, 1), (0, 0)))
            n = np.zeros_like(sa); sum_a = np.zeros_like(sa); sum_c = np.zeros_like(sc)
            for dy, dx in ((0, 1), (2, 1), (1, 0), (1, 2)):
                k = pk[dy:dy + sa.shape[0], dx:dx + sa.shape[1]]
                n += k; sum_a += pa[dy:dy + sa.shape[0], dx:dx + sa.shape[1]] * k; sum_c += pc[dy:dy + sa.shape[0], dx:dx + sa.shape[1]] * k[..., None]
            new = (~known) & (n > 0)
            sa = np.where(new, sum_a / np.maximum(n, 1), sa); sc = np.where(new[..., None], sum_c / np.maximum(n, 1)[..., None], sc)
            known = known | new
    return sc, sa


def over(rgb, A, sc, sa):
    a = A + sa * (1 - A)
    c = (rgb * A[..., None] + sc * (sa * (1 - A))[..., None]) / np.maximum(a, 1e-4)[..., None]
    return np.where(a[..., None] > 0, c, 0.0), a


M = json.load(open(os.path.join(RAW, 'sp', 'meta.json'), encoding='utf-8'))
crops = M['crops']
meta = dict(frame=M['frame'], pitch=M['pitch'], ground='ground.png')
rect = lambda x0, y0, x1, y1: dict(x=int(x0), y=int(y0), w=int(x1 - x0), h=int(y1 - y0))


def sprite(name, with_shadow=True, thresh=0.02):
    r = crops[name]
    rgb, A = matte(os.path.join(RAW, 'sp', name), r)
    if with_shadow:
        sc, sa = shadow(os.path.join(RAW, 'sp', name), A)
        rgb, A = over(rgb, A, sc, sa)
    return rgb, A, r


# ---- the door -------------------------------------------------------------------------------------------------------
for name in ('door_shut', 'door_open'):
    rgb, A, r = sprite(name)
    x0, y0, x1, y1 = bbox(A > 0.02)
    save_rgba(rgb[y0:y1, x0:x1], A[y0:y1, x0:x1], os.path.join(OUT, name + '.png'))
    meta[name] = dict(file=name + '.png', **rect(r['x'] + x0, r['y'] + y0, r['x'] + x1, r['y'] + y1))
ht, hb = M['doorHinge']['top'], M['doorHinge']['bottom']
meta['doorHinge'] = dict(x=round((ht[0] + hb[0]) / 2, 1), top=ht, bottom=hb, leaf=M['doorLeaf'],
                         note='the leaf turns about the (almost vertical) line top-bottom; leaf = the shut leaf rect; door_open.png is the leaf swung 150 deg outward to the left, with its shadow on the wall')

# ---- digits: one rect size per family ---------------------------------------------------------------------------------
def family(kind, ref):
    items, ub = [], None
    for d in range(10):
        rgb, A, r = sprite(f'{kind}_{d}')
        b = bbox(A > 0.02)
        fb = (r['x'] + b[0], r['y'] + b[1], r['x'] + b[2], r['y'] + b[3])
        ub = fb if ub is None else (min(ub[0], fb[0]), min(ub[1], fb[1]), max(ub[2], fb[2]), max(ub[3], fb[3]))
        items.append((rgb, A, r))
    w, h = ub[2] - ub[0], ub[3] - ub[1]
    for d, (rgb, A, r) in enumerate(items):
        canvas_rgb, canvas_a = np.zeros((h, w, 3), np.float32), np.zeros((h, w), np.float32)
        sx0, sy0 = max(ub[0], r['x']), max(ub[1], r['y']); sx1, sy1 = min(ub[2], r['x'] + A.shape[1]), min(ub[3], r['y'] + A.shape[0])
        canvas_rgb[sy0 - ub[1]:sy1 - ub[1], sx0 - ub[0]:sx1 - ub[0]] = rgb[sy0 - r['y']:sy1 - r['y'], sx0 - r['x']:sx1 - r['x']]
        canvas_a[sy0 - ub[1]:sy1 - ub[1], sx0 - ub[0]:sx1 - ub[0]] = A[sy0 - r['y']:sy1 - r['y'], sx0 - r['x']:sx1 - r['x']]
        save_rgba(canvas_rgb, canvas_a, os.path.join(OUT, f'{kind}_{d}.png'))
    off = (ub[0] - ref[0], ub[1] - ref[1])          # rect origin relative to the slot centre
    slot = lambda c: dict(x=int(round(c[0] + off[0])), y=int(round(c[1] + off[1])), w=int(w), h=int(h))
    return slot


slot = family('day', M['dayRef'])
meta['daySlots'] = [slot(c) for c in M['daySlots']['3']]
meta['daySlots2'] = [slot(c) for c in M['daySlots']['2']]
meta['daySlots1'] = [slot(c) for c in M['daySlots']['1']]
meta['dayAlign'] = 'centred: 3 digits -> daySlots (hundreds, tens, ones); 2 digits -> daySlots2 (tens, ones); 1 digit -> daySlots1'
meta['dayTiltDeg'] = {k: [round(-v * 57.2958, 2) for v in t] for k, t in M['dayTilt'].items()}
meta['dayTiltNote'] = 'optional: turn each day digit about its slot centre by this many degrees clockwise (the stills do); the sprites are upright'
slot = family('flip', M['flipRef'])
meta['flipSlots'] = [slot(c) for c in M['flipSlots']]
slot = family('num', M['numRef'])
meta['numSlots'] = [slot(c) for c in M['numSlots']]
meta['numSlot1'] = [slot(c) for c in M['numSlot1']][0]
meta['numNote'] = 'days 1-9: one digit in numSlot1; days 10-31: two digits in numSlots; hide the number when the door is open'

# ---- the gift spot ----------------------------------------------------------------------------------------------------
meta['gift'] = M['gift']
meta['giftHinge'] = M['giftHinge']
sc, sa = shadow(os.path.join(RAW, 'sp', 'gift_shadow'), None, gain=1.15)
r = crops['gift_shadow']
sa_img = Image.fromarray(np.uint8(np.clip(sa, 0, 1) * 255)).filter(ImageFilter.GaussianBlur(1.2))
sa = np.asarray(sa_img, dtype=np.float32) / 255
b = bbox(sa > 0.015)
save_rgba(sc[b[1]:b[3], b[0]:b[2]], sa[b[1]:b[3], b[0]:b[2]], os.path.join(OUT, 'gift_shadow.png'))
meta['giftShadow'] = dict(file='gift_shadow.png', **rect(r['x'] + b[0], r['y'] + b[1], r['x'] + b[2], r['y'] + b[3]))

# ---- life: flakes, smoke, glows -----------------------------------------------------------------------------------------
life = {}
for name in ('flake_1', 'flake_2', 'flake_3', 'smoke_1', 'smoke_2', 'smoke_3'):
    rgb, A, r = sprite(name, with_shadow=False)
    x0, y0, x1, y1 = bbox(A > 0.02)
    save_rgba(rgb[y0:y1, x0:x1], A[y0:y1, x0:x1], os.path.join(OUT, name + '.png'))
    life[name] = dict(file=name + '.png', w=int(x1 - x0), h=int(y1 - y0))
# one soft warm glow for a garland bulb (tint it with the bulb's colour): a radial falloff
n = 96
yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
d = np.hypot(xx - (n - 1) / 2, yy - (n - 1) / 2) / (n / 2)
ga = np.clip(1 - d, 0, 1) ** 2.2 * 0.85
save_rgba(np.ones((n, n, 3), np.float32) * np.array([1.0, 0.93, 0.74], np.float32), ga, os.path.join(OUT, 'glow.png'))
life['bulbGlow'] = dict(file='glow.png', w=n, h=n, note='draw centred on each bulb (additive or plain), tinted by its colour; blink by alpha')
life['bulbs'] = M['bulbs']
# the warm light of the window: the opening's shape, soft
wp = M['windowPoly']
xs, ys = [p[0] for p in wp], [p[1] for p in wp]
pad = 46
x0, y0, x1, y1 = int(min(xs)) - pad, int(min(ys)) - pad, int(max(xs)) + pad + 1, int(max(ys)) + pad + 1
im = Image.new('L', (x1 - x0, y1 - y0), 0)
ImageDraw.Draw(im).polygon([(p[0] - x0, p[1] - y0) for p in wp], fill=255)
core = np.asarray(im.filter(ImageFilter.GaussianBlur(6)), dtype=np.float32) / 255
halo = np.asarray(im.filter(ImageFilter.GaussianBlur(22)), dtype=np.float32) / 255
gy = np.linspace(0.55, 1.0, y1 - y0, dtype=np.float32)[:, None]            # warmer low down, where the candle would be
wa = np.clip(core * 0.5 * gy + halo * 0.3, 0, 1)
col = np.ones((y1 - y0, x1 - x0, 3), np.float32) * np.array([1.0, 0.8, 0.5], np.float32)
save_rgba(col, wa, os.path.join(OUT, 'window_glow.png'))
life['windowGlow'] = dict(file='window_glow.png', **rect(x0, y0, x1, y1), note='over the house (and under the gift) when the door is open; pulse its alpha gently')
life['window'] = dict(poly=[[round(p[0], 1), round(p[1], 1)] for p in wp])
life['chimneyTop'] = dict(x=M['chimneyTop'][0], y=M['chimneyTop'][1])
life['flakes'] = ['flake_1.png', 'flake_2.png', 'flake_3.png']
life['smoke'] = ['smoke_1.png', 'smoke_2.png', 'smoke_3.png']
meta['life'] = life

# ---- gifts and bits ---------------------------------------------------------------------------------------------------
gifts, bits = [], {}
for mf in sorted(glob.glob(os.path.join(RAW, 'g', 'meta_*.json'))):
    G = json.load(open(mf, encoding='utf-8'))
    for key, rb in G['bits'].items():
        if not os.path.exists(os.path.join(RAW, 'g', f'b_{key}_B.png')):
            continue
        rgb, A = matte(os.path.join(RAW, 'g', f'b_{key}'), rb)
        b = bbox(A > 0.02)
        k, ab = key.split('_')
        name = f'b_{int(k):02d}_{ab}.png'
        save_rgba(rgb[b[1]:b[3], b[0]:b[2]], A[b[1]:b[3], b[0]:b[2]], os.path.join(OUT, name))
        bits[name[:-4]] = dict(file=name, w=b[2] - b[0], h=b[3] - b[1])
for f in sorted(glob.glob(os.path.join(RAW, 'g', 'g_*_B.png'))):
    key = os.path.basename(f)[2:-6]
    rgb, A = matte(f[:-6], M['gift'])
    name = 'closed.png' if key == 'closed' else f'g_{int(key):02d}.png'
    save_rgba(rgb, A, os.path.join(OUT, name))
    b = bbox(A > 0.02, 0)
    edge = b[0] == 0 or b[1] == 0 or b[2] == A.shape[1]
    gifts.append(dict(file=name, bx=b[0], by=b[1], bw=b[2] - b[0], bh=b[3] - b[1]))
    if edge:
        print('WARNING', name, 'touches the gift rect', b, A.shape)
gifts.sort(key=lambda g: g['file'])
meta['gifts'] = dict(note='g_01.png .. g_31.png and closed.png all fill the rect "gift"; fold up about giftHinge', files=[g['file'] for g in gifts if g['file'] != 'closed.png'],
                     content={g['file'][:-4]: [g['bx'], g['by'], g['bw'], g['bh']] for g in gifts})
meta['closed'] = dict(file='closed.png', **M['gift'])
meta['bits'] = dict(sorted(bits.items()))
pj = os.path.join(OUT, 'pieces.json')
if os.path.exists(pj):
    P = json.load(open(pj, encoding='utf-8'))
    meta['pieces'] = 'pieces.json'
    meta['paint'] = ('ground.png; every s_NN in id order; every p_NN in depth order (0 first). Right after "board": the day digits and the six flip cards in their slots. '
                     'Right after "house": door_shut (+ the number) or door_open, then window_glow, gift_shadow and the gift (when the door is open), or closed.png in front of the shut door when it is not December. '
                     'Then the nearer pieces go on in depth order.')
_old = os.path.join(OUT, 'meta.json')          # keep what tools/caption.py added
if os.path.exists(_old):
    _o = json.load(open(_old, encoding='utf-8'))
    if 'caption' in _o:
        meta['caption'] = _o['caption']
with open(os.path.join(OUT, 'meta.json'), 'w', encoding='utf-8') as f:
    json.dump(meta, f, indent=1, ensure_ascii=False)
print('sprites ->', OUT, '| gifts', len(gifts), '| bits', len(bits))

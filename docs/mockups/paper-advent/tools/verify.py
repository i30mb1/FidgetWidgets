"""Check the export the way the phone will use it, and write the review stills and sheets.

  python tools/verify.py [--ss N]

Stills: raw/shot_<name>.png (direct renders of the 3D scene) -> shots/<name>.png (1560x780) and _520 thumbnails.
check_compose.png: for two states, the frame painted from the EXPORTED sprites (left) beside the direct render (right),
and the difference x6 below. gifts_sheet.png: every exported gift on a neutral backdrop with its number and bits.
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT, SHOTS = (os.path.join(ROOT, d) for d in ('raw', 'export', 'shots'))
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 1
meta = json.load(open(os.path.join(OUT, 'meta.json'), encoding='utf-8'))
doc = json.load(open(os.path.join(OUT, 'pieces.json'), encoding='utf-8'))
W, H = meta['frame']['w'], meta['frame']['h']
STATES = {'day01_shut': ('31', '123456', 'shut', '1', None), 'day01_open': ('31', '123456', 'open', '', 1), 'day03_open': ('29', '084512', 'open', '', 3),
          'day24_open': ('8', '201507', 'open', '', 24), 'not_december': ('214', '093048', 'shut', '', 'closed')}
try:
    FONT = ImageFont.truetype('arialbd.ttf', 26)
except Exception:
    FONT = ImageFont.load_default()


def direct(name):
    p = os.path.join(RAW, f'shot_{name}.png')
    if not os.path.exists(p):
        return None
    im = Image.open(p).convert('RGB')
    if im.size != (W, H):
        a = np.asarray(im, dtype=np.float32)
        k = im.size[0] // W
        a = a.reshape(H, k, W, k, 3).mean(axis=(1, 3))
        im = Image.fromarray(np.clip(np.rint(a), 0, 255).astype(np.uint8), 'RGB')
    return im


def spr(name):
    return Image.open(os.path.join(OUT, name)).convert('RGBA')


def compose(days, hms, door, num, gift):
    im = Image.open(os.path.join(OUT, 'ground.png')).convert('RGBA')
    ps = doc['pieces']
    for p in sorted(ps, key=lambda p: p['id']):
        im.alpha_composite(spr(f"s_{p['id']}.png"), (p['sx'], p['sy']))
    for p in sorted(ps, key=lambda p: p['depth']):
        im.alpha_composite(spr(f"p_{p['id']}.png"), (p['x'], p['y']))
        if p['name'] == 'board':
            slots = meta['daySlots'] if len(days) == 3 else meta['daySlots2'] if len(days) == 2 else meta['daySlots1']
            tilt = meta['dayTiltDeg'][str(len(days))]
            for ch, s, t in zip(days, slots, tilt):
                d = spr(f'day_{ch}.png').rotate(-t, resample=Image.BICUBIC, expand=True)
                im.alpha_composite(d, (s['x'] - (d.size[0] - s['w']) // 2, s['y'] - (d.size[1] - s['h']) // 2))
            for ch, s in zip(hms, meta['flipSlots']):
                im.alpha_composite(spr(f'flip_{ch}.png'), (s['x'], s['y']))
        if p['name'] == 'house':
            dm = meta['door_' + door]
            im.alpha_composite(spr(dm['file']), (dm['x'], dm['y']))
            if door == 'shut' and num:
                slots = [meta['numSlot1']] if len(num) == 1 else meta['numSlots']
                for ch, s in zip(num, slots):
                    im.alpha_composite(spr(f'num_{ch}.png'), (s['x'], s['y']))
            if gift is not None:
                f = 'closed.png' if gift == 'closed' else f'g_{gift:02d}.png'
                if os.path.exists(os.path.join(OUT, f)):
                    gs = meta['giftShadow']
                    im.alpha_composite(spr(gs['file']), (gs['x'], gs['y']))
                    im.alpha_composite(spr(f), (meta['gift']['x'], meta['gift']['y']))
    return im.convert('RGB')


rows = []
for name, st in STATES.items():
    a = direct(name)
    if a is None:
        continue
    a.save(os.path.join(SHOTS, f'{name}.png'), optimize=True)
    a.resize((520, 260), Image.LANCZOS).save(os.path.join(SHOTS, f'{name}_520.png'), optimize=True)
    c = compose(*st)
    x, y = np.asarray(a, dtype=np.float32), np.asarray(c, dtype=np.float32)
    diff = np.abs(x - y); px = diff.max(axis=2)
    rows.append((name, a, c, diff, diff.mean(), (px > 8).mean() * 100, (px > 24).mean() * 100, px.max()))
print('state          mean|d|  >8lv%  >24lv%  max   (8-bit levels, composite of sprites vs direct render)')
for r in rows:
    print(f'{r[0]:<14} {r[4]:6.3f}  {r[5]:5.2f}  {r[6]:5.2f}  {r[7]:4.0f}')
pick = [r for r in rows if r[0] in ('day01_shut', 'day01_open', 'day24_open')] or rows
if pick:
    pad, lab = 16, 40
    sheet = Image.new('RGB', (3 * W // 2 * 1 + 4 * pad, len(pick) * (H // 2 + lab) + pad), '#e9e6f0')
    dr = ImageDraw.Draw(sheet)
    for i, r in enumerate(pick):
        y = pad + i * (H // 2 + lab)
        for j, im in enumerate((r[2], r[1], Image.fromarray(np.clip(r[3] * 6, 0, 255).astype(np.uint8), 'RGB'))):
            sheet.paste(im.resize((W // 2, H // 2), Image.LANCZOS), (pad + j * (W // 2 + pad), y))
            dr.text((pad + j * (W // 2 + pad) + 6, y + H // 2 + 4), f"{r[0]}: {('from exported sprites', 'direct 3D render', 'difference x6')[j]}", fill='#3a3050', font=FONT)
    sheet.save(os.path.join(SHOTS, 'check_compose.png'), optimize=True)
    full = Image.new('RGB', (2 * W + 3 * pad, H + 2 * pad), '#e9e6f0')
    r = pick[min(1, len(pick) - 1)]
    full.paste(r[2], (pad, pad)); full.paste(r[1], (W + 2 * pad, pad))
    full.save(os.path.join(SHOTS, 'check_compose_full.png'), optimize=True)

# ---- the gifts sheet -------------------------------------------------------------------------------------------------
g = meta['gift']
files = [f for f in meta['gifts']['files'] if os.path.exists(os.path.join(OUT, f))]
if files:
    cols, cw, ch = 8, g['w'] + 70, g['h'] + 46
    n = 31
    sheet = Image.new('RGBA', (cols * cw + 20, ((n + cols - 1) // cols) * ch + 20), '#d9dcea')
    dr = ImageDraw.Draw(sheet)
    for f in files:
        k = int(f[2:4]); i = k - 1
        x, y = 10 + (i % cols) * cw, 10 + (i // cols) * ch
        dr.rounded_rectangle((x + 2, y + 2, x + cw - 4, y + ch - 4), 14, fill='#e6e9f3')
        sheet.alpha_composite(spr(f), (x + 4, y + 40))
        dr.text((x + 12, y + 8), str(k), fill='#3a3050', font=FONT)
        by = y + 44
        for ab in 'ab':
            bn = f'b_{k:02d}_{ab}.png'
            if os.path.exists(os.path.join(OUT, bn)):
                b = spr(bn); sheet.alpha_composite(b, (x + cw - 8 - b.size[0], by)); by += b.size[1] + 6
    sheet.convert('RGB').save(os.path.join(SHOTS, 'gifts_sheet.png'), optimize=True)
    print('gifts sheet', sheet.size, len(files), 'gifts')

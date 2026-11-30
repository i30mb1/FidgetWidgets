"""Check the export the way the phone will use it, and write the review shots.

  python tools/verify.py [--ss N]

For each review day: paint export/ground.png, the shadow sprites of the day in id order, the piece sprites in depth
order (plain 8-bit source-over, as Android does), and compare with the direct render of that day (raw/dayNN.png).
Writes shots/dayNN.png (direct), shots/dayNN_1040.png, shots/dayNN_520.png, shots/sheet.png,
shots/composite30.png (the phone's version of day 30) and shots/diff30.png (the difference x8).
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT, SHOTS = (os.path.join(ROOT, d) for d in ('raw', 'export', 'shots'))
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 1
DAYS = [1, 4, 8, 14, 21, 30]
doc = json.load(open(os.path.join(OUT, 'pieces.json'), encoding='utf-8'))
W, H = doc['frame']['w'], doc['frame']['h']


def direct(day):
    im = Image.open(os.path.join(RAW, f'day{day:02d}.png')).convert('RGB')
    if SS > 1:
        a = np.asarray(im, dtype=np.float32)
        a = a.reshape(H, SS, W, SS, 3).mean(axis=(1, 3))
        im = Image.fromarray(np.clip(np.rint(a), 0, 255).astype(np.uint8), 'RGB')
    return im


def composite(day):
    im = Image.open(os.path.join(OUT, 'ground.png')).convert('RGBA')
    ps = [p for p in doc['pieces'] if p['day'] <= day]
    for p in sorted(ps, key=lambda p: p['id']):
        s = Image.open(os.path.join(OUT, f"s_{p['id']}.png")).convert('RGBA')
        im.alpha_composite(s, (p['sx'], p['sy']))
    for p in sorted(ps, key=lambda p: p['depth']):
        s = Image.open(os.path.join(OUT, f"p_{p['id']}.png")).convert('RGBA')
        im.alpha_composite(s, (p['x'], p['y']))
    return im.convert('RGB')


rows = []
for d in DAYS:
    a = direct(d)
    a.save(os.path.join(SHOTS, f'day{d:02d}.png'), optimize=True)
    a.resize((1040, 520), Image.LANCZOS).save(os.path.join(SHOTS, f'day{d:02d}_1040.png'), optimize=True)
    a.resize((520, 260), Image.LANCZOS).save(os.path.join(SHOTS, f'day{d:02d}_520.png'), optimize=True)
    c = composite(d)
    x, y = np.asarray(a, dtype=np.float32), np.asarray(c, dtype=np.float32)
    diff = np.abs(x - y)
    px = diff.max(axis=2)
    rows.append((d, diff.mean(), np.sqrt(((x - y) ** 2).mean()), (px > 8).mean() * 100, (px > 24).mean() * 100, px.max()))
    if d == 30:
        c.save(os.path.join(SHOTS, 'composite30.png'), optimize=True)
        Image.fromarray(np.clip(diff * 8, 0, 255).astype(np.uint8), 'RGB').save(os.path.join(SHOTS, 'diff30.png'), optimize=True)
print('day  mean|d|  rms   >8lv%  >24lv%  max   (8-bit levels, composite of sprites vs direct render)')
for r in rows:
    print(f'{r[0]:>3}  {r[1]:6.3f}  {r[2]:5.2f}  {r[3]:5.2f}  {r[4]:5.2f}  {r[5]:4.0f}')

# the sheet: the six days at 1040x520 with the widget's rounded corners
cw, ch, pad, lab = 1040, 520, 20, 36
sheet = Image.new('RGB', (2 * cw + 3 * pad, 3 * (ch + lab) + 4 * pad), '#efe6d2')
dr = ImageDraw.Draw(sheet)
for i, d in enumerate(DAYS):
    im = Image.open(os.path.join(SHOTS, f'day{d:02d}_1040.png'))
    x, y = pad + (i % 2) * (cw + pad), pad + (i // 2) * (ch + lab + pad)
    mask = Image.new('L', (cw, ch), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, cw - 1, ch - 1), 40, fill=255)
    sheet.paste(im, (x, y), mask)
    dr.text((x + 8, y + ch + 10), f'day {d}', fill='#5a4636')
sheet.save(os.path.join(SHOTS, 'sheet.png'), optimize=True)
print('sheet', sheet.size)

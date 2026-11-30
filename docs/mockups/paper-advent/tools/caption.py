"""The three caption overlays (cap_one / cap_few / cap_many.png) for the board, and "caption" in meta.json.

  python tools/run.py "job=caption&ss=2&cap=one" (and few, many), then: python tools/caption.py [--ss N]

Each is the caption strip of the board rendered as the board's own sprite pass, opaque, in one common rect; the phone
paints it right after the board piece (p_02) and before the digits. Writes shots/check_caption.png.
"""
import json, os, sys
import numpy as np
from PIL import Image
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT, SHOTS = (os.path.join(ROOT, d) for d in ('raw', 'export', 'shots'))
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 1
r = json.load(open(os.path.join(RAW, 'cap', 'meta.json')))['caption']
meta = json.load(open(os.path.join(OUT, 'meta.json'), encoding='utf-8'))
doc = json.load(open(os.path.join(OUT, 'pieces.json'), encoding='utf-8'))
board = next(p for p in doc['pieces'] if p['name'] == 'board')
pb = np.asarray(Image.open(os.path.join(OUT, f"p_{board['id']}.png")).convert('RGBA'), dtype=np.float32)
bx, by = r['x'] - board['x'], r['y'] - board['y']
ref = pb[by:by + r['h'], bx:bx + r['w']]
print('caption rect', r, '| board alpha in rect: min', ref[..., 3].min())
out = {}
for k in ('one', 'few', 'many'):
    a = np.asarray(Image.open(os.path.join(RAW, 'cap', f'cap_{k}.png')).convert('RGB'), dtype=np.float32)
    h, w, _ = a.shape
    a = a.reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
    im = Image.fromarray(np.dstack([np.clip(np.rint(a), 0, 255), np.full(a.shape[:2], 255)]).astype(np.uint8), 'RGBA')
    im.save(os.path.join(OUT, f'cap_{k}.png'), optimize=True)
    out[k] = im
    d = np.abs(a - ref[..., :3]).max(axis=2)
    edge = np.concatenate([d[:3].ravel(), d[-3:].ravel(), d[:, :3].ravel(), d[:, -3:].ravel()])
    print(f'cap_{k}: vs the board sprite: whole rect mean {d.mean():.2f} max {d.max():.0f} | 3 px border mean {edge.mean():.2f} max {edge.max():.0f} (8-bit levels)')
meta['caption'] = dict(x=r['x'], y=r['y'], w=r['w'], h=r['h'], files=dict(one='cap_one.png', few='cap_few.png', many='cap_many.png'),
                       note='opaque; paint right after the board piece and before the day digits and flip cards. one: 1, 21, 31...; few: 2-4, 22-24...; many: the rest (5-20, 11-14, 25-30...)')
json.dump(meta, open(os.path.join(OUT, 'meta.json'), 'w', encoding='utf-8'), indent=1, ensure_ascii=False)
# the check: the board from the exported sprites with each overlay and digits on top, at 100 %
def spr(n): return Image.open(os.path.join(OUT, n)).convert('RGBA')
rows = []
for k, days in (('one', '1'), ('one', '21'), ('few', '3'), ('few', '22'), ('many', '11'), ('many', '214')):
    im = Image.open(os.path.join(OUT, 'ground.png')).convert('RGBA')
    for p in sorted(doc['pieces'], key=lambda p: p['id']): im.alpha_composite(spr(f"s_{p['id']}.png"), (p['sx'], p['sy']))
    for p in sorted(doc['pieces'], key=lambda p: p['depth']):
        im.alpha_composite(spr(f"p_{p['id']}.png"), (p['x'], p['y']))
        if p['name'] == 'board':
            im.alpha_composite(out[k], (r['x'], r['y']))
            slots = meta['daySlots'] if len(days) == 3 else meta['daySlots2'] if len(days) == 2 else meta['daySlots1']
            for ch, s in zip(days, slots): im.alpha_composite(spr(f'day_{ch}.png'), (s['x'], s['y']))
            for ch, s in zip('123456', meta['flipSlots']): im.alpha_composite(spr(f'flip_{ch}.png'), (s['x'], s['y']))
    rows.append(im.convert('RGB').crop((100, 200, 780, 640)))
sheet = Image.new('RGB', (680 * 2 + 30, 440 * 3 + 40), '#e9e6f0')
for i, c in enumerate(rows): sheet.paste(c, (10 + (i % 2) * 690, 10 + (i // 2) * 450))
sheet.save(os.path.join(SHOTS, 'check_caption.png'), optimize=True)

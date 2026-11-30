"""Halo check: every piece sprite over magenta and over a dark teal, at 3x, in one sheet (raw/sprites_check.png);
shadow sprites over the sand colour in a second one (raw/shadows_check.png). Prints alpha statistics."""
import json, os
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'export')
doc = json.load(open(os.path.join(OUT, 'pieces.json'), encoding='utf-8'))


def sheet(prefix, bgs, path, scale, cols=6, cell=(150, 150)):
    n = len(doc['pieces'])
    rows = (n + cols - 1) // cols
    cw, chh = cell[0] * scale, cell[1] * scale
    S = Image.new('RGB', (cols * cw, rows * chh * len(bgs)), '#222')
    for i, p in enumerate(doc['pieces']):
        im = Image.open(os.path.join(OUT, f"{prefix}_{p['id']}.png")).convert('RGBA')
        im.thumbnail(cell, Image.LANCZOS) if max(im.size) > max(cell) else None
        im = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
        for j, bg in enumerate(bgs):
            c = Image.new('RGBA', (cw, chh), bg)
            c.alpha_composite(im, ((cw - im.width) // 2, (chh - im.height) // 2))
            S.paste(c.convert('RGB'), ((i % cols) * cw, ((i // cols) * len(bgs) + j) * chh))
    S.save(path)


sheet('p', ['#ff00ff', '#103a44'], os.path.join(ROOT, 'raw', 'sprites_check.png'), 2)
sheet('s', ['#f1e3bf'], os.path.join(ROOT, 'raw', 'shadows_check.png'), 1, cell=(260, 160))
for p in doc['pieces']:
    a = np.asarray(Image.open(os.path.join(OUT, f"p_{p['id']}.png")).convert('RGBA'), dtype=np.float32)
    al = a[..., 3] / 255
    part = ((al > 0) & (al < 1)).sum() / max(1, (al > 0).sum())
    s = np.asarray(Image.open(os.path.join(OUT, f"s_{p['id']}.png")).convert('RGBA'), dtype=np.float32)
    print(p['id'], f"{p['name']:<20} {p['w']:>4}x{p['h']:<4} partial-alpha {part * 100:5.1f}%  shadow {p['sw']:>4}x{p['sh']:<4} max a {s[..., 3].max() / 255:.2f}")

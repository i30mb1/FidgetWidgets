"""Sea glint layers for the phone: export/ripples_a.png, ripples_b.png (full frame, transparent, cream slivers only).
Each is the difference between the plain ground and the ground printed with one more set of ripples
(raw/Ga.png, raw/Gb.png from ?job=one&day=0&ripples=a|b&ss=2), so lens blur and grade match the frame."""
import json, os
import numpy as np
from PIL import Image
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
SS = 2
def load(n):
    a = np.asarray(Image.open(os.path.join(ROOT, 'raw', n)).convert('RGB'), dtype=np.float32) / 255
    h, w, _ = a.shape
    return a.reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
G0 = load('G0.png')
CREAM = np.array([0.97, 0.93, 0.80], np.float32)        # the foam ink as it lands in the frame
for k in 'ab':
    G = load(f'G{k}.png')
    d = G - G0
    a = np.clip((d / np.maximum(CREAM - G0, 0.08)).max(axis=2), 0, 1)
    a[d.max(axis=2) < 2 / 255] = 0
    rgb = np.where(a[..., None] > 0, np.clip((G - G0 * (1 - a[..., None])) / np.maximum(a[..., None], 1e-4), 0, 1), 0)
    px = np.dstack([np.rint(rgb * 255), np.rint(a * 255)]).astype(np.uint8)
    Image.fromarray(px, 'RGBA').save(os.path.join(ROOT, 'export', f'ripples_{k}.png'), optimize=True)
    print(k, 'covered %.2f%%' % ((a > 0).mean() * 100), 'max alpha %.2f' % a.max())
p = os.path.join(ROOT, 'export', 'pieces.json')
doc = json.load(open(p, encoding='utf-8'))
doc['sea'] = dict(layers=['ripples_a.png', 'ripples_b.png'],
                  paint='full-frame overlays, right after ground.png and before the shadows',
                  motion='drift each along x by +-8 px over ~9 s (b opposite to a), alpha breathing 0.35..1 in antiphase; they keep 1.5 island radii clear of the shore, so a shift never crosses the sand')
json.dump(doc, open(p, 'w', encoding='utf-8'), indent=1)
# preview: ground + both layers, a shifted by 8 px
im = Image.open(os.path.join(ROOT, 'export', 'ground.png')).convert('RGBA')
A, Bb = (Image.open(os.path.join(ROOT, 'export', f'ripples_{k}.png')) for k in 'ab')
im.alpha_composite(A, (8, 0)); im.alpha_composite(Bb.crop((8, 0, Bb.width, Bb.height)), (0, 0))
im.convert('RGB').resize((1040, 520), Image.LANCZOS).save(os.path.join(ROOT, 'shots', 'ripples_preview.png'))

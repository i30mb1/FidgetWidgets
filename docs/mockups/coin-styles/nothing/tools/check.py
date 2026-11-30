"""Checks of export/: check_rest.png (bg + shadow + turn_00 next to the direct render), turns.png (all 24 frames on
mid-grey), check_extra.png (glasses on turn_00; edge.png on the plate with its pivot marked)."""
import json, os
from PIL import Image, ImageChops, ImageDraw, ImageStat
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
E = os.path.join(ROOT, 'export')
meta = json.load(open(os.path.join(E, 'meta.json')))
op = lambda n: Image.open(os.path.join(E, n)).convert('RGBA')
def put(base, name, rect):
    layer = Image.new('RGBA', base.size, (0, 0, 0, 0)); layer.paste(op(name), (rect['x'], rect['y']))
    return Image.alpha_composite(base, layer)
bg = op('bg.png')
rest = put(put(bg, 'shadow.png', meta['shadow']), 'turn_00.png', meta['turn'])
direct = op('check/rest_direct.png')
diff = ImageChops.difference(rest.convert('RGB'), direct.convert('RGB'))
st = ImageStat.Stat(diff)
print('rest vs direct: mean abs diff', [round(v, 3) for v in st.mean], 'max', [e[1] for e in diff.getextrema()])
sheet = Image.new('RGB', (780 * 3 + 40, 780 + 20), '#2a2a2a')
sheet.paste(rest.convert('RGB'), (10, 10)); sheet.paste(direct.convert('RGB'), (800, 10))
sheet.paste(diff.point(lambda v: min(255, v * 16)), (1590, 10))
sheet.save(os.path.join(E, 'check_rest.png'))
t = meta['turn']; s = 0.5; cw, ch = int(t['w'] * s), int(t['h'] * s)
turns = Image.new('RGBA', (6 * (cw + 8) + 8, 4 * (ch + 8) + 8), (128, 128, 128, 255))
for i in range(24):
    f = op('turn_%02d.png' % i); assert f.size == (t['w'], t['h']), f.size
    a = f.getchannel('A'); w, h = f.size
    edge = max(max(a.crop((0, 0, w, 1)).getextrema()), max(a.crop((0, h - 1, w, h)).getextrema()), max(a.crop((0, 0, 1, h)).getextrema()), max(a.crop((w - 1, 0, w, h)).getextrema()))
    if edge: print('frame', i, 'touches the crop border, alpha', edge)
    f = f.resize((cw, ch), Image.LANCZOS)
    turns.alpha_composite(f, (8 + (i % 6) * (cw + 8), 8 + (i // 6) * (ch + 8)))
turns.convert('RGB').save(os.path.join(E, 'turns.png'))
a = put(rest, 'glasses.png', meta['glasses'])
b = put(bg, 'edge.png', meta['edge']); d = ImageDraw.Draw(b); px, py = meta['edge']['px'], meta['edge']['py']
d.line([px - 14, py, px + 14, py], fill=(215, 25, 33, 255), width=2); d.line([px, py - 14, px, py + 14], fill=(215, 25, 33, 255), width=2)
c = Image.new('RGBA', (780, 780), (128, 128, 128, 255)); c.alpha_composite(op('turn_12.png'), (t['x'], t['y']))
x = Image.new('RGB', (780 * 3 + 40, 800), '#2a2a2a'); x.paste(a.convert('RGB'), (10, 10)); x.paste(b.convert('RGB'), (800, 10)); x.paste(c.convert('RGB'), (1590, 10))
x.save(os.path.join(E, 'check_extra.png'))
print(json.dumps(meta))

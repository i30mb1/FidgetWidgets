"""Copy the farm timer's art into the app (app/src/main/assets/farm/), scaled to the widget.

The widget draws in 260 x 260 units; the pictures are made at 2 px per unit (520 px), so everything in the 1080 px
renders is scaled by K = 520 / 1080. Writes:
  state_0..5.webp      the six lights of the whole scene (noon .. night), with no animal, sun or front fence
  <card>_<v>.webp      every moving card in the lights v of LIGHTS (the phone picks the nearest)
  sun.webp, moon.webp  the sun and the moon (they slide on the post)
  farm.json            boxes and feet in drawing units, the pen slots, the way out, the barn door, the chimney, the post
"""
import json, os, sys
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
WIDE = 'wide' in sys.argv            # the 4x2 widget: 520 x 260 units, 2160 x 1080 renders, assets/farm_wide
SUB = ['wide'] if WIDE else []
APP = os.path.abspath(os.path.join(ROOT, '..', '..', '..', 'app', 'src', 'main', 'assets', 'farm_wide' if WIDE else 'farm'))
os.makedirs(APP, exist_ok=True)
FW, FH = (2160, 1080) if WIDE else (1080, 1080)
PX = 800 if WIDE else 520             # picture width (the wide one a little under 2 px per unit: six of them must fit the widget's memory)
K = PX / FW
U = (520 if WIDE else 260) / FW      # frame pixels to drawing units
LIGHTS = [1, 3, 5]                   # the lights the cards come in (each scene light takes the nearest; fewer = a lighter document)
CARDS = ['sheepR', 'sheepL', 'sheepGR', 'sheepGL', 'cowR', 'cowL', 'fence', 'puff', 'birdA', 'birdB'] + ['g' + d for d in '0123456789c']

for st in range(6):
    Image.open(os.path.join(ROOT, 'raw', *SUB, f'state_{st}.png')).convert('RGB').resize((PX, round(PX * FH / FW)), Image.LANCZOS).save(os.path.join(APP, f'state_{st}.webp'), quality=88, method=6)
c = json.load(open(os.path.join(ROOT, 'export', *SUB, 'cards', 'cards.json')))
cards = {}
for n in CARDS:
    cd = c['cards'][n]
    for v in LIGHTS:
        im = Image.open(os.path.join(ROOT, 'export', *SUB, 'cards', f'{n}_{v}.png'))
        im.resize((max(1, round(im.width * K)), max(1, round(im.height * K))), Image.LANCZOS).save(os.path.join(APP, f'{n}_{v}.webp'), lossless=False, quality=92, method=6)
    cards[n] = {'x': round(cd['x'] * U, 2), 'y': round(cd['y'] * U, 2), 'w': round(cd['w'] * U, 2), 'h': round(cd['h'] * U, 2),
                'fx': round(cd['foot'][0] * U, 2), 'fy': round(cd['foot'][1] * U, 2), 'unit': round(cd['unit'] * U, 3)}
sp = json.load(open(os.path.join(ROOT, 'export', *SUB, 'sprites.json')))
for n in ('sun', 'moon'):
    im = Image.open(os.path.join(ROOT, 'export', *SUB, f'{n}.png'))
    im.resize((round(im.width * K), round(im.height * K)), Image.LANCZOS).save(os.path.join(APP, f'{n}.webp'), quality=92, method=6)
    s = sp[n]; cards[n] = {'x': round(s['x'] * U, 2), 'y': round(s['y'] * U, 2), 'w': round(s['w'] * U, 2), 'h': round(s['h'] * U, 2)}
pt = lambda p: [round(p[0] * U, 2), round(p[1] * U, 2), round(p[2] * U, 3)]
out = {'lights': LIGHTS, 'cards': cards, 'slots': [pt(p) for p in c['slots']], 'out': [pt(p) for p in c['out']], 'barn': [pt(p) for p in c['barn']],
       'chimney': [round(v * U, 2) for v in c['chimney']], 'sign': [[round(v * U, 2) for v in q] for q in c['sign']], 'glyph': {k: round(c['glyph'][k] * c['cards']['g0']['unit'] * U, 2) for k in ('pitch', 'colon', 'up')}, 'post': {'top': [round(v * U, 2) for v in sp['post']['top']], 'bottom': [round(v * U, 2) for v in sp['post']['bottom']]}}
json.dump(out, open(os.path.join(APP, 'farm.json'), 'w'), separators=(',', ':'))
print('files', len(os.listdir(APP)), 'bytes', sum(os.path.getsize(os.path.join(APP, f)) for f in os.listdir(APP)))

# the finale's big cards (the herd running back at the viewer): rendered square-on and large (?job=hero)
HERO_PX = 400 if WIDE else 300
for n, f in (('sheep', 'sheepR'), ('cow', 'cowR')):
    im = Image.open(os.path.join(ROOT, 'export', 'hero', f'{f}.png'))
    im.resize((HERO_PX, round(HERO_PX * im.height / im.width)), Image.LANCZOS).save(os.path.join(APP, f'hero_{n}.webp'), quality=90, method=6)
print('hero cards', HERO_PX)

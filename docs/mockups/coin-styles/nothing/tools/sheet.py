"""From the 780x780 stills in shots/ build sheet.png (4 x 520, rounded corners)."""
import os
from PIL import Image, ImageDraw
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
names = ['01_idle_da', '02_flip', '03_net', '04_edge']
tiles = []
for n in names:
    im = Image.open(os.path.join(ROOT, 'shots', n + '.png')).convert('RGB')
    tiles.append(im.resize((520, 520), Image.LANCZOS))
S, G, R = 520, 40, 40
sheet = Image.new('RGB', (4 * S + 5 * G, S + 2 * G), '#2a2a2a')
m = Image.new('L', (S * 4, S * 4), 0)
ImageDraw.Draw(m).rounded_rectangle([0, 0, S * 4 - 1, S * 4 - 1], R * 4, fill=255)
m = m.resize((S, S), Image.LANCZOS)
for i, t in enumerate(tiles):
    sheet.paste(t, (G + i * (S + G), G), m)
sheet.save(os.path.join(ROOT, 'shots', 'sheet.png'))
# small check: how it reads at 260 px
small = Image.new('RGB', (4 * 260 + 5 * 20, 300), '#2a2a2a')
m2 = m.resize((260, 260), Image.LANCZOS)
for i, t in enumerate(tiles):
    small.paste(t.resize((260, 260), Image.LANCZOS), (20 + i * 280, 20), m2)
small.save(os.path.join(ROOT, 'shots', 'check260.png'))
print('ok')

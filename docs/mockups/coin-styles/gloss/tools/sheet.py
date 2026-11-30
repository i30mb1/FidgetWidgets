"""shots/*.png -> sheet.png: the four stills at 520x520 with rounded corners on #111."""
import os
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
NAMES = ['01_idle_da', '02_flip', '03_net', '04_edge']
N, GAP, RAD, K = 520, 40, 40, 4

mask = Image.new('L', (N * K, N * K), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, N * K - 1, N * K - 1], RAD * K, fill=255)
mask = mask.resize((N, N), Image.LANCZOS)
sheet = Image.new('RGB', (GAP + (N + GAP) * len(NAMES), N + GAP * 2), '#111111')
for i, n in enumerate(NAMES):
    im = Image.open(os.path.join(ROOT, 'shots', n + '.png')).convert('RGB').resize((N, N), Image.LANCZOS)
    sheet.paste(im, (GAP + i * (N + GAP), GAP), mask)
sheet.save(os.path.join(ROOT, 'sheet.png'))
print('sheet.png', sheet.size)

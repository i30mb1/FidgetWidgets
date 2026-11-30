"""raw/*.png (1560x1560 renders) -> shots/0N_*.png (780x780) and shots/sheet.png (four 520 px tiles, rounded, on #111)."""
import os
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
NAMES = [('idle', '01_idle_da'), ('flip', '02_flip'), ('net', '03_net'), ('edge', '04_edge')]
T, PAD = 520, 28
sheet = Image.new('RGB', (4 * T + 5 * PAD, T + 2 * PAD), '#111111')
small = Image.new('RGB', (4 * 260 + 5 * 16, 260 + 32), '#111111')
for i, (src, dst) in enumerate(NAMES):
    im = Image.open(os.path.join(ROOT, 'raw', src + '.png')).convert('RGB')
    im.resize((780, 780), Image.LANCZOS).save(os.path.join(ROOT, 'shots', dst + '.png'))
    t = im.resize((T, T), Image.LANCZOS)
    m = Image.new('L', (T * 4, T * 4), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, T * 4 - 1, T * 4 - 1), 40 * 4, fill=255)
    m = m.resize((T, T), Image.LANCZOS)
    sheet.paste(t, (PAD + i * (T + PAD), PAD), m)
    small.paste(im.resize((260, 260), Image.LANCZOS), (16 + i * 276, 16), m.resize((260, 260), Image.LANCZOS))
sheet.save(os.path.join(ROOT, 'shots', 'sheet.png'))
small.save(os.path.join(ROOT, 'raw', 'small_260.png'))     # the review at the widget's smallest size
print('ok', sheet.size)

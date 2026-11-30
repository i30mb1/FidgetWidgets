"""Review crops: python tools/crops.py raw/day30.png  -> raw/crop_*.png (3x, nearest) + raw/small_1040.png, raw/small_520.png"""
import sys, os
from PIL import Image

src = sys.argv[1]
im = Image.open(src).convert('RGB')
out = os.path.dirname(src)
W, H = im.size
boxes = {'a': (120, 0, 640, 390), 'b': (520, 0, 1040, 390), 'c': (1000, 0, 1520, 390), 'd': (40, 380, 560, 770), 'e': (500, 380, 1020, 770), 'f': (1000, 380, 1520, 770)}
only = sys.argv[2:] or boxes.keys()
for k in only:
    x0, y0, x1, y1 = boxes[k]
    im.crop((x0, y0, x1, y1)).resize(((x1 - x0) * 3, (y1 - y0) * 3), Image.NEAREST).save(os.path.join(out, f'crop_{k}.png'))
im.resize((1040, 520), Image.LANCZOS).save(os.path.join(out, 'small_1040.png'))
im.resize((520, 260), Image.LANCZOS).save(os.path.join(out, 'small_520.png'))
print('ok')

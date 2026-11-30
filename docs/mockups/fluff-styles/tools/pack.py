"""both.png (the two stills stacked) and small.png (both at 520x260 side by side) from a_nothing.png and b_modern.png."""
import os
from PIL import Image
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
BG = (38, 38, 42, 255)
ims = [Image.open(os.path.join(ROOT, n)).convert('RGBA') for n in ('a_nothing.png', 'b_modern.png') if os.path.exists(os.path.join(ROOT, n))]
w, h = ims[0].size; g = 24
both = Image.new('RGBA', (w + 2 * g, len(ims) * (h + g) + g), BG)
for i, im in enumerate(ims): both.alpha_composite(im, (g, g + i * (h + g)))
both.convert('RGB').save(os.path.join(ROOT, 'both.png'))
sw, sh, g = 520, 260, 16
small = Image.new('RGBA', (len(ims) * (sw + g) + g, sh + 2 * g), BG)
for i, im in enumerate(ims): small.alpha_composite(im.resize((sw, sh), Image.LANCZOS), (g + i * (sw + g), g))
small.convert('RGB').save(os.path.join(ROOT, 'small.png'))
print('ok', both.size, small.size)

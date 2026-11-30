"""Contact sheet of the six review days: python tools/sheet.py <dir with dayNN.png> <out.png> [cell width]"""
import sys, os
from PIL import Image, ImageDraw

src, out = sys.argv[1], sys.argv[2]
cw = int(sys.argv[3]) if len(sys.argv) > 3 else 1040
days = [1, 4, 8, 14, 21, 30]
ch, pad, lab = cw // 2, 16, 34
W, H = 2 * cw + 3 * pad, 3 * (ch + lab) + 4 * pad
sheet = Image.new('RGB', (W, H), '#efe6d2')
d = ImageDraw.Draw(sheet)
for i, n in enumerate(days):
    im = Image.open(os.path.join(src, f'day{n:02d}.png')).convert('RGB').resize((cw, ch), Image.LANCZOS)
    x, y = pad + (i % 2) * (cw + pad), pad + (i // 2) * (ch + lab + pad)
    # the widget's rounded corners (40 px at 1040 wide), so the sheet shows what the corners hide
    r = round(40 * cw / 1040)
    mask = Image.new('L', (cw, ch), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, cw - 1, ch - 1), r, fill=255)
    sheet.paste(im, (x, y), mask)
    d.text((x + 6, y + ch + 8), f'day {n}', fill='#5a4636')
sheet.save(out)
print(out, sheet.size)

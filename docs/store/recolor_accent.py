"""Turns the old red accent baked into widget pictures into the brand ultraviolet (30.11.2026).

  python recolor_accent.py <folder> [<folder> ...]

Only saturated reds change: the hue is turned to ultraviolet, saturation and brightness stay, so shading,
soft edges and highlights keep their shape. Use it on the black-and-white "nothing" looks and the tower
cubes, where red was the accent; illustrated looks (paper, clay, yard, advent) keep their real reds.
"""
import colorsys, glob, os, sys
from PIL import Image

UV_HUE = 276 / 360          # #B03DFF
RED_SPAN = 20 / 360         # hues this close to red count as red
MIN_SAT = 0.2

def turn(im):
    im = im.convert('RGBA')
    px = im.load()
    changed = 0
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0: continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s < MIN_SAT or min(h, 1 - h) > RED_SPAN: continue
            # brightness of blue is low, so lift it a little to keep the accent as bright as the red was
            nr, ng, nb = colorsys.hsv_to_rgb(UV_HUE, min(1, s * 0.92), v)
            px[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
            changed += 1
    return im, changed

def main(folders):
    for folder in folders:
        for f in sorted(glob.glob(os.path.join(folder, '*.webp')) + glob.glob(os.path.join(folder, '*.png'))):
            src = Image.open(f)
            lossless = f.endswith('.png') or src.info.get('lossless', False)
            im, n = turn(src)
            if not n: continue
            if f.endswith('.png'): im.save(f)
            else: im.save(f, 'WEBP', lossless=lossless, quality=95 if not lossless else 100, method=6)
            print(f'{f}: {n} px')

if __name__ == '__main__':
    main(sys.argv[1:])

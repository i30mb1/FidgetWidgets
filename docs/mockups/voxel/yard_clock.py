"""The yard's alarm clock and the widget picture builder (backgrounds, reaction cut-outs, clock digits)."""
import os
import sys

import numpy as np

import yard as Y

DIGIT_SLOTS = [2, 6, 12, 16]           # where each digit of "HH:MM" starts on the clock face
F5 = {
    '0': ['XXX', 'X.X', 'X.X', 'X.X', 'XXX'], '1': ['.X.', 'XX.', '.X.', '.X.', 'XXX'], '2': ['XXX', '..X', 'XXX', 'X..', 'XXX'],
    '3': ['XXX', '..X', 'XXX', '..X', 'XXX'], '4': ['X.X', 'X.X', 'XXX', '..X', '..X'], '5': ['XXX', 'X..', 'XXX', '..X', 'XXX'],
    '6': ['XXX', 'X..', 'XXX', 'X.X', 'XXX'], '7': ['XXX', '..X', '..X', '..X', '..X'], '8': ['XXX', 'X.X', 'XXX', 'X.X', 'XXX'],
    '9': ['XXX', 'X.X', 'XXX', '..X', 'XXX'],
}
CLOCK = (5, 22, 8)


def add_clock(m, text, night, shake=0):
    """The alarm clock at the front left. text: '' a blank face (only the colon), 'HH:MM', or 'sN:D' one digit."""
    x0, y0, z0 = CLOCK
    x0 += shake
    z0 += abs(shake)
    m.box(x0, y0, z0, x0 + 21, y0 + 4, z0 + 8, '#E8463A')
    m.box(x0 + 1, y0 + 4, z0 + 1, x0 + 20, y0 + 4, z0 + 7, '#1B1B22')
    m.box(x0 + 2, y0 + 1, z0 + 9, x0 + 3, y0 + 2, z0 + 9, '#C9C9D1')
    m.box(x0 + 18, y0 + 1, z0 + 9, x0 + 19, y0 + 2, z0 + 9, '#C9C9D1')
    col = '#FFB070' if night else '#7CFFB2'
    face = y0 + 4

    def glyph(ch, x):
        for r, line in enumerate(F5[ch]):
            for c, px in enumerate(line):
                if px == 'X':
                    m.put(x0 + x + c, face, z0 + 6 - r, col)
    m.put(x0 + 10, face, z0 + 5, col)
    m.put(x0 + 10, face, z0 + 3, col)
    if text.startswith('s'):
        slot, ch = text[1:].split(':')
        glyph(ch, DIGIT_SLOTS[int(slot)])
    elif text:
        for slot, ch in zip(range(4), text.replace(':', '')):
            glyph(ch, DIGIT_SLOTS[slot])
    return m


def scene(pose=None, night=False, clock=None, clock_shake=0, lamp=False, **kw):
    m = Y.yard(pose, night=night, **kw)
    if clock is not None or clock_shake:
        add_clock(m, clock if clock is not None else '', night, clock_shake)
    return m


def build(outdir, W=640, H=320):
    os.makedirs(outdir, exist_ok=True)
    for f in os.listdir(outdir):
        os.remove(os.path.join(outdir, f))
    sleep = {'eyes': 'sleep', 'lying': True}
    bases = {
        'day': Y.render(scene({}), W, H),
        'night': Y.render(scene(sleep, night=True), W, H, night=True),
        'day_clock': Y.render(scene({}, clock=''), W, H),
        'night_clock': Y.render(scene(sleep, night=True, clock=''), W, H, night=True),
    }
    total = 0
    for name, im in bases.items():
        path = os.path.join(outdir, name + '.webp')
        im.convert('RGB').save(path, quality=82, method=6)
        total += os.path.getsize(path)
    lines = []

    def parts(mask, cell=12):
        """Rectangles round the changed areas: changed cells of a grid, joined where they touch."""
        gh, gw = (H + cell - 1) // cell, (W + cell - 1) // cell
        g = np.zeros((gh, gw), dtype=bool)
        ys, xs = np.nonzero(mask)
        g[ys // cell, xs // cell] = True
        seen = np.zeros_like(g)
        boxes = []
        for cy0 in range(gh):
            for cx0 in range(gw):
                if not g[cy0, cx0] or seen[cy0, cx0]:
                    continue
                stack = [(cy0, cx0)]
                seen[cy0, cx0] = True
                y0 = y1 = cy0
                x0 = x1 = cx0
                while stack:
                    cy, cx = stack.pop()
                    y0, y1, x0, x1 = min(y0, cy), max(y1, cy), min(x0, cx), max(x1, cx)
                    for dy in (-1, 0, 1):
                        for dx in (-1, 0, 1):
                            ny, nx = cy + dy, cx + dx
                            if 0 <= ny < gh and 0 <= nx < gw and g[ny, nx] and not seen[ny, nx]:
                                seen[ny, nx] = True
                                stack.append((ny, nx))
                boxes.append((x0 * cell, y0 * cell, min(W, (x1 + 1) * cell), min(H, (y1 + 1) * cell)))
        return boxes

    file_no = 0

    def cut(i, name, base, im):
        nonlocal total, file_no
        a = np.asarray(im.convert('RGB')).astype(int)
        b = np.asarray(bases[base].convert('RGB')).astype(int)
        mask = np.abs(a - b).sum(axis=2) > 18
        boxes = parts(mask) or [(0, 0, 2, 2)]
        for x0, y0, x1, y1 in boxes:
            path = os.path.join(outdir, '%03d.webp' % file_no)
            im.convert('RGB').crop((x0, y0, x1, y1)).save(path, quality=78, method=6)
            total += os.path.getsize(path)
            lines.append('%d %d %s %s %d %d %d %d' % (file_no, i, name, base, x0, y0, x1 - x0, y1 - y0))
            file_no += 1
        print(i, name, len(boxes), 'parts', flush=True)

    i = 0
    for name, base, args in Y.widget_frames():
        if name == 'startle':                                  # the ringing clock is only there when the clock is on
            base = 'day_clock'
            args = dict(args, clock='')
        night, lamp = args.get('night', False), args.get('lamp', False)
        cut(i, name, base, Y.render(scene(**args), W, H, night=night, lamp=lamp))
        if not base.endswith('_clock'):
            # the same frame again with the alarm clock in the yard: a cut-out made on the clock-less
            # background would paint the clock away wherever it overlaps it
            cut(i, name, base + '_clock', Y.render(scene(**dict(args, clock='')), W, H, night=night, lamp=lamp))
        i += 1
    for night in (False, True):
        base = 'night_clock' if night else 'day_clock'
        pose = sleep if night else {}
        for slot, values in enumerate(('012', '0123456789', '012345', '0123456789')):
            for ch in values:
                cut(i, 'd%d%s' % (slot, ch), base, Y.render(scene(pose, night=night, clock='s%d:%s' % (slot, ch)), W, H, night=night))
                i += 1
    open(os.path.join(outdir, 'index.txt'), 'w').write('\n'.join(lines) + '\n')
    print('bytes', total)


if __name__ == '__main__':
    if sys.argv[1] == 'check':
        from PIL import Image
        a = Y.render(scene({}, clock='16:47'), 720, 360)
        b = Y.render(scene({'eyes': 'sleep', 'lying': True}, night=True, clock='03:58'), 720, 360, night=True)
        o = Image.new('RGB', (720, 726), (60, 60, 60))
        o.paste(a.convert('RGB'), (0, 0))
        o.paste(b.convert('RGB'), (0, 366))
        o.save(sys.argv[2])
    else:
        build(sys.argv[1])

"""Two ideas for a 3D clock in the yard: big voxel digits standing behind the cat, or a little voxel alarm clock."""
import sys
import yard as Y
from voxel2 import Model

F5 = {  # 3 x 5 digits
    '0': ['XXX', 'X.X', 'X.X', 'X.X', 'XXX'], '1': ['.X.', 'XX.', '.X.', '.X.', 'XXX'], '2': ['XXX', '..X', 'XXX', 'X..', 'XXX'],
    '3': ['XXX', '..X', 'XXX', '..X', 'XXX'], '4': ['X.X', 'X.X', 'XXX', '..X', '..X'], '5': ['XXX', 'X..', 'XXX', '..X', 'XXX'],
    '6': ['XXX', 'X..', 'XXX', 'X.X', 'XXX'], '7': ['XXX', '..X', '..X', '..X', '..X'], '8': ['XXX', 'X.X', 'XXX', 'X.X', 'XXX'],
    '9': ['XXX', 'X.X', 'XXX', '..X', 'XXX'], ':': ['.', 'X', '.', 'X', '.'],
}


def digits(m, text, x0, y, ztop, col, scale=1, depth=1):
    x = x0
    for ch in text:
        g = F5[ch]
        for r, line in enumerate(g):
            for c, px in enumerate(line):
                if px == 'X':
                    for sx in range(scale):
                        for sz in range(scale):
                            for d in range(depth):
                                m.put(x + c * scale + sx, y - d, ztop - r * scale - sz, col)
        x += (len(g[0]) + 1) * scale


def billboard(night):
    """A: the time as big voxel digits floating high behind the island, above the cat's head."""
    m = Y.yard({'eyes': 'sleep', 'lying': True} if night else {}, night=night)
    digits(m, '16:47', 13, 3, 7 + 44, '#F4F4F5' if not night else '#BFD0FF', scale=2, depth=2)
    return m


def alarm(night):
    """B: a wider red alarm clock at the front left; the yarn moves over."""
    m = Y.yard({'eyes': 'sleep', 'lying': True} if night else {}, night=night, ball=(30.5, 30.5, 0.0))
    x0, y0, z0 = 5, 22, 8
    m.box(x0, y0, z0, x0 + 21, y0 + 4, z0 + 8, '#E8463A')
    m.box(x0 + 1, y0 + 4, z0 + 1, x0 + 20, y0 + 4, z0 + 7, '#1B1B22')
    m.box(x0 + 2, y0 + 1, z0 + 9, x0 + 3, y0 + 2, z0 + 9, '#C9C9D1')
    m.box(x0 + 18, y0 + 1, z0 + 9, x0 + 19, y0 + 2, z0 + 9, '#C9C9D1')
    digits(m, '16:47', x0 + 2, y0 + 4, z0 + 6, '#7CFFB2' if not night else '#FFB070')
    return m


if __name__ == '__main__':
    from PIL import Image
    ims = [Y.render(billboard(False), 720, 360), Y.render(billboard(True), 720, 360, night=True),
           Y.render(alarm(False), 720, 360), Y.render(alarm(True), 720, 360, night=True)]
    o = Image.new('RGB', (1446, 726), (60, 60, 60))
    for i, im in enumerate(ims):
        o.paste(im.convert('RGB'), ((i % 2) * 726, (i // 2) * 366))
    o.save(sys.argv[1])

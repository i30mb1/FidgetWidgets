"""The self-checks and the composed still, built ONLY from export_<s>/*.png and export_<s>/meta.json (as the phone will).
Adapted from docs/mockups/paper-runner/tools/checks.py.   python tools/checks.py a   /   python tools/checks.py b
All outputs go to export_<s>/ (mock.png) and export_<s>/shots/.

  export/mock.png        the whole scene, 1560x780
  shots/tile_check.png   every strip twice side by side (half size) + the seams at 100 %
  shots/poses.png        the puppet assembled from its parts: 8 run phases, a jump, a crash
  shots/game_check.png   520x260 (1 px per unit) and the same at 2x with the collision boxes
  shots/fringe.png       every free sprite over a light and a dark backdrop, 2x
"""
import json, math, os, sys
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
STYLE = sys.argv[1]
OUT = os.path.join(ROOT, 'export_' + STYLE); SHOTS = os.path.join(OUT, 'shots')
PAPER = {'a': (92, 92, 98, 255), 'b': (96, 74, 150, 255)}[STYLE]          # backdrop of the check sheets
os.makedirs(SHOTS, exist_ok=True)
M = json.load(open(os.path.join(OUT, 'meta.json')))
FW, FH, GY = M['frame'], M['frame'] // 2, M['groundY']
S = {}


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    dst.alpha_composite(src, (int(round(x)), int(round(y)))) if 0 <= x and 0 <= y else dst.paste(Image.alpha_composite(dst.crop((int(round(x)), int(round(y)), int(round(x)) + src.width, int(round(y)) + src.height)), src), (int(round(x)), int(round(y))))


def rot_about(layer_size, sprite, at, pivot, deg):
    """sprite pasted so its `pivot` sits at `at` on an empty layer, turned by deg (counter-clockwise) about it."""
    L = Image.new('RGBA', layer_size, (0, 0, 0, 0))
    over(L, sprite, at[0] - pivot[0], at[1] - pivot[1])
    return L.rotate(deg, resample=Image.BICUBIC, center=at) if deg else L


def puppet(pose, ouch=False, size=(520, 520), feet=(260, 400)):
    """pose: lean, leg_back, leg_front, arm_back, arm_front in degrees (+ = swings forward, to the right)."""
    P = M['puppet']
    T = (feet[0] - P['torso']['feetX'], feet[1] - P['torso']['feetY'])                 # the torso sprite's top-left
    hip = ((P['leg_back']['ax'] + P['leg_front']['ax']) / 2 + T[0], (P['leg_back']['ay'] + P['leg_front']['ay']) / 2 + T[1])
    lean = pose.get('lean', 0)

    def joint(n):                                                                        # where the brad is now
        ax, ay = P[n]['ax'] + T[0], P[n]['ay'] + T[1]
        if n.startswith('arm') and lean:
            a = math.radians(lean); dx, dy = ax - hip[0], ay - hip[1]                    # the torso leans clockwise by `lean`
            ax, ay = hip[0] + dx * math.cos(a) - dy * math.sin(a), hip[1] + dx * math.sin(a) + dy * math.cos(a)
        return ax, ay

    out = Image.new('RGBA', size, (0, 0, 0, 0))
    limb = lambda n: rot_about(size, spr(n), joint(n), (P[n]['px'], P[n]['py']), pose.get(n, 0))
    out.alpha_composite(limb('arm_back')); out.alpha_composite(limb('leg_back'))
    body = Image.new('RGBA', size, (0, 0, 0, 0)); over(body, spr('torso'), *T)
    if ouch and 'face_ouch' in P:
        over(body, spr('face_ouch'), T[0] + P['face_ouch']['ax'], T[1] + P['face_ouch']['ay'])
    out.alpha_composite(body.rotate(-lean, resample=Image.BICUBIC, center=hip) if lean else body)
    out.alpha_composite(limb('leg_front')); out.alpha_composite(limb('arm_front'))
    return out


def run_pose(ph):
    s = math.sin(ph)
    return {'lean': 6, 'leg_front': 35 * s, 'leg_back': -35 * s, 'arm_front': -35 * s, 'arm_back': 35 * s}


JUMP = {'lean': 4, 'leg_front': 50, 'leg_back': -20, 'arm_front': 150, 'arm_back': -140}


def place_puppet(dst, pup, x, feet=(260, 400), y=GY):
    over(dst, pup, x - feet[0], y - feet[1])


def strip(dst, n, off=0):
    s, y = spr(n), M['strips'][n]['y']
    for k in (-1, 0, 1):
        x = (off % FW) + k * FW
        if x < FW and x + FW > 0:
            c = s.crop((max(0, -x), 0, min(FW, FW - x), s.height))
            dst.alpha_composite(c, (max(0, x), y))


def bird(dst, x, low_y, wing=0):
    B, Wg = M['obstacles']['bird_body'], M['obstacles']['bird_wing']
    tl = (x - B['cx'], low_y - spr('bird_body').height + 1)
    L = rot_about(dst.size, spr('bird_wing'), (tl[0] + Wg['ax'], tl[1] + Wg['ay']), (Wg['px'], Wg['py']), wing)
    over(dst, spr('bird_body'), *tl); dst.alpha_composite(L)


def obstacle(dst, n, x):
    o = M['obstacles'][n]
    over(dst, spr(n), x - o['bx'], GY - o['by'])


def shadow(dst, x, k=1.0):
    s = spr('runner_shadow')
    over(dst, s, x - s.width / 2 + 4, GY - s.height / 2 + 5)


def scene(offs=(0, 0, 0, 0)):
    im = Image.new('RGBA', (FW, FH)); im.paste(spr('sky').convert('RGBA'))
    return im


# ---- mock ----------------------------------------------------------------------------------------------------------
im = scene()
over(im, spr('cloud_b'), 1010, 96)
strip(im, 'far', 0)
over(im, spr('cloud_a'), 250, 60)
strip(im, 'mid', 0); strip(im, 'ground', 0)
obstacle(im, 'ob_tall', 330 * 3)
bird(im, 452 * 3, GY - 62 * 3, wing=-8)
over(im, spr('dust'), 110 * 3 - 96, GY - 30)
shadow(im, 110 * 3)
place_puppet(im, puppet(run_pose(math.radians(60))), 110 * 3, y=GY - 4)
strip(im, 'front', 0)
im.convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)

# ---- tile check -----------------------------------------------------------------------------------------------------
rows, seams = [], []
for n in ('far', 'mid', 'ground', 'front'):
    s = spr(n)
    two = Image.new('RGBA', (FW * 2, s.height), PAPER); two.alpha_composite(s, (0, 0)); two.alpha_composite(s, (FW, 0))
    rows.append(two.resize((FW, s.height // 2), Image.LANCZOS)); seams.append(two.crop((FW - 390, 0, FW + 390, min(s.height, 330))))
H = sum(r.height for r in rows) + sum(s.height for s in seams) + 10 * 9
sheet = Image.new('RGB', (FW, H), (60, 60, 70)); d = ImageDraw.Draw(sheet); y = 6
for r in rows:
    sheet.paste(r.convert('RGB'), (0, y)); d.line([(FW // 2, y - 5), (FW // 2, y - 1)], fill=(255, 60, 60), width=3); y += r.height + 10
for i, s in enumerate(seams):
    sheet.paste(s.convert('RGB'), (i % 2 * 780, y)); d.line([(i % 2 * 780 + 390, y - 5), (i % 2 * 780 + 390, y - 1)], fill=(255, 60, 60), width=3)
    if i % 2:
        y += max(seams[i].height, seams[i - 1].height) + 10
sheet.crop((0, 0, FW, y)).save(os.path.join(SHOTS, 'tile_check.png'), optimize=True)

# ---- poses -----------------------------------------------------------------------------------------------------------
cell, base = 190, 250
poses = Image.new('RGBA', (cell * 10, 300), PAPER); d = ImageDraw.Draw(poses)
d.line([(0, base), (cell * 10, base)], fill=(150, 120, 100, 255), width=2)
for i in range(8):
    place_puppet(poses, puppet(run_pose(i * math.pi / 4)), i * cell + 90, y=base)
place_puppet(poses, puppet(JUMP), 8 * cell + 90, y=base - 46)
lying = puppet({}, ouch=True).rotate(-90, resample=Image.BICUBIC, center=(260, 400))
bb = lying.getbbox(); lying = lying.crop(bb)
over(poses, lying, 9 * cell + 90 - lying.width // 2, base - lying.height + 4)
poses.convert('RGB').save(os.path.join(SHOTS, 'poses.png'), optimize=True)

# ---- game check ------------------------------------------------------------------------------------------------------
im = scene(); strip(im, 'far'); strip(im, 'mid'); strip(im, 'ground')
BOX = {'ob_small': (200, 26, 28), 'ob_tall': (270, 26, 46), 'ob_wide': (350, 60, 28)}
for n, (x, w, h) in BOX.items():
    obstacle(im, n, x * 3)
bird(im, 455 * 3, GY - 62 * 3)
shadow(im, 110 * 3); place_puppet(im, puppet({}), 110 * 3)
strip(im, 'front')
small = im.resize((520, 260), Image.LANCZOS)
big = im.resize((1040, 520), Image.LANCZOS); d = ImageDraw.Draw(big)
for n, (x, w, h) in BOX.items():
    d.rectangle([(x - w / 2) * 2, (206 - h) * 2, (x + w / 2) * 2, 206 * 2], outline=(255, 0, 200, 255))
d.rectangle([(455 - 20) * 2, (206 - 62 - 22) * 2, (455 + 20) * 2, (206 - 62) * 2], outline=(255, 0, 200, 255))
d.rectangle([(110 - 13) * 2, (206 - 54) * 2, (110 + 13) * 2, 206 * 2], outline=(0, 120, 255, 255))
d.line([(0, 206 * 2), (1040, 206 * 2)], fill=(255, 255, 0, 120))
gc = Image.new('RGB', (1040, 260 + 520 + 10), (40, 40, 48)); gc.paste(small.convert('RGB'), (0, 0)); gc.paste(big.convert('RGB'), (0, 270))
gc.save(os.path.join(SHOTS, 'game_check.png'), optimize=True)

# ---- fringe ----------------------------------------------------------------------------------------------------------
names = ['torso', 'arm_back', 'arm_front', 'leg_back', 'leg_front', 'face_ouch', 'runner_shadow', 'ob_small', 'ob_tall', 'ob_wide', 'bird_body', 'bird_wing', 'plane', 'dust', 'star', 'scrap', 'cloud_a', 'cloud_b']
W = sum(spr(n).width + 12 for n in names) + 12; Hh = max(spr(n).height for n in names) + 24
fr = Image.new('RGBA', (W, Hh * 2), (244, 240, 230, 255)); ImageDraw.Draw(fr).rectangle([0, Hh, W, Hh * 2], fill=(34, 34, 48, 255))
x = 12
for n in names:
    for r in (0, 1):
        fr.alpha_composite(spr(n), (x, r * Hh + 12))
    x += spr(n).width + 12
fr = fr.resize((fr.width * 2, fr.height * 2), Image.LANCZOS)
fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('checks written')

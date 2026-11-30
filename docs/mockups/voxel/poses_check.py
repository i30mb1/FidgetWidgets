import sys
sys.argv = ['x', 'none']
import yard as Y
import yard_clock as YC
from PIL import Image, ImageDraw
names = ['belly', 'tail', 'startle', 'lamp', 'butterfly', 'nap', 'wash', 'yawn', 'flycatch', 'want_fish', 'want_yarn', 'want_pillow']
seen = {}
for name, base, args in Y.widget_frames():
    if name in names and name not in seen:
        seen[name] = args
picks = []
for n in names:
    args = dict(seen[n])
    if n == 'startle':
        args['clock'] = ''
    lamp = args.pop('lamp', False) if 'lamp' in args else False
    picks.append((n, YC.scene(**args), lamp))
o = Image.new('RGB', (4 * 364, 3 * 196), (60, 60, 60))
for i, (n, m, lamp) in enumerate(picks):
    im = Y.render(m, 360, 180, lamp=lamp).convert('RGB')
    ImageDraw.Draw(im).text((6, 4), n, fill=(255, 255, 255))
    o.paste(im, ((i % 4) * 364, (i // 4) * 196))
o.save(sys.argv[-1] if len(sys.argv) > 2 else r'C:/Users/eug79/AppData/Local/Temp/claude/7fedd476956ec41f/88e13d56-5f8f-4d8d-bca9-306011c18b76/scratchpad/poses2.png')

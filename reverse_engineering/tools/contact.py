import sys, os, re
from PIL import Image, ImageDraw
src, out, pat = sys.argv[1], sys.argv[2], re.compile(sys.argv[3])
maxw = int(sys.argv[4]) if len(sys.argv) > 4 else 1600
files = sorted([f for f in os.listdir(src) if pat.search(f)], key=lambda s: [int(t) if t.isdigit() else t for t in re.split(r'(\d+)', s)])
ims = [(f, Image.open(os.path.join(src, f)).convert('RGBA')) for f in files]
x = y = rowh = 0; pos = []
for f, im in ims:
    w, h = im.size
    if x + w > maxw: x = 0; y += rowh + 14; rowh = 0
    pos.append((x, y)); x += w + 6; rowh = max(rowh, h)
H = y + rowh + 14
sheet = Image.new('RGBA', (maxw, H), (190, 230, 240, 255))
d = ImageDraw.Draw(sheet)
for (f, im), (px, py) in zip(ims, pos):
    sheet.alpha_composite(im, (px, py + 12)); d.text((px, py), f[:-4][-14:], fill=(0, 0, 0, 255))
sheet.convert('RGB').save(out)
print(len(ims), sheet.size)

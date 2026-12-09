"""Re-flow a menu button's two-line label ("HIGH" / "SCORES") onto one line so it matches the
single-line labels of the other main-menu buttons (same glyph size and baseline). Pure pixel
re-arrangement of the rendered SWF art; the orb is untouched. Updates the manifest's w/h/ax.
Usage: one_line_label.py <manifest> <name> [<rendered dir>]   (run after SwfRender)"""
import os, sys
import numpy as np
from PIL import Image

man, name = sys.argv[1], sys.argv[2]
ren = sys.argv[3] if len(sys.argv) > 3 else os.path.join(os.path.dirname(man), 'rendered')

def bands(mask):
    out, start = [], None
    for i, v in enumerate(mask):
        if v and start is None: start = i
        if not v and start is not None: out.append((start, i)); start = None
    if start is not None: out.append((start, len(mask)))
    return out

lines = open(man).read().splitlines()
for k, line in enumerate(lines):
    t = line.split()
    if len(t) < 7 or t[0] != name: continue
    idx = int(t[1]); ax, ay = float(t[4]), float(t[5])
    path = os.path.join(ren, f'{name}_{idx}.png')
    im = Image.open(path).convert('RGBA'); a = np.asarray(im)[..., 3] > 20
    rb = bands(a.any(axis=1))
    if len(rb) != 3: print('skip', path, rb); continue
    orb, l1, l2 = rb
    def cols(r):
        c = np.flatnonzero(a[r[0]:r[1]].any(axis=0)); return int(c[0]), int(c[-1]) + 1
    oc = cols(orb); cx = (oc[0] + oc[1]) / 2
    c1, c2 = cols(l1), cols(l2)
    w1, w2 = c1[1] - c1[0], c2[1] - c2[0]
    gap = int(round((l1[1] - l1[0]) * 0.35))
    W = w1 + gap + w2
    left = int(round(cx - W / 2)); pad = max(0, -left)
    nw = max(im.width + pad, left + pad + W + pad)
    nh = l1[1] + (l1[1] - l1[0]) // 8
    out = Image.new('RGBA', (nw, nh), (0, 0, 0, 0))
    out.alpha_composite(im.crop((0, 0, im.width, l1[0])), (pad, 0))
    out.alpha_composite(im.crop((c1[0], l1[0], c1[1], l1[1])), (left + pad, l1[0]))
    out.alpha_composite(im.crop((c2[0], l2[0], c2[1], l2[1])), (left + pad + w1 + gap, l1[0]))
    out.save(path)
    t[2], t[3], t[4] = str(nw), str(nh), '%.3f' % (ax + pad)
    lines[k] = ' '.join(t)
    print(path, im.size, '->', out.size, 'pad', pad)
open(man, 'w').write('\n'.join(lines) + '\n')

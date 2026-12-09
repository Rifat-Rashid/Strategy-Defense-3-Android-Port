"""Extend rendered menu backgrounds sideways (and upwards) so they fill wide phone screens.

The SWF art only covers roughly the 800x600 stage. Transparent margins are filled by
continuing the outermost fully-covered column of each row (wall bands on the left, sky on
the right) and the topmost covered row of each column; the original art is then composited
on top, so everything drawn by the SWF (e.g. silhouettes past the stage edge) is kept.
Usage: extend_menus.py <png>...   (files are rewritten in place)
"""
import sys
import numpy as np
from PIL import Image

def extend(path):
    src = np.asarray(Image.open(path).convert('RGBA')).astype(np.float32)
    h, w, _ = src.shape
    op = src[..., 3] >= 255
    base = src.copy()
    # vertical: rows above the art's top edge copy the first fully covered row
    rows = np.flatnonzero(op.mean(axis=1) >= 0.5)
    ytop = int(rows[0]) + 2
    if ytop > 2:
        for x in range(w):
            if op[ytop, x]:
                base[:ytop, x] = src[ytop, x]
    op2 = base[..., 3] >= 255
    cover = op2.mean(axis=0)
    cols = np.flatnonzero(cover >= 0.97)
    xl, xr = int(cols[0]) + 2, int(cols[-1]) - 2
    def lum(c):
        return 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]
    pl = pr = None
    left_ok = xl <= w * 0.3   # a clean column exists outside the stage, else follow each row's edge
    right_ok = xr >= w * 0.7
    for y in range(h):
        if not left_ok:
            r = np.flatnonzero(op2[y, :w // 2])
            xl = int(r[0]) + 1 if r.size else xl
        if not right_ok:
            r = np.flatnonzero(op2[y, w // 2:])
            xr = w // 2 + int(r[-1]) - 1 if r.size else xr
        cl, cr = base[y, xl].copy(), base[y, xr].copy()
        # never streak an outline: dark edge pixels repeat the previous row's colour
        if pl is not None and lum(cl) < 45: cl = pl
        if pr is not None and lum(cr) < 45: cr = pr
        base[y, :xl] = cl
        base[y, xr + 1:] = cr
        pl, pr = cl, cr
    base[..., 3] = 255
    # original art over the extended base
    a = src[..., 3:4] / 255.0
    out = base.copy()
    out[..., :3] = src[..., :3] * a + base[..., :3] * (1 - a)
    out[..., :3] = np.where(op2[..., None], base[..., :3], out[..., :3])
    Image.fromarray(out.clip(0, 255).astype(np.uint8)).save(path)
    print(path, 'cols', xl, xr)

for p in sys.argv[1:]:
    extend(p)

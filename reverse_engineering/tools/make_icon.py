"""Build the launcher icons from the rendered shield emblem (SWF shape #1690, see jobs_icon.txt).

Writes adaptive-icon layers (foreground / background / monochrome) and legacy square + round icons
for mdpi..xxxhdpi into app/src/main/res, plus a 512x512 Play Store icon.
Usage: make_icon.py <icon_shield_0.png> <res dir> <play store png>
"""
import os
import sys
from PIL import Image, ImageDraw

src, res, store = sys.argv[1], sys.argv[2], sys.argv[3]
im = Image.open(src).convert('RGBA')
shield = im.crop(im.getbbox())


def background(n):
    """vertical gradient from the menu sky blue to a deep slate"""
    out = Image.new('RGBA', (n, n))
    top, bot = (120, 160, 185), (34, 52, 72)
    d = ImageDraw.Draw(out)
    for y in range(n):
        t = y / (n - 1)
        d.line([(0, y), (n, y)], fill=tuple(int(top[k] + (bot[k] - top[k]) * t) for k in range(3)) + (255,))
    return out


def foreground(n, frac):
    out = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    h = int(n * frac)
    w = int(shield.width * h / shield.height)
    out.alpha_composite(shield.resize((w, h), Image.LANCZOS), ((n - w) // 2, (n - h) // 2))
    return out


for name, k in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}.items():
    d = os.path.join(res, 'mipmap-' + name)
    os.makedirs(d, exist_ok=True)
    a = int(108 * k)  # adaptive layers are 108dp, content kept inside the 66dp safe zone
    fg = foreground(a, 0.56)
    fg.save(os.path.join(d, 'ic_launcher_foreground.webp'), lossless=True)
    background(a).save(os.path.join(d, 'ic_launcher_background.webp'), lossless=True)
    mono = Image.new('RGBA', (a, a), (255, 255, 255, 0))
    mono.putalpha(fg.split()[3])
    mono.save(os.path.join(d, 'ic_launcher_monochrome.webp'), lossless=True)
    n = int(48 * k)
    legacy = background(n)
    legacy.alpha_composite(foreground(n, 0.78))
    for fname, shape in (('ic_launcher.webp', 'rounded'), ('ic_launcher_round.webp', 'circle')):
        mask = Image.new('L', (n, n), 0)
        if shape == 'circle':
            ImageDraw.Draw(mask).ellipse([0, 0, n - 1, n - 1], fill=255)
        else:
            ImageDraw.Draw(mask).rounded_rectangle([0, 0, n - 1, n - 1], radius=n // 6, fill=255)
        out = Image.new('RGBA', (n, n), (0, 0, 0, 0))
        out.paste(legacy, (0, 0), mask)
        out.save(os.path.join(d, fname), lossless=True)

os.makedirs(os.path.dirname(store), exist_ok=True)
p = background(512)
p.alpha_composite(foreground(512, 0.78))
p.convert('RGB').save(store)
print('icons written to', res)

"""Write plain placeholder launcher icons so CI can build without the generated art.

The real icons are rendered from the original game by reverse_engineering/tools/make_icon.py and are
not in the repository, but the manifest and mipmap-anydpi-v26 reference them, so resource linking needs
files with those names. Never commit the output.
Usage: python3 .github/scripts/placeholder_icons.py app/src/main/res
"""
import os
import struct
import sys
import zlib


def png(path, size, rgba, radius):
    """A disc of the given colour and radius (fraction of the size) on a transparent square.

    The transparent margin satisfies lint's IconLauncherShape; distinct radii keep IconDuplicates quiet.
    """
    c, r2 = (size - 1) / 2, (radius * size) ** 2
    clear = bytes((0, 0, 0, 0))
    fill = bytes(rgba)
    rows = []
    for y in range(size):
        row = b"".join(fill if (x - c) ** 2 + (y - c) ** 2 <= r2 else clear for x in range(size))
        rows.append(b"\x00" + row)

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n")
        f.write(chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)))
        f.write(chunk(b"IDAT", zlib.compress(b"".join(rows))))
        f.write(chunk(b"IEND", b""))


ICONS = (
    # name, size in dp, colour, disc radius as a fraction of the size
    ("ic_launcher", 48, (60, 90, 120, 255), 0.42),
    ("ic_launcher_round", 48, (60, 90, 120, 255), 0.46),
    ("ic_launcher_foreground", 108, (200, 40, 40, 255), 0.25),
    ("ic_launcher_background", 108, (60, 90, 120, 255), 0.48),
    ("ic_launcher_monochrome", 108, (255, 255, 255, 255), 0.22),
)

res = sys.argv[1]
for density, k in {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}.items():
    d = os.path.join(res, "mipmap-" + density)
    os.makedirs(d, exist_ok=True)
    for name, size, colour, radius in ICONS:
        png(os.path.join(d, name + ".png"), int(size * k), colour, radius)
print("placeholder icons written to", res)

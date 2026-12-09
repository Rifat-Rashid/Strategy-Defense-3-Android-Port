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


def png(path, size, rgba):
    raw = b"".join(b"\x00" + bytes(rgba) * size for _ in range(size))

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n")
        f.write(chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)))
        f.write(chunk(b"IDAT", zlib.compress(raw)))
        f.write(chunk(b"IEND", b""))


res = sys.argv[1]
for density, k in {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}.items():
    d = os.path.join(res, "mipmap-" + density)
    os.makedirs(d, exist_ok=True)
    for name, size, colour in (("ic_launcher", 48, (60, 90, 120, 255)),
                               ("ic_launcher_round", 48, (60, 90, 120, 255)),
                               ("ic_launcher_foreground", 108, (200, 40, 40, 255)),
                               ("ic_launcher_background", 108, (60, 90, 120, 255)),
                               ("ic_launcher_monochrome", 108, (255, 255, 255, 255))):
        png(os.path.join(d, name + ".png"), int(size * k), colour)
print("placeholder icons written to", res)

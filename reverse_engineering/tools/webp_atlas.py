"""Convert TexturePacker PNG pages to lossless WebP (bit-exact, incl. RGB under alpha 0) and
point game.atlas at them. Run after TexturePacker. Decoded at runtime by gfx/WebpTextureData."""
import os, sys, re
from PIL import Image, ImageChops
d = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..', 'app', 'src', 'main', 'assets', 'atlas')
atlas = os.path.join(d, 'game.atlas')
text = open(atlas).read()
before = after = 0
for png in sorted(re.findall(r'^(\S+\.png)$', text, re.M)):
    src = os.path.join(d, png)
    dst = src[:-4] + '.webp'
    im = Image.open(src).convert('RGBA')
    im.save(dst, lossless=True, exact=True, quality=100, method=6)
    back = Image.open(dst).convert('RGBA')
    if ImageChops.difference(im, back).getbbox() is not None:
        sys.exit('not lossless: ' + png)
    before += os.path.getsize(src); after += os.path.getsize(dst)
    os.remove(src)
    text = re.sub(r'^' + re.escape(png) + r'$', png[:-4] + '.webp', text, flags=re.M)
open(atlas, 'w').write(text)
print('atlas pages %.2f MB -> %.2f MB (lossless, verified)' % (before / 1e6, after / 1e6))

"""Dedupe rendered frames, stage them for TexturePacker and write sprites.json (anchors)."""
import os, sys, json, hashlib, shutil
from PIL import Image
RE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REN = os.path.join(RE, 'assets', 'rendered')
APP = os.path.join(os.path.dirname(RE), 'app', 'src', 'main', 'assets')
STAGE = os.path.join(RE, 'assets', 'pack_stage')
shutil.rmtree(STAGE, ignore_errors=True); os.makedirs(STAGE)
shutil.rmtree(os.path.join(APP, 'ui'), ignore_errors=True)
os.makedirs(os.path.join(APP, 'ui'), exist_ok=True)
os.makedirs(os.path.join(APP, 'data'), exist_ok=True)
entries = {}
for mf in ('rendered_manifest.txt', 'rendered_fix.txt', 'rendered_bars.txt', 'rendered_menu2.txt', 'rendered_menu3.txt', 'rendered_dialog.txt'):
    p = os.path.join(RE, 'assets', mf)
    if not os.path.exists(p): continue
    seen_in_this = set()
    for line in open(p):
        t = line.split()
        if len(t) < 7: continue
        name, idx = t[0], int(t[1])
        if mf != 'rendered_manifest.txt' and name not in seen_in_this:
            entries.pop(name, None); seen_in_this.add(name)
        entries.setdefault(name, {})[idx] = (int(t[2]), int(t[3]), float(t[4]), float(t[5]), float(t[6]))
UI = ('menu_', 'pause_bg')
sprites, hashes, nregions = {}, {}, 0
for name in sorted(entries):
    frames = entries[name]
    if any(not os.path.exists(os.path.join(REN, f'{name}_{i}.png')) for i in frames):
        print('skip stale', name); continue
    out = []
    for idx in sorted(frames):
        w, h, ax, ay, zoom = frames[idx]
        fn = f'{name}_{idx}.png'
        src = os.path.join(REN, fn)
        if name.startswith(UI):
            im = Image.open(src)
            key = f'{name}_{idx}'
            if im.mode == 'RGBA' and im.getextrema()[3][0] == 255 or name.startswith('menu_'):
                # opaque full-screen art: lossy WebP q80 (~43 dB PSNR, see docs/ASSET_PIPELINE_OPTIMIZATION.md)
                im.convert('RGB').save(os.path.join(APP, 'ui', key + '.webp'), quality=80, method=6)
                out.append({'file': 'ui/' + key + '.webp', 'ax': ax, 'ay': ay, 'w': w, 'h': h})
            else:
                im.save(os.path.join(APP, 'ui', key + '.webp'), lossless=True, exact=True, quality=100, method=6)
                out.append({'file': 'ui/' + key + '.webp', 'ax': ax, 'ay': ay, 'w': w, 'h': h})
            sprites[name] = {'zoom': zoom, 'frames': out}
            continue
        data = open(src, 'rb').read()
        im = Image.open(src).convert('RGBA')
        hsh = hashlib.sha1(im.tobytes() + bytes(str(im.size), 'ascii')).hexdigest()
        key = hashes.get((hsh, round(ax, 2), round(ay, 2)))
        if key is None:
            key = f'{name}__{idx}'
            hashes[(hsh, round(ax, 2), round(ay, 2))] = key
            shutil.copy(src, os.path.join(STAGE, key + '.png'))
            nregions += 1
        out.append({'r': key, 'ax': ax, 'ay': ay, 'w': w, 'h': h})
    sprites[name] = {'zoom': frames[min(frames)][4], 'frames': out}
json.dump(sprites, open(os.path.join(APP, 'data', 'sprites.json'), 'w'), separators=(',', ':'))
json.dump({'maxWidth': 2048, 'maxHeight': 2048, 'paddingX': 2, 'paddingY': 2, 'duplicatePadding': True,
           'edgePadding': True, 'stripWhitespaceX': False, 'stripWhitespaceY': False, 'filterMin': 'Linear',
           'filterMag': 'Linear', 'useIndexes': False, 'combineSubdirectories': True, 'fast': False,
           'pot': True}, open(os.path.join(STAGE, 'pack.json'), 'w'))
print('anims', len(sprites), 'unique regions', nregions)

"""Copy the sounds the game uses and the HUD font out of the JPEXS exports into the app's assets.

Sounds are matched by character id from reports/audio_manifest.json (only entries with
usedByGame) and written as <linkage name>.mp3, which is the name AudioManager plays.
The HUD font is the SWF's embedded Trebuchet MS (DefineFont2 #893).
Usage: copy_audio_fonts.py <work dir with sound/ and font/> <audio_manifest.json> <app assets dir>
"""
import glob
import json
import os
import re
import shutil
import sys

work, manifest, assets = sys.argv[1], sys.argv[2], sys.argv[3]
audio_dir = os.path.join(assets, 'audio')
font_dir = os.path.join(assets, 'fonts')
shutil.rmtree(audio_dir, ignore_errors=True)
os.makedirs(audio_dir)
os.makedirs(font_dir, exist_ok=True)

exported = {}
for f in glob.glob(os.path.join(work, 'sound', '**', '*.mp3'), recursive=True):
    m = re.match(r'(\d+)', os.path.basename(f))
    if m:
        exported[int(m.group(1))] = f

copied = 0
for e in json.load(open(manifest, encoding='utf-8')):
    if not e.get('usedByGame'):
        continue
    src = exported.get(e['charId'])
    if src is None:
        sys.exit('sound %s (id %d) was not exported' % (e['name'], e['charId']))
    shutil.copyfile(src, os.path.join(audio_dir, e['file']))
    copied += 1
print('audio: %d files' % copied)

fonts = glob.glob(os.path.join(work, 'font', '**', '893*.ttf'), recursive=True)
if not fonts:
    sys.exit('HUD font 893 was not exported')
shutil.copyfile(fonts[0], os.path.join(font_dir, 'hud.ttf'))
print('font: hud.ttf')

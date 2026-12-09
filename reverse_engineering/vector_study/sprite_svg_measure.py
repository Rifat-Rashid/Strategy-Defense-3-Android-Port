import os,re,zlib,json,glob,io,time,numpy as np
from PIL import Image
import resvg_py
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
sp=json.load(open('../../app/src/main/assets/data/sprites.json'))
rs={r[0]:r for r in json.load(open('region_study.json'))}   # name,w,h,rgbaPNG,p8,psnr,...
rw={r[0]:r for r in json.load(open('region_webp.json'))}
def minify(s):
    s=re.sub(r'<\?xml[^>]*\?>','',s); s=re.sub(r'<!--.*?-->','',s,flags=re.S)
    s=re.sub(r'>\s+<','><',s); s=re.sub(r'\s+',' ',s)
    s=re.sub(r'(\d+\.\d{3,})',lambda m:('%.2f'%float(m.group(1))).rstrip('0').rstrip('.'),s); return s.strip()
def nob64(s): return re.sub(r'data:image/[A-Za-z]+;base64,[A-Za-z0-9+/=]+','data:',s)
samples=[('2062_archer_mc',['u_archer_mc_1','u_archer_mc_2']),('1957_sword_mc',['u_sword_mc_1','u_sword_mc_2']),('1940_mati1_mc1',['d_mati1_mc1_1','d_mati1_mc1_2']),
 ('969_tower1_mc',['w_tower1']),('2095_tower5_mc',['w_tower5']),('2161_istana1_mc',['c_istana1_mc']),('2129_istana2_mc',['c_istana2_mc']),('2220_ledakion_mc',['e_ledakion_mc']),('2210_kilat_mc',['e_kilat_mc']),('2225_ledakion2',['e_ledakion2'])]
print('sample | svg frames | raw | min | min+deflate (solid) | min no-b64 deflate | atlas frames | atlas PNG bytes (per-region optimized RGBA) | webp-lossless | P8')
rows=[]
for d,names in samples:
    fs=sorted(glob.glob(SP+f'sprites_svg/DefineSprite_{d}/*.svg'),key=lambda f:int(os.path.basename(f)[:-4]))
    raw=0;mn=[];nb=[]
    for f in fs:
        s=open(f,encoding='utf8').read(); raw+=len(s); mn.append(minify(s)); nb.append(nob64(minify(s)))
    mind=zlib.compress('\n'.join(mn).encode(),9); nbd=zlib.compress('\n'.join(nb).encode(),9)
    regs=[]; 
    for n in names:
        if n in sp: regs+= [f['r'] for f in sp[n]['frames']]
    regs=sorted(set(regs))
    png=sum(rs[r][3] for r in regs if r in rs); p8=sum(rs[r][4] for r in regs if r in rs); wp=sum(rw_[1] for r in regs for rw_ in [rw[r]] if r in rw)
    row=(d,len(fs),raw,sum(map(len,mn)),len(mind),len(nbd),sum(len(sp[n]['frames']) for n in names if n in sp),png,wp,p8)
    rows.append(row); print(row)
json.dump(rows,open('sprite_svg_measure.json','w'))

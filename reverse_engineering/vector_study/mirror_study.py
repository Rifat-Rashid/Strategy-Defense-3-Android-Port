import json,re,numpy as np,collections,io
from PIL import Image
A='../../app/src/main/assets/atlas/'
sp=json.load(open('../../app/src/main/assets/data/sprites.json'))
txt=open(A+'game.atlas').read().split('\n'); regs={};page=None;cur=None
for l in txt:
    if l.endswith('.png'): page=l.strip(); continue
    if l and not l.startswith(' ') and ':' not in l: cur=l.strip(); regs[cur]={'p':page}; continue
    m=re.match(r'\s+size: (\d+), (\d+)',l)
    if m: regs[cur]['w'],regs[cur]['h']=int(m.group(1)),int(m.group(2))
    m=re.match(r'\s+xy: (\d+), (\d+)',l)
    if m: regs[cur]['x'],regs[cur]['y']=int(m.group(1)),int(m.group(2))
pages={}
def img(r):
    d=regs[r]
    if d['p'] not in pages: pages[d['p']]=np.array(Image.open(A+d['p']).convert('RGBA'))
    return pages[d['p']][d['y']:d['y']+d['h'],d['x']:d['x']+d['w']].astype(np.int32)
def pm(a): b=a.astype(np.float64); b[...,:3]*=b[...,3:4]/255; return b
stats=collections.defaultdict(lambda:collections.Counter())
byte_pairs={}
names=set(sp)
def cat(n): return n.split('_')[0]
for n in sorted(names):
    m=re.match(r'^(u|d)_(.*)_([1-4])$',n)
    if not m: continue
    c,base,k=m.groups()
    if k not in('1','3'): continue
    n2=f'{c}_{base}_{int(k)+1}'
    if n2 not in sp: continue
    f1=sp[n]['frames']; f2=sp[n2]['frames']
    for a,b in zip(f1,f2):
        ra,rb=a['r'],b['r']
        stats[c]['pairs']+=1
        ia,ib=img(ra),img(rb)
        stats[c]['px_second']+=ib.shape[0]*ib.shape[1]
        if ra==rb: stats[c]['same_region_already']+=1; continue
        if ia.shape!=ib.shape:
            # allow 1px off
            stats[c]['shape_differs']+=1; 
            if abs(ia.shape[0]-ib.shape[0])<=2 and abs(ia.shape[1]-ib.shape[1])<=2: stats[c]['shape_off_by<=2px']+=1
            continue
        fb=ib[:,::-1]
        d=np.abs(pm(ia)-pm(fb)); mx=d.max(); mean=d.mean()
        stats[c]['same_shape']+=1
        if mean<0.5: stats[c]['mirror_exact(mean<0.5)']+=1; stats[c]['px_saved']+=ia.shape[0]*ia.shape[1]
        elif mean<3: stats[c]['mirror_near(mean<3)']+=1; stats[c]['px_saved']+=ia.shape[0]*ia.shape[1]
        else: stats[c]['not_mirror']+=1
for c,s in stats.items(): print(c,dict(s))

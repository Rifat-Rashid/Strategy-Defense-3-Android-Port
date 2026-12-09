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

def best_diff(ia,ib):
    fb=ib[:,::-1]
    H=max(ia.shape[0],fb.shape[0])+6; W=max(ia.shape[1],fb.shape[1])+6
    def canvas(a,ox,oy):
        c=np.zeros((H,W,4),np.float64); c[oy:oy+a.shape[0],ox:ox+a.shape[1]]=pm(a); return c
    A_=canvas(ia,3,3); best=1e9
    for dy in range(-3,4):
        for dx in range(-3,4):
            B_=canvas(fb,3+dx,3+dy)
            d=np.abs(A_-B_).mean()
            if d<best: best=d
    return best
import sys
bins=collections.defaultdict(lambda:collections.Counter())
for n in sorted(names):
    m=re.match(r'^(u|d)_(.*)_([1-4])$',n)
    if not m: continue
    c,base,k=m.groups()
    if k not in('1','3'): continue
    n2=f'{c}_{base}_{int(k)+1}'
    if n2 not in sp: continue
    for a,b in zip(sp[n]['frames'],sp[n2]['frames']):
        ra,rb=a['r'],b['r']
        ia,ib=img(ra),img(rb)
        d=best_diff(ia,ib) if abs(ia.shape[0]-ib.shape[0])<=3 and abs(ia.shape[1]-ib.shape[1])<=3 else 99
        k2='<0.5' if d<0.5 else '<1.5' if d<1.5 else '<3' if d<3 else 'other'
        bins[c][k2]+=1; bins[c]['px_'+k2]+=ib.shape[0]*ib.shape[1]
for c,s in bins.items(): print(c,dict(s))

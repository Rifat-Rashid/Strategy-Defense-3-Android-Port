import json,re,os,collections,zipfile,io
A='app/src/main/assets'
sp=json.load(open(A+'/data/sprites.json'))
# atlas regions
txt=open(A+'/atlas/game.atlas').read().split('\n')
regs=[];page=None;cur=None
for i,l in enumerate(txt):
    if l.endswith('.png'): page=l.strip(); continue
    if l and not l.startswith(' ') and ':' not in l: cur=l.strip(); regs.append({'n':cur,'p':page}); continue
    m=re.match(r'\s+size: (\d+), (\d+)',l)
    if m and regs: regs[-1]['w']=int(m.group(1)); regs[-1]['h']=int(m.group(2))
def cat(n):
    m=re.match(r'([a-z]+)_',n); 
    return m.group(1) if m else n
c=collections.defaultdict(lambda:[0,0,0])
for r in regs:
    k=cat(r['n']); c[k][0]+=1; c[k][1]+=r['w']*r['h']
tot=sum(v[1] for v in c.values())
print('regions',len(regs),'pixels',tot)
for k,v in sorted(c.items(),key=lambda x:-x[1][1]): print(f'{k:8s} regions={v[0]:5d} Mpx={v[1]/1e6:6.2f} {100*v[1]/tot:5.1f}%')
print('sprites.json entries',len(sp), 'frames',sum(len(v['frames']) for v in sp.values()), 'unique regions refd',len({f['r'] for v in sp.values() for f in v['frames'] if 'r' in f}))
# per-anim category frames & zoom
c2=collections.defaultdict(lambda:[0,0,set()])
for k,v in sp.items():
    g=cat(k); c2[g][0]+=1; c2[g][1]+=len(v['frames']); c2[g][2].add(v['zoom'])
for k,v in sorted(c2.items(),key=lambda x:-x[1][1]): print(k,'anims',v[0],'frames',v[1],'zooms',sorted(v[2]))
# pages
pc=collections.Counter(r['p'] for r in regs); print(pc)
# zip estimate
for sub in ['atlas','ui','audio','data','fonts']:
    raw=0;comp=0
    for f in os.listdir(f'{A}/{sub}'):
        b=open(f'{A}/{sub}/{f}','rb').read(); raw+=len(b)
        z=io.BytesIO(); zz=zipfile.ZipFile(z,'w',zipfile.ZIP_DEFLATED,compresslevel=9); zz.writestr('x',b); zz.close(); comp+=len(z.getvalue())
    print(sub,'raw',raw,'deflate9',comp)

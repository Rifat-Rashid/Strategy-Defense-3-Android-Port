import re,io,os,json,collections,numpy as np,time
from PIL import Image
from quant import *
from multiprocessing import Pool
A='../../app/src/main/assets/atlas/'
txt=open(A+'game.atlas').read().split('\n')
regs=[];page=None
for l in txt:
    if l.endswith('.png'): page=l.strip(); continue
    if l and not l.startswith(' ') and ':' not in l: regs.append({'n':l.strip(),'p':page}); continue
    m=re.match(r'\s+size: (\d+), (\d+)',l)
    if m: regs[-1]['w'],regs[-1]['h']=int(m.group(1)),int(m.group(2))
    m=re.match(r'\s+xy: (\d+), (\d+)',l)
    if m: regs[-1]['x'],regs[-1]['y']=int(m.group(1)),int(m.group(2))
def psnr(a,b):
    a=a.astype(np.float64);b=b.astype(np.float64)
    pa=a.copy();pb=b.copy(); pa[...,:3]*=pa[...,3:4]/255;pb[...,:3]*=pb[...,3:4]/255
    mse=((pa-pb)**2).mean(); return (99 if mse==0 else 10*np.log10(255**2/mse))
def png(arr):
    b=io.BytesIO(); Image.fromarray(arr).save(b,'PNG',optimize=True,compress_level=9); return len(b.getvalue())
def work(args):
    page,rs=args
    im=np.array(Image.open(A+page).convert('RGBA')); out=[]
    for r in rs:
        a=im[r['y']:r['y']+r['h'],r['x']:r['x']+r['w']].copy(); a[a[...,3]==0]=0
        o=png(a); idx,pal=quantize_rgba(a,256); q=save_p8(idx,pal); ps=psnr(a,pal[idx])
        # half-size (zoom*0.5) alpha-premult-safe downscale
        h2=Image.fromarray(a).resize((max(1,r['w']//2),max(1,r['h']//2)),Image.LANCZOS)
        # 0.75 scale
        h3=Image.fromarray(a).resize((max(1,round(r['w']*.75)),max(1,round(r['h']*.75))),Image.LANCZOS)
        out.append((r['n'],r['w'],r['h'],o,q,ps,png(np.array(h3)),png(np.array(h2)),len(np.unique(a.reshape(-1,4),axis=0))))
    return out
if __name__=='__main__':
    by=collections.defaultdict(list)
    for r in regs: by[r['p']].append(r)
    jobs=[]
    for p,rs in by.items():
        for i in range(0,len(rs),60): jobs.append((p,rs[i:i+60]))
    t=time.time()
    with Pool(14) as pool: res=[x for y in pool.map(work,jobs) for x in y]
    print('time',time.time()-t)
    json.dump(res,open('region_study.json','w'))
    cat=lambda n:(re.match(r'([a-z]+)_',n) or [0,n])[1]
    c=collections.defaultdict(lambda:np.zeros(8))
    for n,w,h,o,q,ps,s75,s50,nc in res:
        c[cat(n)]+=[1,w*h,o,q,ps,s75,s50,nc]
    print('cat n Mpx rgbaPNG(MB) p8PNG(MB) meanPSNR  75%size(MB) 50%size(MB) meanUniqueColors')
    T=np.zeros(8)
    for k,v in sorted(c.items(),key=lambda x:-x[1][2]):
        print(f'{k:9s} {int(v[0]):5d} {v[1]/1e6:6.2f} {v[2]/1e6:6.2f} {v[3]/1e6:6.2f} {v[4]/v[0]:5.1f} {v[5]/1e6:6.2f} {v[6]/1e6:6.2f} {v[7]/v[0]:7.0f}'); T+=v
    print('TOTAL',int(T[0]),T[1]/1e6,T[2]/1e6,T[3]/1e6,T[4]/T[0],T[5]/1e6,T[6]/1e6)

import io,json,collections,re,numpy as np,time,os
from PIL import Image
from multiprocessing import Pool
from region_study import regs,A
SC=[1.0,0.75,0.62,0.5]
def wl(im): 
    b=io.BytesIO(); im.save(b,'WEBP',lossless=True,quality=100,method=4,exact=False); return len(b.getvalue())
def work(args):
    page,rs=args
    im=np.array(Image.open(A+page).convert('RGBA')); out=[]
    for r in rs:
        a=im[r['y']:r['y']+r['h'],r['x']:r['x']+r['w']].copy(); a[a[...,3]==0]=0
        pil=Image.fromarray(a); row=[r['n']]
        for s in SC:
            if s==1.0: row.append(wl(pil))
            else:
                # premultiply-aware resize
                f=a.astype(np.float32); f[...,:3]*=f[...,3:4]/255
                sm=Image.fromarray(f.astype(np.uint8),'RGBA') if False else None
                # resize channels separately
                w2,h2=max(1,round(r['w']*s)),max(1,round(r['h']*s))
                ch=[np.array(Image.fromarray(f[...,i]).resize((w2,h2),Image.LANCZOS)) for i in range(4)]
                o=np.stack(ch,-1).astype(np.float32); al=np.maximum(o[...,3:4],1e-3); o[...,:3]=np.where(o[...,3:4]>0,o[...,:3]*255/al,0)
                o=np.clip(o,0,255).astype(np.uint8); row.append(wl(Image.fromarray(o)))
        out.append(row)
    return out
if __name__=='__main__':
    by=collections.defaultdict(list)
    for r in regs: by[r['p']].append(r)
    jobs=[(p,rs[i:i+40]) for p,rs in by.items() for i in range(0,len(rs),40)]
    t=time.time()
    with Pool(14) as pool: res=[x for y in pool.map(work,jobs) for x in y]
    print('time',time.time()-t)
    json.dump(res,open('region_webp.json','w'))
    cat=lambda n:(re.match(r'([a-z]+)_',n) or [0,n])[1]
    c=collections.defaultdict(lambda:np.zeros(1+len(SC)))
    for row in res: c[cat(row[0])]+=[1]+row[1:]
    print('cat n  webp-lossless MB at scale',SC)
    T=np.zeros(1+len(SC))
    for k,v in sorted(c.items(),key=lambda x:-x[1][1]): print(f'{k:9s} {int(v[0]):5d} '+' '.join(f'{x/1e6:6.2f}' for x in v[1:])); T+=v
    print('TOTAL',int(T[0]),[round(x/1e6,2) for x in T[1:]])

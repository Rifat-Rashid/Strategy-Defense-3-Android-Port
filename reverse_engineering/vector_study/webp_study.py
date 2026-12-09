import os,io,time,numpy as np
from PIL import Image
from concurrent.futures import ThreadPoolExecutor
A='../../app/src/main/assets/atlas/'
def psnr(a,b):
    a=a.astype(np.float64);b=b.astype(np.float64)
    pa=a.copy();pb=b.copy(); pa[...,:3]*=pa[...,3:4]/255;pb[...,:3]*=pb[...,3:4]/255
    mse=((pa-pb)**2).mean(); return (99 if mse==0 else 10*np.log10(255**2/mse)), int(np.abs(pa-pb).max())
def work(p):
    arr=np.array(Image.open(A+p).convert('RGBA')); arr[arr[...,3]==0]=0
    im=Image.fromarray(arr); out={'page':p}
    for name,kw in [('webp_lossless',dict(lossless=True,quality=100,method=6,exact=False)),('webp_q95',dict(quality=95,method=6,alpha_quality=100)),('webp_q90',dict(quality=90,method=6,alpha_quality=100)),('webp_q80',dict(quality=80,method=6,alpha_quality=100))]:
        t=time.time(); b=io.BytesIO(); im.save(b,'WEBP',**kw); dt=time.time()-t
        t=time.time(); d=np.array(Image.open(io.BytesIO(b.getvalue())).convert('RGBA')); dd=time.time()-t
        ps,md=psnr(arr,d); out[name]=(len(b.getvalue()),round(ps,1),md,round(dt,1),round(dd,2))
    return out
with ThreadPoolExecutor(7) as ex: res=list(ex.map(work,sorted(f for f in os.listdir(A) if f.endswith('.png'))))
T={}
for r in res:
    print(r)
    for k,v in r.items():
        if k!='page': T[k]=T.get(k,0)+v[0]
print(T)
print('decode seconds total (PIL, desktop)',{k:round(sum(r[k][4] for r in res),2) for k in T})

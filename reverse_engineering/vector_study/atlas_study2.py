import os,io,sys,time,numpy as np
from PIL import Image
from quant import *
A='../../app/src/main/assets/atlas/'
def psnr(a,b):
    a=a.astype(np.float64);b=b.astype(np.float64)
    pa=a.copy();pb=b.copy()
    pa[...,:3]*=pa[...,3:4]/255;pb[...,:3]*=pb[...,3:4]/255
    mse=((pa-pb)**2).mean()
    return (99 if mse==0 else 10*np.log10(255**2/mse)), int(np.abs(pa-pb).max())
def sz(arr):
    b=io.BytesIO(); Image.fromarray(arr).save(b,'PNG',optimize=True,compress_level=9); return len(b.getvalue())
def post(arr,bits):
    lv=(1<<bits)-1
    q=(arr.astype(np.int32)*lv+127)//255
    return ((q*255+lv//2)//lv).astype(np.uint8)
T={}
for p in sorted(f for f in os.listdir(A) if f.endswith('.png')):
    arr=np.array(Image.open(A+p).convert('RGBA')); arr[arr[...,3]==0]=0
    out=[p]
    t=time.time(); idx,pal=quantize_rgba(arr,256); tq=time.time()-t
    s=save_p8(idx,pal); rec=pal[idx]; ps,md=psnr(arr,rec)
    out.append(('mc256',s,round(ps,1),md,round(tq,1)))
    T['mc256']=T.get('mc256',0)+s
    for bits in (6,5,4):
        pz=post(arr,bits); s=sz(pz); ps,md=psnr(arr,pz); out.append((f'rgba{bits}b',s,round(ps,1),md)); T[f'rgba{bits}b']=T.get(f'rgba{bits}b',0)+s
    # 6-bit rgb, keep alpha 8
    pz=arr.copy(); pz[...,:3]=post(arr[...,:3],6)
    s=sz(pz); ps,md=psnr(arr,pz); out.append(('rgb6a8',s,round(ps,1),md)); T['rgb6a8']=T.get('rgb6a8',0)+s
    print(out,flush=True)
print(T)

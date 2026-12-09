import re,io,os,sys,time,json,collections
import numpy as np
from PIL import Image
A='../../app/src/main/assets/atlas/'
S=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
pages=sorted([f for f in os.listdir(A) if f.endswith('.png')])
def psnr(a,b):
    a=a.astype(np.float64);b=b.astype(np.float64)
    # premultiplied
    pa=a.copy();pb=b.copy()
    pa[...,:3]*=pa[...,3:4]/255;pb[...,:3]*=pb[...,3:4]/255
    mse=((pa-pb)**2).mean()
    return 99 if mse==0 else 10*np.log10(255**2/mse), int(np.abs(pa-pb).max())
def size(im,**kw):
    b=io.BytesIO(); im.save(b,'PNG',**kw); return len(b.getvalue())
res=collections.OrderedDict()
tot_orig=tot_opt=tot_q=0
for p in pages:
    path=A+p; orig=os.path.getsize(path)
    im=Image.open(path).convert('RGBA'); arr=np.array(im)
    t=time.time(); opt=size(im,optimize=True,compress_level=9); to=time.time()-t
    # zero RGB of fully transparent pixels (lossless visually) -> better compression
    a2=arr.copy(); a2[a2[...,3]==0]=0
    opt0=size(Image.fromarray(a2),optimize=True,compress_level=9)
    # palette quantize 256 (FASTOCTREE supports RGBA)
    t=time.time(); q=Image.fromarray(a2).quantize(colors=256,method=Image.Quantize.FASTOCTREE,dither=Image.Dither.NONE); tq=time.time()-t
    qs=size(q,optimize=True,compress_level=9)
    qa=np.array(q.convert('RGBA'))
    ps,md=psnr(arr,qa)
    # 16-bit RGBA4444 equivalence PSNR (GPU memory option)
    r4=((arr.astype(np.int32)*15+127)//255); r4=(r4*255+7)//15
    ps4,md4=psnr(arr,r4.astype(np.uint8))
    print(p,'orig',orig,'optimize',opt,'opt+zeroT',opt0,'q256',qs,'q PSNR %.1f maxdiff %d'%(ps,md),'4444 PSNR %.1f'%ps4,'t_opt %.1fs t_q %.1fs'%(to,tq),flush=True)
    tot_orig+=orig;tot_opt+=opt0;tot_q+=qs
print('TOTAL orig',tot_orig,'lossless-opt',tot_opt,'q256',tot_q)

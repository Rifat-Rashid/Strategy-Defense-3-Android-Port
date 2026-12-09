import os,io,numpy as np
from PIL import Image
A='../../app/src/main/assets/ui/'
def psnr(a,b):
    mse=((a.astype(np.float64)-b.astype(np.float64))**2).mean(); return 99 if mse==0 else 10*np.log10(255**2/mse)
files=sorted(f for f in os.listdir(A) if f.endswith('.jpg'))
T={}
for f in files:
    im=Image.open(A+f).convert('RGB'); arr=np.array(im); o=os.path.getsize(A+f)
    T['orig']=T.get('orig',0)+o
    for name,kw,scale in [('jpg_q70',dict(fmt='JPEG',quality=70,optimize=True,progressive=False),1),('webp_q80',dict(fmt='WEBP',quality=80,method=6),1),('webp_q70',dict(fmt='WEBP',quality=70,method=6),1),('webp_q60',dict(fmt='WEBP',quality=60,method=6),1),('webp_q75_s0.75',dict(fmt='WEBP',quality=75,method=6),.75),('webp_q75_s0.5556',dict(fmt='WEBP',quality=75,method=6),0.5556)]:
        im2=im if scale==1 else im.resize((round(im.width*scale),round(im.height*scale)),Image.LANCZOS)
        b=io.BytesIO(); fmt=kw.pop('fmt'); im2.save(b,fmt,**kw); kw['fmt']=fmt
        d=Image.open(io.BytesIO(b.getvalue())).convert('RGB')
        if scale!=1: d=d.resize(im.size,Image.BICUBIC)
        ps=psnr(arr,np.array(d)); T.setdefault(name,[0,0,0]); T[name][0]+=len(b.getvalue()); T[name][1]+=ps; T[name][2]=min(T[name][2] or 99,ps)
n=len(files)
print('files',n,'orig',T['orig'])
for k,v in T.items():
    if k!='orig': print(k,v[0],'meanPSNR %.1f minPSNR %.1f'%(v[1]/n,v[2]))

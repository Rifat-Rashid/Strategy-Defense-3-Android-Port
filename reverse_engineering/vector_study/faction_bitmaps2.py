import pickle,json,numpy as np,colorsys
from PIL import Image
exec(open('analyze_faction.py').read().split("pairs=[]")[0])
IMG=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/img/'
def load(b): return np.array(Image.open(IMG+f'{b}.png').convert('RGBA')).astype(np.float64)
def hsv_stats(x):
    return None
res=[]
exact_alpha=0;tot=0;exact_same=0
import re
pairs=[('archer_mc','archer2_mc'),('sword_mc','sword2_mc'),('horse_mc','horse2_mc'),('jip_mc','jip2_mc'),('tank_mc','tank2_mc'),('ship_mc','ship2_mc'),('heli_mc','heli2_mc'),('rifle_mc','rifle2_mc')]
for pn,en in pairs:
    A=sorted(b for b in bmp_ids(leafinfo(byname[pn])) if b!='65535'); B=sorted(b for b in bmp_ids(leafinfo(byname[en])) if b!='65535')
    ia=[load(b) for b in A]; ib=[load(b) for b in B]
    print(pn,en,'player bmps',[(b,x.shape[1],x.shape[0]) for b,x in zip(A,ia)],'enemy',[(b,x.shape[1],x.shape[0]) for b,x in zip(B,ib)])
    for bb,y in zip(B,ib):
        best=None
        for ba,x in zip(A,ia):
            if x.shape!=y.shape: continue
            for fl,xx in (('n',x),('flipLR',x[:,::-1]),('flipUD',x[::-1]),('rot180',x[::-1,::-1])):
                da=np.abs(xx[...,3]-y[...,3]).mean()
                if best is None or da<best[1]: best=(ba+fl,da,xx)
        if best is None: print('  enemy',bb,'no same-size player bmp'); continue
        ba,da,x=best; 
        m=(x[...,3]>200)&(y[...,3]>200)
        # per-pixel hue difference
        def hue(a):
            r,g,b_=a[m][:,0]/255,a[m][:,1]/255,a[m][:,2]/255
            mx=np.max([r,g,b_],0);mn=np.min([r,g,b_],0); return mx,mn
        lum=lambda a:(0.299*a[...,0]+0.587*a[...,1]+0.114*a[...,2])[m]
        corr=np.corrcoef(lum(x),lum(y))[0,1] if m.sum()>10 else None
        print(f'  enemy bmp {bb} <- player {ba}: mean alpha diff {da:.2f}, luma corr {corr}, mean RGB p={x[m][:,:3].mean(0).round(0)} e={y[m][:,:3].mean(0).round(0)} identical={np.array_equal(x,y)}')

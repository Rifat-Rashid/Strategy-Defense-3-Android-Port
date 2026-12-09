import resvg_py,time,glob,os,io,json,numpy as np
from PIL import Image
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
def bbox_crop(a):
    ys,xs=np.where(a[...,3]>0)
    if len(ys)==0: return a
    return a[ys.min():ys.max()+1,xs.min():xs.max()+1]
def cmp(a,b):
    # compare trimmed images, resample to common size if off by few px
    h=min(a.shape[0],b.shape[0]);w=min(a.shape[1],b.shape[1])
    a=a[:h,:w].astype(np.float64);b=b[:h,:w].astype(np.float64)
    for x in (a,b): x[...,:3]*=x[...,3:4]/255
    mse=((a-b)**2).mean(); return 10*np.log10(255**2/mse), np.abs(a-b).mean()
tests=[('2161_istana1_mc','c_istana1_mc',2.9,[1,20,40,65]),('2129_istana2_mc','c_istana2_mc',2.9,[1,30,65]),('969_tower1_mc','w_tower1',4.0,[1]),('2095_tower5_mc','w_tower5',4.0,[1]),('2220_ledakion_mc','e_ledakion_mc',1.5,[1,5,10]),('2210_kilat_mc','e_kilat_mc',1.5,[1,8])]
for d,name,zoom,frames in tests:
    for fr in frames:
        f=SP+f'sprites_svg/DefineSprite_{d}/{fr}.svg'
        t=time.perf_counter(); b=resvg_py.svg_to_bytes(svg_path=f,zoom=zoom); dt=(time.perf_counter()-t)*1000
        a=np.array(Image.open(io.BytesIO(b)).convert('RGBA')); a=bbox_crop(a)
        # JPEXS render
        cand=[SP+f'render_all/{name}_{fr-1}.png',SP+f'render_all/{name}_{fr}.png']
        j=None
        for c in cand:
            if os.path.exists(c): j=np.array(Image.open(c).convert('RGBA')); break
        if j is None: print(d,fr,'no jpexs png',cand[0]); continue
        j=bbox_crop(j)
        print(f'{d} frame {fr}: resvg {dt:.1f} ms size {a.shape[1]}x{a.shape[0]}  jpexs size {j.shape[1]}x{j.shape[0]}', 'PSNR %.1f meanAbs %.2f'%cmp(a,j))

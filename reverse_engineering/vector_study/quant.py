import numpy as np, io
from PIL import Image
from scipy.spatial import cKDTree
def median_cut(cols,wts,n):
    # cols: Nx4 float (premultiplied rgb + alpha), wts: N
    boxes=[np.arange(len(cols))]
    while len(boxes)<n:
        # pick box with largest weighted variance*count
        best=None;bs=-1
        for i,b in enumerate(boxes):
            if len(b)<2: continue
            c=cols[b];w=wts[b]
            m=(c*w[:,None]).sum(0)/w.sum()
            s=(((c-m)**2)*w[:,None]).sum()
            if s>bs: bs=s;best=i
        if best is None: break
        b=boxes.pop(best); c=cols[b];w=wts[b]
        m=(c*w[:,None]).sum(0)/w.sum()
        var=(((c-m)**2)*w[:,None]).sum(0); ax=var.argmax()
        o=b[np.argsort(c[:,ax])]; cw=np.cumsum(wts[o]); k=np.searchsorted(cw,cw[-1]/2)
        k=min(max(k,1),len(o)-1)
        boxes.append(o[:k]);boxes.append(o[k:])
    pal=np.array([(cols[b]*wts[b][:,None]).sum(0)/wts[b].sum() for b in boxes])
    return pal
def quantize_rgba(arr,n=256):
    h,w,_=arr.shape
    a=arr.reshape(-1,4).copy()
    a[a[:,3]==0]=0
    packed=(a[:,0].astype(np.uint32)<<24)|(a[:,1].astype(np.uint32)<<16)|(a[:,2].astype(np.uint32)<<8)|a[:,3]
    u,inv,cnt=np.unique(packed,return_inverse=True,return_counts=True)
    uc=np.stack([(u>>24)&255,(u>>16)&255,(u>>8)&255,u&255],1).astype(np.float64)
    pm=uc.copy(); pm[:,:3]*=pm[:,3:4]/255   # premultiplied space
    pal_pm=median_cut(pm,cnt.astype(np.float64),n)
    tree=cKDTree(pal_pm); _,idx=tree.query(pm)
    # unpremultiply palette
    pal=pal_pm.copy(); al=np.maximum(pal[:,3:4],1e-6)
    pal[:,:3]=np.where(pal[:,3:4]>0,pal[:,:3]*255/al,0)
    pal=np.clip(np.rint(pal),0,255).astype(np.uint8)
    return idx[inv].reshape(h,w).astype(np.uint8),pal
def save_p8(idx,pal,**kw):
    im=Image.fromarray(idx,'P'); 
    flat=np.zeros(768,np.uint8); flat[:len(pal)*3]=pal[:,:3].reshape(-1); im.putpalette(flat.tolist())
    b=io.BytesIO(); im.save(b,'PNG',optimize=True,compress_level=9,transparency=bytes(pal[:,3].tolist()) ); return len(b.getvalue())

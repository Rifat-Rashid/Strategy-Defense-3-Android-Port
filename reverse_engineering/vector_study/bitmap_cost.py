import pickle,json,re,glob,collections,io,numpy as np
from PIL import Image
from quant import *
exec(open('analyze_closure.py').read().split("print('cat jobs")[0])
IMG=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/img/'
def png(arr):
    b=io.BytesIO(); Image.fromarray(arr).save(b,'PNG',optimize=True,compress_level=9); return len(b.getvalue())
cache={}
def cost(b):
    if b in cache: return cache[b]
    a=np.array(Image.open(IMG+f'{b}.png').convert('RGBA')); a[a[...,3]==0]=0
    r=(png(a),)
    idx,pal=quantize_rgba(a,256); r+= (save_p8(idx,pal),a.shape[0]*a.shape[1])
    cache[b]=r; return r
tot=[0,0,0]; 
print('cat nBitmaps origBytes(JPEG/zlib in SWF)  RGBA-PNG  P8-PNG  Mpx')
allb=set()
for k,a in sorted(agg.items()):
    st=stats(a['cids']); bs=sorted(st['bitmaps']-{65535}); 
    if not bs: continue
    allb|=set(bs)
    c=[cost(b) for b in bs]
    print(f"{k:9s} {len(bs):4d} {sum(bmi[b]['bytes'] for b in bs):8d} {sum(x[0] for x in c):8d} {sum(x[1] for x in c):8d} {sum(x[2] for x in c)/1e6:5.2f}")
c=[cost(b) for b in allb]
print('ALL used bitmaps',len(allb),sum(bmi[b]['bytes'] for b in allb),sum(x[0] for x in c),sum(x[1] for x in c),sum(x[2] for x in c)/1e6)

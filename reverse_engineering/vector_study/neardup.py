import json,re,numpy as np,collections
from PIL import Image
exec(open('mirror_study.py').read().split("def cat(n)")[0])
rs={r[0]:r for r in json.load(open('region_study.json'))}
sav=collections.Counter(); cnt=collections.Counter()
for n,v in sp.items():
    c=n.split('_')[0]
    if c not in ('u','d','e','p','c','btn','box'): continue
    seen=[]
    regsn=[]
    for f in v['frames']:
        r=f.get('r')
        if r and r not in regsn: regsn.append(r)
    # compare each region with earlier ones in same anim (same size, same anchor)
    kept=[]
    for r in regsn:
        a=pm(img(r)); dup=False
        for k in kept:
            b=img(k)
            if b.shape[:2]==a.shape[:2] and np.abs(a-pm(b)).mean()<0.3: dup=True; break
        if dup: sav[c]+=rs[r][3]; cnt[c]+=1
        else: kept.append(r)
print('near-duplicate regions within an anim (mean premult abs diff<0.3):',dict(cnt),'bytes',dict(sav))

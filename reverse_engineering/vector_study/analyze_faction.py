import pickle,collections,json,re,hashlib
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes,sprites,exports,bitmaps,others=pickle.load(open(SP+'model.pkl','rb'))
byname={v:k for k,v in exports.items()}
def closure(cid,seen=None):
    seen=seen if seen is not None else set()
    if cid in seen: return seen
    seen.add(cid)
    if cid in sprites:
        for fr in sprites[cid]:
            for p in fr:
                if p.get('cid'): closure(p['cid'],seen)
    return seen
def leafinfo(cid):
    sh=[c for c in closure(cid) if c in shapes]
    return sh
def bmp_ids(sh):
    out=set()
    for s in sh:
        for fl in shapes[s]['fills']:
            if fl['t']>=0x40: out.add(fl.get('bmp'))
    return out
def cts(cid):
    n=0;vals=collections.Counter()
    for c in closure(cid):
        for fr in sprites.get(c,[]):
            for p in fr:
                if p.get('ct'): n+=1; vals[p['ct']]+=1
    return n,vals
def fillsig(s): return json.dumps(shapes[s]['fills'],sort_keys=True)
pairs=[]
for n,i in sorted(byname.items()):
    m=re.match(r'^(.*?)2(_mc\d*)$',n)
    if m:
        pn=m.group(1)+m.group(2)
        if pn in byname and re.match(r'^(archer|sword|bomberman|rifle|horse|jip|truk|motor|tank|pesawat|heli|jet|ship|selam|destroyer)',n): pairs.append((pn,n))
print(pairs)
tot_pl=tot_en=0
rows=[]
for pn,en in pairs:
    a=leafinfo(byname[pn]); b=leafinfo(byname[en])
    ga={shapes[s]['geo'] for s in a}; gb={shapes[s]['geo'] for s in b}
    shared_ids=set(a)&set(b)
    ba=bmp_ids(a); bb=bmp_ids(b)
    # same geometry shapes (by geo hash) but different fills?
    geo_a=collections.defaultdict(set)
    for s in a: geo_a[shapes[s]['geo']].add(fillsig(s))
    same_geo_same_fill=sum(1 for s in b if shapes[s]['geo'] in geo_a and fillsig(s) in geo_a[shapes[s]['geo']])
    same_geo_diff_fill=sum(1 for s in b if shapes[s]['geo'] in geo_a and fillsig(s) not in geo_a[shapes[s]['geo']])
    ca,_=cts(byname[pn]); cb,_=cts(byname[en])
    rows.append((pn,en,len(a),len(b),len(shared_ids),len(ga&gb),same_geo_same_fill,same_geo_diff_fill,len(ba),len(bb),len(ba&bb),ca,cb))
print('player enemy | shapes(p,e) sharedShapeIds sharedGeo | e-shapes sameGeo+sameFill / sameGeo+diffFill | bitmaps(p,e,shared) | #ct placements(p,e)')
for r in rows: print(r)

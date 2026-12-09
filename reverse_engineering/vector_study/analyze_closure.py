import pickle,collections,json,re,glob
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes,sprites,exports,bitmaps,others=pickle.load(open(SP+'model.pkl','rb'))
bmi={int(k):v for k,v in json.load(open('bitmaps.json')).items()}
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
def stats(cids):
    sh=[c for c in cids if c in shapes]; sp=[c for c in cids if c in sprites]
    edges=sum(shapes[s]['nst']+shapes[s]['ncur'] for s in sh)
    bm=set()
    for s in sh:
        for fl in shapes[s]['fills']:
            if fl['t']>=0x40 and fl.get('bmp') not in (None,'65535'): bm.add(int(fl['bmp']))
    grad=sum(1 for s in sh if any('g' in fl for fl in shapes[s]['fills']))
    frames=sum(len(sprites[s]) for s in sp)
    return dict(shapes=len(sh),sprites=len(sp),edges=edges,bitmaps=bm,grad=grad,frames=frames)
jobs={}
for f in glob.glob('../tools/jobs_*.txt'):
    for l in open(f):
        l=l.strip()
        if not l or l.startswith('#') or ';' not in l: continue
        p=[x.strip() for x in l.split(';')]
        jobs[p[0]]=p[1]
cat=lambda n:(re.match(r'([a-z]+)_',n) or [0,n])[1]
agg=collections.defaultdict(lambda:dict(n=0,roots=set(),cids=set()))
for n,t in jobs.items():
    if t=='root': continue
    cid=int(t[1:]) if t.startswith('#') else byname.get(t)
    if cid is None: print('unresolved',n,t); continue
    a=agg[cat(n)]; a['n']+=1; a['roots'].add(cid); a['cids']|=closure(cid)
print('cat jobs roots | shapes edges | gradShapes | bitmaps(count, SWF bytes, Mpx) | timeline frames')
tot=set()
for k,a in sorted(agg.items()):
    s=stats(a['cids']); tot|=a['cids']
    bb=sum(bmi[b]['bytes'] for b in s['bitmaps'] if b in bmi); bp=sum((bmi[b]['dims'] or (0,0))[0]*(bmi[b]['dims'] or (0,0))[1] for b in s['bitmaps'] if b in bmi)/1e6
    print(f"{k:9s} jobs={a['n']:3d} roots={len(a['roots']):3d} shapes={s['shapes']:4d} edges={s['edges']:7d} gradShapes={s['grad']:3d} bitmaps={len(s['bitmaps']):3d} bytes={bb:8d} Mpx={bp:5.2f} tlframes={s['frames']}")
s=stats(tot); print('ALL jobs: ',{k:v for k,v in s.items() if k!='bitmaps'},len(s['bitmaps']))
print('all shapes in swf edges',sum(x['nst']+x['ncur'] for x in shapes.values()))

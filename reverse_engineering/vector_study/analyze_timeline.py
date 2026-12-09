import pickle,collections,json,re,glob
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes,sprites,exports,bitmaps,others=pickle.load(open(SP+'model.pkl','rb'))
byname={v:k for k,v in exports.items()}
exec(open('analyze_closure.py').read().split("jobs={}")[0].split("def closure")[1].join(["def closure",""])) if False else None
def closure(cid,seen=None):
    seen=seen if seen is not None else set()
    if cid in seen: return seen
    seen.add(cid)
    if cid in sprites:
        for fr in sprites[cid]:
            for p in fr:
                if p.get('cid'): closure(p['cid'],seen)
    return seen
jobs={}
for f in glob.glob('../tools/jobs_*.txt'):
    for l in open(f):
        l=l.strip()
        if not l or l.startswith('#') or ';' not in l: continue
        p=[x.strip() for x in l.split(';')]; jobs[p[0]]=p[1]
cat=lambda n:(re.match(r'([a-z]+)_',n) or [0,n])[1]
def tl_stats(sid):
    """simulate display list; count per-frame ops"""
    st={}; new=0; move=0; rem=0; frames=len(sprites[sid]); identical=0; ctchg=0; prev=None
    chars_per_frame=[]
    for fr in sprites[sid]:
        for p in fr:
            if 'rm' in p: st.pop(p['rm'],None); rem+=1; continue
            if 'as' in p: continue
            d=p['depth']
            if p['cid'] is not None and not p['move']: st[d]=p['cid']; new+=1
            elif p['cid'] is not None and p['move']: st[d]=p['cid']; new+=1
            else: move+=1
            if p['ct']: ctchg+=1
        sig=tuple(sorted(st.items()))
        if sig==prev: identical+=1
        prev=sig; chars_per_frame.append(sig)
    return dict(frames=frames,new=new,move=move,rem=rem,identicalFrames=identical,ct=ctchg,distinct_displaylists=len(set(chars_per_frame)))
agg=collections.defaultdict(lambda:collections.Counter())
for n,t in jobs.items():
    if t=='root': continue
    cid=int(t[1:]) if t.startswith('#') else byname.get(t)
    if cid is None: continue
    for c in closure(cid):
        if c in sprites:
            s=tl_stats(c)
            a=agg[cat(n)]
            for k,v in s.items(): a[k]+=v
            a['sprites']+=1
print('per category over closure of sprites (counted per job, so shared sprites double counted)')
for k,a in sorted(agg.items()):
    tot=a['new']+a['move']
    print(f"{k:9s} sprites={a['sprites']:4d} frames={a['frames']:5d} placeNew={a['new']:5d} moveOnly={a['move']:5d} ({100*a['move']/max(1,tot):4.0f}% transform-only ops) frames w/ unchanged display list={a['identicalFrames']:4d} distinctDL={a['distinct_displaylists']}")

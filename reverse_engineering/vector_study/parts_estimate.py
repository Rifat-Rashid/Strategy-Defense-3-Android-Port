import pickle,json,re,glob,collections
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes,sprites,exports,bitmaps,others=pickle.load(open(SP+'model.pkl','rb'))
byname={v:k for k,v in exports.items()}
sp=json.load(open('../../app/src/main/assets/data/sprites.json'))
states={}
def st(cid):
    if cid in states: return states[cid]
    cur={};out=[]
    for fr in sprites[cid]:
        for p in fr:
            if 'rm' in p: cur.pop(p['rm'],None)
            elif 'depth' in p:
                if p['cid'] is not None: cur[p['depth']]=(p['cid'],p['clip'])
        out.append(dict(cur))
    states[cid]=out; return out
def leaves(cid,t,depth=0):
    if cid in shapes: return 1
    if cid not in sprites or depth>8: return 0
    s=st(cid); 
    if not s: return 0
    d=s[t%len(s)]
    return sum(leaves(c,t,depth+1) for c,_ in d.values())
jobs={}
for f in glob.glob('../tools/jobs_*.txt'):
    for l in open(f):
        l=l.strip()
        if not l or l.startswith('#') or ';' not in l: continue
        p=[x.strip() for x in l.split(';')]; jobs[p[0]]=(p[1],p[3] if len(p)>3 else '')
tot=collections.Counter(); nf=collections.Counter()
for n,(t,mode) in jobs.items():
    if n not in sp or t=='root': continue
    cid=int(t[1:]) if t.startswith('#') else byname.get(t)
    if cid is None or cid not in sprites: continue
    m=re.match(r'anim (\d+)',mode)
    outer=int(m.group(1))-1 if m else 0
    k=len(sp[n]['frames'])
    s=st(cid)
    d=s[min(outer,len(s)-1)] if s else {}
    c=n.split('_')[0]
    for tt in range(k):
        tot[c]+=sum(leaves(ch,tt) for ch,_ in d.values()); nf[c]+=1
for c in ['u','d','e','p','box','w','t','o','c','btn']:
    if nf[c]: print(c,'atlas frames',nf[c],'leaf instances',tot[c],'avg %.1f/frame'%(tot[c]/nf[c]))

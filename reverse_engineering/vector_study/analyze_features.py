import pickle,collections,json
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes,sprites,exports,bitmaps,others=pickle.load(open(SP+'model.pkl','rb'))
print('shapes',len(shapes),'sprites',len(sprites),'bitmaps',len(bitmaps),'exports',len(exports))
tagc=collections.Counter(s['tag'] for s in shapes.values()); print(tagc)
edges=sum(s['nst']+s['ncur'] for s in shapes.values()); print('total edges',edges,'curved',sum(s['ncur'] for s in shapes.values()))
ft=collections.Counter(); 
for s in shapes.values():
    for fl in s['fills']: ft[hex(fl['t'])]+=1
print('fill style types',ft)
grad=collections.Counter()
for s in shapes.values():
    for fl in s['fills']:
        if 'g' in fl: grad[(hex(fl['t']),fl['spread'],fl['interp'],fl['focal'])]+=1
print('gradient kinds',grad)
bs=[i for i,s in shapes.items() if any(fl['t']>=0x40 for fl in s['fills'])]
print('shapes w bitmap fills',len(bs))
gs=[i for i,s in shapes.items() if any('g' in fl for fl in s['fills'])]
print('shapes w gradient',len(gs))
lw=collections.Counter()
for s in shapes.values():
    for w in s['lines']: lw['hairline(w=0)' if w==0 else ('<=1px' if w<=20 else '>1px')]+=1
print('line styles',lw, 'shapes with lines',sum(1 for s in shapes.values() if s['lines']))
alpha=sum(1 for s in shapes.values() if any(fl.get('c',(0,0,0,255))[3]<255 for fl in s['fills']))
print('shapes with translucent solid fill',alpha)
# placements
pc=collections.Counter(); ctadd=0; ctn=0; clip=0; ratio=0;filt=0;blend=0;nplace=0;tw=0
ctlist=collections.Counter()
for sid,frames in sprites.items():
    for fr in frames:
        for p in fr:
            if 'depth' not in p: continue
            nplace+=1
            if p['ct']:
                ctn+=1
                if any(p['ct'][4:7]): ctadd+=1
                ctlist[p['ct']]+=1
            if p['clip']: clip+=1
            if p['ratio']: ratio+=1
            if p['filters']: filt+=1
            if p['blend']: blend+=1
print('placements',nplace,'with ct',ctn,'with RGB add terms',ctadd,'clipDepth',clip,'ratio',ratio,'filters',filt,'blend',blend)
print('sprites using clipDepth',sum(1 for fr in sprites.values() if any(p.get('clip') for f in fr for p in f if 'depth' in p)))
print('top cts',ctlist.most_common(8))
# alpha-only cts
alph=sum(n for c,n in ctlist.items() if c[:3]==(256,256,256) and c[4:7]==(0,0,0)); print('alpha-only cts (mult only)',alph)
# unique geo
geo=collections.defaultdict(list)
for i,s in shapes.items(): geo[s['geo']].append(i)
print('unique geometry',len(geo),'of',len(shapes),'dup shapes',len(shapes)-len(geo))
# dup geometry with differing fills
diffcol=sum(1 for g,ids in geo.items() if len(ids)>1 and len({json.dumps(shapes[i]['fills'],sort_keys=True) for i in ids})>1)
print('geo groups >1 members',sum(1 for ids in geo.values() if len(ids)>1),'with differing fills',diffcol)
# sprite frame uniqueness: frames with only matrix changes
print('scale9 etc N/A; others',others)

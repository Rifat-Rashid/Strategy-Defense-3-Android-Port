import pickle,json,re,glob,collections
exec(open('analyze_closure.py').read().split("print('cat jobs")[0])
print('cat | clipDepth masks placements | ct placements (alpha-mult only / rgb-mult / rgb-add) | translucent solid fills | gradient shapes (linear/radial) | bitmap fills (smoothed 0x41 / repeat 0x40) | strokes(shapes with lines)')
for k,a in sorted(agg.items()):
    cl=a['cids']; clip=0;ctA=ctM=ctAdd=0
    for c in cl:
        for fr in sprites.get(c,[]):
            for p in fr:
                if 'depth' not in p: continue
                if p['clip']: clip+=1
                if p['ct']:
                    r,g,b,al,ra,ga,ba,aa=p['ct']
                    if any((ra,ga,ba)): ctAdd+=1
                    elif (r,g,b)!=(256,256,256): ctM+=1
                    else: ctA+=1
    sh=[c for c in cl if c in shapes]
    tr=sum(1 for s in sh if any(f.get('c',(0,0,0,255))[3]<255 for f in shapes[s]['fills']))
    lin=sum(1 for s in sh if any(f['t']==0x10 for f in shapes[s]['fills'])); rad=sum(1 for s in sh if any(f['t']==0x12 for f in shapes[s]['fills']))
    b41=sum(1 for s in sh if any(f['t']==0x41 for f in shapes[s]['fills'])); b40=sum(1 for s in sh if any(f['t']==0x40 for f in shapes[s]['fills']))
    ln=sum(1 for s in sh if shapes[s]['lines'])
    print(f'{k:9s} clip={clip:3d} ct(alpha={ctA:4d} rgbMul={ctM:3d} rgbAdd={ctAdd:3d}) translucentFill={tr:3d} grad(lin={lin:3d},rad={rad:3d}) bmpfill(smooth={b41:3d},repeat={b40:2d}) stroke={ln:3d}')
# which sprites use clipDepth in jobs closure
allc=set().union(*[a['cids'] for a in agg.values()])
print('clip users in shipped closure:',[(c,exports.get(c)) for c in allc if any(p.get('clip') for fr in sprites.get(c,[]) for p in fr if 'depth' in p)])
print('rgb-add ct users:',[(c,exports.get(c)) for c in allc if any(p.get('ct') and any(p['ct'][4:7]) for fr in sprites.get(c,[]) for p in fr if 'depth' in p)][:20])
# line widths in shipped closure
lw=collections.Counter()
for s in [c for c in allc if c in shapes]:
    for w in shapes[s]['lines']: lw[w/20]+=1
print('line widths (px) in shipped closure',sorted(lw.items())[:15])

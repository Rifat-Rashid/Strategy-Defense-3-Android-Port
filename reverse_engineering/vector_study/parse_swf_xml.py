"""Parse JPEXS -swf2xml output into a compact model (pickle) for analysis."""
import xml.etree.ElementTree as ET, pickle, hashlib, sys, collections
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes={}; sprites={}; exports={}; bitmaps={}; others=collections.Counter(); morph=0
def f(e,k,d=0.0): 
    v=e.get(k); return float(v) if v is not None else d
def fillinfo(fs):
    t=int(fs.get('fillStyleType'))
    d={'t':t}
    if t==0:
        c=fs.find('color'); d['c']=(int(c.get('red')),int(c.get('green')),int(c.get('blue')),int(c.get('alpha','255')))
    elif t in (0x10,0x12,0x13):
        g=fs.find('gradient'); recs=[(int(r.get('ratio')),)+tuple(int(r.find('color').get(k,'255')) for k in('red','green','blue','alpha')) for r in g.iter('item') if r.get('type')=='GRADRECORD']
        d['g']=recs; d['focal']=g.get('type')=='FOCALGRADIENT'
        d['spread']=g.get('spreadMode'); d['interp']=g.get('interpolationMode')
    else: d['bmp']=fs.get('bitmapId')
    return d
for ev,el in ET.iterparse(SP+'sd3.xml',events=('end',)):
    ty=el.get('type')
    if ty in('DefineShapeTag','DefineShape2Tag','DefineShape3Tag','DefineShape4Tag'):
        sid=int(el.get('shapeId')); sh=el.find('shapes')
        fills=[];lines=[]
        for fa in el.iter('item'):
            if fa.get('type')=='FILLSTYLE': fills.append(fillinfo(fa))
            elif fa.get('type')=='LINESTYLE' or fa.get('type')=='LINESTYLE2': lines.append(int(fa.get('width','0')))
        geo=hashlib.md5(); nst=ncur=nmove=0
        for r in sh.find('shapeRecords'):
            t=r.get('type')
            if t=='StraightEdgeRecord': nst+=1; geo.update(('S%s,%s;'%(r.get('deltaX','0'),r.get('deltaY','0'))).encode())
            elif t=='CurvedEdgeRecord': ncur+=1; geo.update(('C%s,%s,%s,%s;'%(r.get('controlDeltaX'),r.get('controlDeltaY'),r.get('anchorDeltaX'),r.get('anchorDeltaY'))).encode())
            elif t=='StyleChangeRecord':
                nmove+=1; geo.update(('M%s,%s,%s,%s;'%(r.get('moveDeltaX'),r.get('moveDeltaY'),r.get('fillStyle0'),r.get('fillStyle1'))).encode())
        b=el.find('shapeBounds')
        shapes[sid]={'tag':ty,'geo':geo.hexdigest(),'nst':nst,'ncur':ncur,'nmove':nmove,'fills':fills,'lines':lines,
            'bounds':(int(b.get('Xmin')),int(b.get('Ymin')),int(b.get('Xmax')),int(b.get('Ymax')))}
        el.clear()
    elif ty=='DefineSpriteTag':
        sid=int(el.get('spriteId')); frames=[];cur=[];ops=[]
        for t in el.find('subTags'):
            tt=t.get('type')
            if tt in('PlaceObject2Tag','PlaceObject3Tag'):
                m=t.find('matrix'); ct=t.find('colorTransform')
                p={'depth':int(t.get('depth')),'cid':int(t.get('characterId')) if t.get('characterId') else None,'move':t.get('placeFlagMove')=='true',
                   'name':t.get('name'),'clip':int(t.get('clipDepth')) if t.get('placeFlagHasClipDepth')=='true' else None,
                   'ratio':t.get('ratio'),
                   'm':None if m is None else tuple(f(m,k,d) for k,d in(('scaleX',1),('rotateSkew0',0),('rotateSkew1',0),('scaleY',1),('translateX',0),('translateY',0))),
                   'ms':None if m is None else (m.get('hasScale')=='true'),
                   'ct':None if ct is None else tuple(int(ct.get(k,'0')) for k in('redMultTerm','greenMultTerm','blueMultTerm','alphaMultTerm','redAddTerm','greenAddTerm','blueAddTerm','alphaAddTerm')),
                   'filters':t.find('surfaceFilterList') is not None,'blend':t.get('blendMode'),'ca':t.get('placeFlagHasClipActions')=='true'}
                cur.append(p)
            elif tt=='RemoveObject2Tag' or tt=='RemoveObjectTag': cur.append({'rm':int(t.get('depth'))})
            elif tt=='ShowFrameTag': frames.append(cur);cur=[]
            elif tt=='DoActionTag': cur.append({'as':True})
            else: others[tt]+=1
        sprites[sid]=frames; el.clear()
    elif ty=='DefineButton2Tag':
        sprites[int(el.get('buttonId'))]=[[{'depth':int(r.get('placeDepth')),'cid':int(r.get('characterId')),'m':None,'ct':None,'clip':None,'ratio':None,'filters':False,'blend':None,'move':False,'name':None,'ca':False} for r in el.iter('item') if r.get('type')=='BUTTONRECORD' and r.get('buttonStateUp')=='true']]
        el.clear()
    elif ty=='ExportAssetsTag':
        for i,n in zip([int(x.text) for x in el.find('tags')],[x.text for x in el.find('names')]): exports[i]=n
        el.clear()
    elif ty and ty.startswith('DefineBits'): 
        bitmaps[int(el.get('characterID',el.get('characterId','0')))]=ty
    elif ty and ty.startswith('DefineMorph'): morph+=1
pickle.dump((shapes,sprites,exports,bitmaps,dict(others)),open(SP+'model.pkl','wb'))
print(len(shapes),len(sprites),len(exports),len(bitmaps),others,'morph',morph)

import zlib,struct,json
d=open('../original/strategy-defense-3.swf','rb').read()
body=zlib.decompress(d[8:]); nb=body[0]>>3; p=(5+4*nb+7)//8+4
out={}
def jpegdims(b):
    i=2
    while i<len(b):
        if b[i]!=0xFF: i+=1; continue
        m=b[i+1]
        if m in (0xC0,0xC1,0xC2): return struct.unpack('>HH',b[i+5:i+9])[::-1]
        if m in (0xD8,0xD9,0x01) or 0xD0<=m<=0xD7: i+=2; continue
        l=struct.unpack('>H',b[i+2:i+4])[0]; i+=2+l
    return None
while p<len(body):
    h=struct.unpack_from('<H',body,p)[0]; t=h>>6; l=h&63; p+=2
    if l==63: l=struct.unpack_from('<I',body,p)[0]; p+=4
    b=body[p:p+l]
    if t in(6,21,35,90):
        cid=struct.unpack_from('<H',b)[0]; off=2+(4 if t in(35,90) else 0)
        jb=b[off:]
        # may contain erroneous header bytes before SOI
        k=jb.find(b'\xff\xd8'); dims=jpegdims(jb[k:]) if k>=0 else None
        if jb[:4]==b'\x89PNG': dims=struct.unpack('>II',jb[16:24])
        out[cid]={'type':{6:'JPEG1',21:'JPEG2',35:'JPEG3',90:'JPEG4'}[t],'bytes':l,'dims':dims}
    elif t in(20,36):
        cid,fmt,w,hh=struct.unpack_from('<HBHH',b); out[cid]={'type':'Lossless%d'%(1 if t==20 else 2),'bytes':l,'dims':(w,hh),'fmt':fmt}
    p+=l
json.dump(out,open('bitmaps.json','w'))
tot=sum(v['bytes'] for v in out.values()); print(len(out),tot)
import collections
c=collections.Counter(); 
for v in out.values(): c[v['type']]+=v['bytes']
print(c); print(sum((v['dims'] or (0,0))[0]*(v['dims'] or (0,0))[1] for v in out.values())/1e6,'Mpx')

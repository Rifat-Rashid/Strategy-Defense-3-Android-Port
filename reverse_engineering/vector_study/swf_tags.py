import zlib,struct,collections,sys
d=open('../original/strategy-defense-3.swf','rb').read()
sig=d[:3]; print(sig,len(d))
body=zlib.decompress(d[8:]) if sig==b'CWS' else d[8:]
print('uncompressed',len(body))
nb=(body[0]>>3); rl=(5+4*nb+7)//8; p=rl+4
names={2:'DefineShape',22:'DefineShape2',32:'DefineShape3',83:'DefineShape4',39:'DefineSprite',46:'DefineMorphShape',84:'DefineMorphShape2',20:'DefineBitsLossless',36:'DefineBitsLossless2',6:'DefineBits',21:'DefineBitsJPEG2',35:'DefineBitsJPEG3',90:'DefineBitsJPEG4',14:'DefineSound',45:'SoundStreamHead2',18:'SoundStreamHead',19:'SoundStreamBlock',37:'DefineEditText',11:'DefineText',33:'DefineText2',34:'DefineButton2',7:'DefineButton',12:'DoAction',82:'DoABC',76:'SymbolClass',56:'ExportAssets',26:'PlaceObject2',70:'PlaceObject3',4:'PlaceObject',28:'RemoveObject2',1:'ShowFrame',10:'DefineFont',48:'DefineFont2',75:'DefineFont3',62:'DefineFontInfo2',13:'DefineFontInfo',88:'DefineFontName',73:'DefineFontAlignZones'}
C=collections.defaultdict(lambda:[0,0])
filt=0;blend=0;cxform_add=0;clip=0
types={}
while p<len(body):
    h=struct.unpack_from('<H',body,p)[0]; t=h>>6; l=h&63; p+=2
    if l==63: l=struct.unpack_from('<I',body,p)[0]; p+=4
    n=names.get(t,'tag%d'%t); C[n][0]+=1; C[n][1]+=l+2
    p+=l
for k,v in sorted(C.items(),key=lambda x:-x[1][1])[:25]: print(f'{k:22s} count={v[0]:6d} bytes={v[1]:9d}')

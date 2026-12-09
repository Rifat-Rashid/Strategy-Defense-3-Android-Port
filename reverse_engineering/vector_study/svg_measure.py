import os,re,zlib,pickle,collections,io,zipfile,json
SP=__import__('os').environ.get('VECTOR_STUDY_WORK', 'build/vector_study') + '/'
shapes,sprites,exports,bitmaps,others=pickle.load(open(SP+'model.pkl','rb'))
def minify(s):
    s=re.sub(r'<\?xml[^>]*\?>','',s); s=re.sub(r'<!--.*?-->','',s,flags=re.S)
    s=re.sub(r'>\s+<','><',s); s=re.sub(r'\s+',' ',s)
    # round path numbers to 2 decimals
    s=re.sub(r'(\d+\.\d{3,})',lambda m:('%.2f'%float(m.group(1))).rstrip('0').rstrip('.'),s)
    return s.strip()
def strip_b64(s): return re.sub(r'data:image/[A-Za-z]+;base64,[A-Za-z0-9+/=]+','data:',s)
tot=collections.Counter(); per=[]
allmin=io.BytesIO(); z=zipfile.ZipFile(allmin,'w',zipfile.ZIP_DEFLATED,compresslevel=9)
for f in os.listdir(SP+'shapes_svg'):
    sid=int(re.search(r'(\d+)',f).group(1)); s=open(SP+'shapes_svg/'+f,encoding='utf8').read()
    has_b64='base64' in s
    nb=len(s); m=minify(s); nm=len(m); nd=len(zlib.compress(m.encode(),9))
    sb=strip_b64(m); nsb=len(sb); ndsb=len(zlib.compress(sb.encode(),9))
    k='bitmap-filled' if has_b64 else 'pure vector'
    tot[k+' raw']+=nb; tot[k+' min']+=nm; tot[k+' min+deflate']+=nd; tot[k+' n']+=1
    tot[k+' min,no-b64']+=nsb; tot[k+' min+deflate,no-b64']+=ndsb
    z.writestr(f,sb)
    per.append((sid,nb,nm,nd,has_b64,shapes[sid]['nst']+shapes[sid]['ncur']))
z.close()
for k,v in sorted(tot.items()): print(k,v)
print('solid-ish zip of all minified svgs (b64 stripped):',len(allmin.getvalue()))
# whole-SWF-style: concatenated deflate
cat=b''.join(strip_b64(minify(open(SP+'shapes_svg/'+f,encoding='utf8').read())).encode() for f in sorted(os.listdir(SP+'shapes_svg')))
print('concatenated min no-b64',len(cat),'deflate9',len(zlib.compress(cat,9)))
# bytes per edge for pure-vector
pv=[(e,nd) for sid,nb,nm,nd,b,e in per if not b and e>0]
print('pure vector: deflated bytes per edge %.2f'%(sum(n for e,n in pv)/sum(e for e,n in pv)))
json.dump(per,open('svg_per_shape.json','w'))

import sys,struct,json,pathlib,gzip,io
import numpy as np
from PIL import Image
src=pathlib.Path(sys.argv[1])
out=pathlib.Path(sys.argv[2])
textures={};models={}
def image(data):
 if data not in textures:
  im=Image.open(io.BytesIO(data)).convert("RGBA");im.thumbnail((1024,1024),Image.LANCZOS)
  textures[data]=(32+len(textures),*im.size,im.tobytes())
 return textures[data][0]
for file in sorted(src.glob("*/*.glb")):
 i={'080a':80,'080b':90,'080c':91}.get(file.stem) or int(file.stem)
 b=file.read_bytes();end=20+struct.unpack_from('<I',b,12)[0];g=json.loads(b[20:end])
 def view(k):
  v=g['bufferViews'][k];p=end+8+v.get('byteOffset',0);return b[p:p+v['byteLength']]
 def read(k):
  a=g['accessors'][k];d={5126:'f',5123:'H',5125:'I',5121:'B'}[a['componentType']]
  return np.frombuffer(view(a['bufferView']),d,offset=a.get('byteOffset',0)).reshape(a['count'],-1)
 parts=[]
 for n in g['nodes']:
  if 'mesh' not in n:continue
  assert not set(n)&{'rotation','translation','scale','matrix'}
  for p in g['meshes'][n['mesh']]['primitives']:
   m=g['materials'][p['material']];a=p['attributes'];q=m.get('pbrMetallicRoughness',{})
   tex=0
   if 'baseColorTexture' in q:
    tex=image(view(g['images'][g['textures'][q['baseColorTexture']['index']]['source']]['bufferView']))
   pos=read(a['POSITION'])[:,[0,2,1]].copy();pos[:,1]*=-1
   norm=read(a['NORMAL'])[:,[0,2,1]].copy();norm[:,1]*=-1
   uv=read(a['TEXCOORD_0']) if 'TEXCOORD_0' in a else np.zeros((len(pos),2))
   color=np.array(q.get('baseColorFactor',[1]*4)[:3])**.4545
   shade=np.clip(.69+norm.dot([-.17,-.18,.39]),.42,1.12)
   col=shade[:,None]*color+np.array(m.get('emissiveFactor',[0]*3))*.4
   data=np.hstack((uv,col,pos))[read(p['indices']).ravel()].astype('f')
   parts.append((n['name'],tex,data))
 def save(num,parts):
  if not parts:return
  xyz=np.vstack([d[:,5:] for _,_,d in parts]);lo=xyz.min(0);hi=xyz.max(0)
  print(num,np.round(lo,3),np.round(hi,3))
  groups={}
  for _,t,d in parts:
   d=d.copy();d[:,5:]=(d[:,5:]-(lo+hi)/2)/np.maximum(hi-lo,.000001)
   groups.setdefault(t,[]).append(d)
  models[num]={k:np.vstack(v) for k,v in groups.items()}
 save(i,parts)
 if i==58:save(158,[p for p in parts if 'Pillar' in p[0] or 'Sill' in p[0]])
 if i==64:save(164,[p for p in parts if 'Span_' in p[0] and 'ROOT' not in p[0]])
for i in (83,85,86,87,88):
 t=image((src/('%03d'%i)/('%03d_albedo.png'%i)).read_bytes())
 models[i]={t:np.array([[x,1-z,1,1,1,x-.5,0,z-.5] for x,z in [(0,0),(1,0),(1,1),(0,0),(1,1),(0,1)]],'f')}
with gzip.open(out,'wb',compresslevel=3) as f:
 def ints(*a):f.write(struct.pack('<'+'i'*len(a),*a))
 ints(len(textures))
 for t,w,h,b in textures.values():ints(t,w,h);f.write(b)
 ints(len(models))
 for i,m in models.items():
  ints(i,len(m))
  for t,d in m.items():ints(t,len(d));f.write(d.tobytes())
print(len(textures),len(models))

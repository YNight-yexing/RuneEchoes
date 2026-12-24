import bpy,sys,pathlib,bmesh,random
from mathutils import Vector
root=pathlib.Path(sys.argv[-1])
dst=pathlib.Path(__file__).parent/'Meshes'
dst.mkdir(exist_ok=True)
for path in sorted(root.glob('*/*.glb')):
 i={'080a':80,'080b':90,'080c':91}.get(path.stem) or int(path.stem)
 bpy.ops.wm.read_factory_settings(use_empty=True)
 bpy.ops.import_scene.gltf(filepath=str(path))
 bpy.ops.object.select_all(action='DESELECT')
 meshes=[o for o in bpy.context.scene.objects if o.type=='MESH']
 for o in meshes:o.select_set(True)
 bpy.context.view_layer.objects.active=meshes[0]
 bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM')
 if len(meshes)>1:bpy.ops.object.join()
 o=bpy.context.object
 bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
 bpy.ops.object.origin_set(type='ORIGIN_GEOMETRY',center='BOUNDS')
 o.location=(0,0,0)
 if i in (1,4):
  bm=bmesh.new();bm.from_mesh(o.data)
  bmesh.ops.remove_doubles(bm,verts=list(bm.verts),dist=.00001)
  axis=1 if i==1 else 2
  for variant in range(3):
   b=bm.copy(); rng=random.Random(i*31+variant); seen=set(); count=0
   for v in b.verts:
    if v in seen:continue
    group={v};stack=[v]
    while stack:
     w=stack.pop()
     for e in w.link_edges:
      x=e.other_vert(w)
      if x not in group:group.add(x);stack.append(x)
    seen.update(group)
    if max(w.co.x for w in group)-min(w.co.x for w in group)>.88*o.dimensions.x:continue
    shift=rng.uniform(-.024,.024) if i==1 else rng.uniform(-.002,.002)
    if i==1 and rng.random()<.055:shift=.065
    for w in group:w.co[axis]+=shift
    count+=1
   b.to_mesh(o.data);b.free();o.data.update()
   print('RELIEF',i,variant,count,flush=True)
   o.name=o.data.name='R'+str(i+variant*100)
   bpy.ops.export_scene.gltf(filepath=str(dst/(o.name+'.glb')),use_selection=True)
  bm.free()
 else:
  o.name=o.data.name='R'+str(i)
  bpy.ops.export_scene.gltf(filepath=str(dst/(o.name+'.glb')),use_selection=True)


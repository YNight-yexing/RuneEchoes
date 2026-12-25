import unreal as u, pathlib
root=pathlib.Path(__file__).parent
lib=u.EditorAssetLibrary
for p in sorted((root/'Originals').glob('*.glb')):
 if 17<=int(p.stem[1:])<=27:continue
 if 58<=int(p.stem[1:])<=68:p=root/'Meshes'/p.name
 dest='/Game/Original/'+p.stem
 path=dest+'/'+p.stem+'/StaticMeshes/'+p.stem
 if not lib.does_asset_exist(path):
  t=u.AssetImportTask()
  for k,v in dict(filename=str(p),destination_path=dest,automated=True,replace_existing=True,save=True).items():t.set_editor_property(k,v)
  u.AssetToolsHelpers.get_asset_tools().import_asset_tasks([t])
  meshes=[a for a in t.get_objects() if isinstance(a,u.StaticMesh)]
  if len(meshes)!=1:raise RuntimeError(str(p))
  m=meshes[0]
  if m.get_path_name().split('.')[0]!=path:
   if not lib.rename_asset(m.get_path_name(),path):raise RuntimeError(str(m))
  lib.save_loaded_asset(m,False)
 u.log_warning('SOURCE '+path)
exec((root/'materials.py').read_text(encoding='utf-8-sig').replace('/Game/Relics','/Game/Original').replace("  lib.save_loaded_asset(copy,False)","  copy.set_editor_property('used_with_nanite',True)\n  lib.save_loaded_asset(copy,False)"))


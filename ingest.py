import unreal as u,pathlib
root=pathlib.Path(__file__).parent
for p in sorted((root/'Meshes').glob('*.glb')):
 dest='/Game/Relics/'+p.stem
 lib=u.EditorAssetLibrary
 if lib.does_asset_exist(dest+'/'+p.stem+'/StaticMeshes/'+p.stem):continue
 t=u.AssetImportTask()
 for k,v in dict(filename=str(p),destination_path=dest,automated=True,replace_existing=True,save=True).items():t.set_editor_property(k,v)
 u.AssetToolsHelpers.get_asset_tools().import_asset_tasks([t])
 meshes=[a for a in t.get_objects() if isinstance(a,u.StaticMesh)]
 u.log_warning('IMPORTED '+str(p)+' '+str([a.get_path_name() for a in meshes]))
 if len(meshes)!=1:raise RuntimeError(str(p))
 with open(root/'paths.txt','a') as out:print(p.stem[1:],meshes[0].get_path_name(),file=out)



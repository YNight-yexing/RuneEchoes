import unreal as u
lib=u.EditorAssetLibrary
for path in lib.list_assets('/Game/Relics/Shared'):
 m=lib.load_asset(path)
 m.set_editor_property('used_with_nanite',True)
 lib.save_loaded_asset(m,False)
 u.log_warning('FIXED '+path)

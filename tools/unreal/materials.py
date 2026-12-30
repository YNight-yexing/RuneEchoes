import unreal as u

lib = u.EditorAssetLibrary
seen = {}
for path in lib.list_assets("/Game/Original"):
    if "/Materials/" not in path:
        continue
    mat = lib.load_asset(path)
    base = mat
    while isinstance(base, u.MaterialInstanceConstant):
        base = base.get_editor_property("parent")
    if base not in seen:
        u.log_warning("BASE " + str(base))
        if base.get_path_name().startswith("/Game/"):
            copy = base
        else:
            dst = "/Game/Original/Shared/" + base.get_name()
            copy = (
                lib.load_asset(dst)
                if lib.does_asset_exist(dst)
                else lib.duplicate_asset(base.get_path_name(), dst)
            )
        copy.set_editor_property("used_with_instanced_static_meshes", True)
        copy.set_editor_property("used_with_nanite", True)
        lib.save_loaded_asset(copy, False)
        seen[base] = copy
    if base != mat:
        u.MaterialEditingLibrary.set_material_instance_parent(mat, seen[base])
        lib.save_loaded_asset(mat, False)
u.log_warning("DONE " + str(len(seen)))

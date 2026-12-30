import unreal as u, pathlib

lib = u.EditorAssetLibrary
for k in [28]:
    p = (pathlib.Path(__file__).resolve().parents[2] / "assets") / f"Body{k}.glb"
    if lib.does_asset_exist(f"/Game/Original/Rig/Body{k}/SkeletalMeshes/Body{k}"):
        continue
    t = u.AssetImportTask()
    for a, v in dict(
        filename=str(p),
        destination_path="/Game/Original/Rig",
        automated=True,
        replace_existing=True,
        save=True,
    ).items():
        t.set_editor_property(a, v)
    u.AssetToolsHelpers.get_asset_tools().import_asset_tasks([t])
    for o in t.get_objects():
        if isinstance(o, u.SkeletalMesh):
            u.log_warning("BODY " + o.get_path_name())
for path in lib.list_assets("/Game/Original/Rig"):
    if "/Materials/" in path:
        m = lib.load_asset(path)
        if isinstance(m, u.MaterialInstanceConstant):
            b = m.get_editor_property("parent")
            while isinstance(b, u.MaterialInstanceConstant):
                b = b.get_editor_property("parent")
            parent = lib.load_asset("/Game/Original/Shared/" + b.get_name())
            parent.set_editor_property("used_with_skeletal_mesh", True)
            lib.save_loaded_asset(parent, False)
            u.MaterialEditingLibrary.set_material_instance_parent(m, parent)
            lib.save_loaded_asset(m, False)
u.log_warning(str(dir(u.TexturePowerOfTwoSetting)))
n = 0
for path in lib.list_assets("/Game/Original"):
    if "/Textures/" not in path:
        continue
    tex = lib.load_asset(path)
    if not isinstance(tex, u.Texture2D):
        continue
    w, h = tex.blueprint_get_size_x(), tex.blueprint_get_size_y()
    size = 8192 if "/R78/" in path else 2048
    tex.set_editor_property(
        "power_of_two_mode", u.TexturePowerOfTwoSetting.RESIZE_TO_SPECIFIC_RESOLUTION
    )
    tex.set_editor_property("resize_during_build_x", size)
    tex.set_editor_property("resize_during_build_y", max(4, round(h * size / max(1, w) / 4) * 4))

    lib.save_loaded_asset(tex, False)
    n += 1
    if n % 30 == 0:
        u.SystemLibrary.collect_garbage()
u.log_warning("HDCOUNT " + str(n))

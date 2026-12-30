import unreal as u

L = u.EditorAssetLibrary
E = u.MaterialEditingLibrary
dst = "/Game/Original/Nocturne"


def make(name):
    m = (
        L.load_asset(dst + "/" + name)
        if L.does_asset_exist(dst + "/" + name)
        else u.AssetToolsHelpers.get_asset_tools().create_asset(
            name, dst, u.Material, u.MaterialFactoryNew()
        )
    )
    E.delete_all_material_expressions(m)
    m.set_editor_property("shading_model", u.MaterialShadingModel.MSM_UNLIT)
    m.set_editor_property("two_sided", True)
    m.set_editor_property("used_with_instanced_static_meshes", True)
    return m


def finish(m):
    E.recompile_material(m)
    L.save_loaded_asset(m, False)


for name, color in [("Violet", (1.32, 0.018, 3.6)), ("LiftGold", (3.1, 1.36, 0.22))]:
    m = make(name)
    c = E.create_material_expression(m, u.MaterialExpressionConstant3Vector, -280, 0)
    c.set_editor_property("constant", u.LinearColor(*color, 1))
    E.connect_material_property(c, "", u.MaterialProperty.MP_EMISSIVE_COLOR)
    finish(m)
m = make("Range")
m.set_editor_property("blend_mode", u.BlendMode.BLEND_MASKED)
m.set_editor_property("opacity_mask_clip_value", 0.22)
for path in L.list_assets("/Game/Original/R80/"):
    if "/Textures/" in path:
        tx = L.load_asset(path)
        u.log_warning("ALPHA " + path + str(tx.get_editor_property("srgb")))
        if tx.get_editor_property("srgb"):
            tex = tx
s = E.create_material_expression(m, u.MaterialExpressionTextureSample, -570, 0)
s.set_editor_property("texture", tex)
assert E.connect_material_property(s, "A", u.MaterialProperty.MP_OPACITY_MASK)
assert E.connect_material_property(s, "RGB", u.MaterialProperty.MP_EMISSIVE_COLOR)
finish(m)
u.log_warning("LOOKOK")

import unreal as u
from pathlib import Path

root = Path(__file__).resolve().parents[2] / "assets"
src = next((root / "UE5_Nocturne_Forge_Pack/HDRIs").glob("*04*.exr"))
dst = "/Game/Original/Nocturne"
lib = u.EditorAssetLibrary
tools = u.AssetToolsHelpers.get_asset_tools()


def setup(obj, **kw):
    for k, v in kw.items():
        obj.set_editor_property(k, v)
    return obj


t = setup(
    u.AssetImportTask(),
    filename=str(src),
    destination_path=dst,
    automated=True,
    replace_existing=True,
    save=True,
)
if not lib.does_asset_exist(dst + "/" + src.stem):
    tools.import_asset_tasks([t])
tex = lib.load_asset(dst + "/" + src.stem)
setup(
    tex,
    compression_settings=u.TextureCompressionSettings.TC_HDR_COMPRESSED,
    srgb=False,
    never_stream=True,
    max_texture_size=8192,
)
lib.save_loaded_asset(tex, False)
edit = u.MaterialEditingLibrary
m = (
    lib.load_asset(dst + "/Night")
    if lib.does_asset_exist(dst + "/Night")
    else tools.create_asset("Night", dst, u.Material, u.MaterialFactoryNew())
)
edit.delete_all_material_expressions(m)
setup(
    m,
    two_sided=True,
    is_sky=True,
    shading_model=u.MaterialShadingModel.MSM_UNLIT,
    used_with_instanced_static_meshes=True,
)


def node(cls, x):
    return edit.create_material_expression(m, cls, x, 0)


cam = node(u.MaterialExpressionCameraVectorWS, -1000)
uv = setup(
    node(u.MaterialExpressionCustom, -800),
    code="return float2(0.5+atan2(-D.y,-D.x)*0.159154943,acos(clamp(-D.z,-1.0,1.0))*0.318309886);",
    output_type=u.CustomMaterialOutputType.CMOT_FLOAT2,
    inputs=[setup(u.CustomInput(), input_name="D")],
)
sample = setup(
    node(u.MaterialExpressionTextureSample, -600),
    texture=tex,
    sampler_type=u.MaterialSamplerType.SAMPLERTYPE_LINEAR_COLOR,
)
gain = setup(node(u.MaterialExpressionMultiply, -250), const_b=2.3)
assert edit.connect_material_expressions(cam, "", uv, "D")
assert edit.connect_material_expressions(uv, "", sample, "UVs")
assert edit.connect_material_expressions(sample, "RGB", gain, "A")
assert edit.connect_material_property(gain, "", u.MaterialProperty.MP_EMISSIVE_COLOR)
edit.recompile_material(m)
lib.save_loaded_asset(m, False)
u.log_warning("NIGHTOK " + str(tex.blueprint_get_size_x()))

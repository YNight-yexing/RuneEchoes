import unreal as u

L = u.EditorAssetLibrary
E = u.MaterialEditingLibrary
dst = "/Game/Original/Nocturne"
m = (
    L.load_asset(dst + "/Tide")
    if L.does_asset_exist(dst + "/Tide")
    else u.AssetToolsHelpers.get_asset_tools().create_asset(
        "Tide", dst, u.Material, u.MaterialFactoryNew()
    )
)
E.delete_all_material_expressions(m)
m.set_editor_property("used_with_instanced_static_meshes", True)
m.set_editor_property("two_sided", True)
m.set_editor_property("tangent_space_normal", False)


def node(cls, x, y):
    return E.create_material_expression(m, cls, x, y)


uv = node(u.MaterialExpressionTextureCoordinate, -1250, 0)
clock = node(u.MaterialExpressionTime, -1250, 230)


def wave(code, y, typ=u.CustomMaterialOutputType.CMOT_FLOAT3):
    w = node(u.MaterialExpressionCustom, -860, y)
    args = []
    for key in ["P", "T"]:
        a = u.CustomInput()
        a.set_editor_property("input_name", key)
        args.append(a)
    w.set_editor_property("inputs", args)
    w.set_editor_property("output_type", typ)
    w.set_editor_property("code", code)
    assert E.connect_material_expressions(uv, "", w, "P")
    assert E.connect_material_expressions(clock, "", w, "T")
    return w


def bind(n, k, out=""):
    assert E.connect_material_property(n, out, getattr(u.MaterialProperty, "MP_" + k))


def constant(k, v, y):
    c = node(u.MaterialExpressionConstant, -270, y)
    c.set_editor_property("r", v)
    bind(c, k)


common = """float a=dot(P,float2(18,31))+T*1.45;
float b=dot(P,float2(33,-14))-T*1.13;
float c=dot(P,float2(-11,22))+T*.77;
"""
bind(
    wave(common + "return float3(0,0,2.6*sin(a)+1.7*sin(b)+1.1*sin(c));", 520),
    "WORLD_POSITION_OFFSET",
)
bind(
    wave(
        common
        + """float2 grad=float2(18,31)*2.6*cos(a)+float2(33,-14)*1.7*cos(b)+float2(-11,22)*1.1*cos(c);
float2 q=P+.009*float2(sin(b),cos(a));
grad+=float2(22,38)*sin(dot(q,float2(84,131))+T*2.7)+float2(-23,16)*sin(dot(q,float2(-205,107))-T*3.1);
grad+=float2(10,14)*cos(dot(q,float2(413,207))+T*3.7);
return normalize(float3(-grad/600,1));""",
        240,
    ),
    "NORMAL",
)
tex = L.load_asset("/Game/Original/R84/R84/Textures/084_albedo")
s = node(u.MaterialExpressionTextureSample, -550, -200)
s.set_editor_property("texture", tex)
w = wave(
    common
    + "return P*.84+.064+.008*float2(sin(a)+cos(c),sin(b)+cos(a))+.022*float2(sin(T*.43),cos(T*.52));",
    -210,
    u.CustomMaterialOutputType.CMOT_FLOAT2,
)
assert E.connect_material_expressions(w, "", s, "UVs")
bind(s, "BASE_COLOR", "RGB")
glow = node(u.MaterialExpressionMultiply, -250, -140)
glow.set_editor_property("const_b", 0.22)
assert E.connect_material_expressions(s, "RGB", glow, "A")
bind(glow, "EMISSIVE_COLOR")
constant("ROUGHNESS", 0.245, 90)
constant("SPECULAR", 0.32, 155)
E.recompile_material(m)
L.save_loaded_asset(m, False)
u.log_warning("TIDEOK")

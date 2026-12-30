import bpy, pathlib
from mathutils import Vector

for k in [28]:
    bpy.ops.wm.read_factory_settings(use_empty=True)
    root = pathlib.Path(__file__).resolve().parents[2] / "assets"
    bpy.ops.import_scene.gltf(filepath=str(root / "Originals" / f"R{k}.glb"))
    mesh = next(o for o in bpy.context.scene.objects if o.type == "MESH")
    bpy.context.view_layer.objects.active = mesh
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    bpy.ops.object.origin_set(type="ORIGIN_GEOMETRY", center="BOUNDS")
    center = mesh.location.copy()
    mesh.location = (0, 0, 0)
    arm = bpy.data.armatures.new("Skeleton")
    rig = bpy.data.objects.new(f"Rig{k}", arm)
    bpy.context.collection.objects.link(rig)
    bpy.context.view_layer.objects.active = rig
    bpy.ops.object.mode_set(mode="EDIT")

    def bone(name, x, z, parent):
        b = arm.edit_bones.new(name)
        b.head = Vector((x, 0, z)) - center
        b.tail = b.head + Vector((0, 0, 0.12))
        if parent:
            b.parent = arm.edit_bones[parent]

    bone("Base", 0, 0, None)
    if k == 28:
        bone("Spine", 0, 1.2, "Base")
        bone("Head", 0, 2.12, "Spine")
        for s, j in [("Left", -1), ("Right", 1)]:
            bone(s + "Arm", j * 0.4, 1.98, "Spine")
            bone(s + "Elbow", j * 0.61, 1.6, s + "Arm")
    bpy.ops.object.mode_set(mode="OBJECT")
    groups = {b.name: mesh.vertex_groups.new(name=b.name) for b in arm.bones}

    def ramp(t):
        return min(1, max(0, t))

    for v in mesh.data.vertices:
        x, y, z = v.co + center
        side = "Left" if x < 0 else "Right"
        armW = (
            ramp((abs(x) - 0.39) / 0.19) * ramp((2.24 - z) / 0.19) * ramp((z - 0.98) / 0.32)
            if x > -0.73
            else ramp((2.35 - z) / 0.24)
        )
        elbow = ramp((1.75 - z) / 0.26)
        head = ramp((z - 2.08) / 0.18)
        spine = ramp((z - 0.95) / 0.55)
        weights = {
            side + "Arm": armW * (1 - elbow),
            side + "Elbow": armW * elbow,
            "Base": (1 - armW) * (1 - spine),
            "Spine": (1 - armW) * spine * (1 - head),
            "Head": (1 - armW) * head,
        }
        for key, w in weights.items():
            if w > 0:
                groups[key].add([v.index], w, "REPLACE")
    mesh.parent = rig
    mesh.modifiers.new("Skin", "ARMATURE").object = rig
    mesh.name = mesh.data.name = f"Body{k}"
    bpy.ops.export_scene.gltf(
        filepath=str(root / f"Body{k}.glb"), export_skins=True, export_animations=False
    )

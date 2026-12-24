@tool
extends Node3D
@export var glb: PackedScene = null:
 set(value):
  glb=value
  refresh()
@export_range(0.02,50,0.001,"exp") var size_factor: float = 1.0:
 set(value):
  size_factor=value
  refresh()
@export_enum("底部中心","底部左前","底部右前","底部左后","底部右后","中部中心","中部左前","中部右前","中部左后","中部右后","顶部中心","顶部左前","顶部右前","顶部左后","顶部右后") var pivot: int = 0:
 set(value):
  pivot=value
  refresh()
@export var mirror_x: bool = false:
 set(value):
  mirror_x=value
  refresh()
@export var mirror_y: bool = false:
 set(value):
  mirror_y=value
  refresh()
@export var collision: bool = true:
 set(value):
  collision=value
  refresh()
@export_storage var texture_size: Vector2i
var queued=false
func refresh():
 if is_inside_tree() and not queued:
  queued=true
  rebuild.call_deferred()
func _ready():
 rebuild()
func rebuild():
 queued=false
 for o in get_children():
  if o.has_meta("preview"):
   remove_child(o)
   o.queue_free()
 if not glb: return
 var group=Node3D.new()
 group.set_meta("preview",true)
 add_child(group)
 var obj=glb.instantiate()
 group.add_child(obj)
 var bounds=AABB()
 for o in group.find_children("*","MeshInstance3D",true,false):
  if not o.mesh: continue
  var b=(group.global_transform.affine_inverse()*o.global_transform)*o.get_aabb()
  bounds=b if not bounds.has_surface() else bounds.merge(b)
  for i in o.mesh.get_surface_count():
   var m=o.get_active_material(i)
   if m is BaseMaterial3D and m.albedo_texture:
    texture_size=m.albedo_texture.get_size()
  if collision: o.create_trimesh_collision()
 var origin=bounds.get_center()
 origin.y=bounds.position.y+floori(pivot/5.0)*bounds.size.y/2
 var k=pivot%5
 if k:
  origin.x=bounds.position.x+(bounds.size.x if k%2==0 else 0)
  origin.z=bounds.position.z+(bounds.size.z if k<=2 else 0)
 obj.position-=origin
 group.scale=Vector3(-1 if mirror_x else 1,-1 if mirror_y else 1,1)*size_factor

@tool
extends Node3D
@export var picture: Texture2D = null:
 set(value):
  picture=value
  refresh()
@export_range(0.02,50,0.001,"exp") var size_factor: float = 1.0:
 set(value):
  size_factor=value
  refresh()
@export_enum("左下","底部中心","右下","左中","中心","右中","左上","顶部中心","右上") var pivot: int = 1:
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
@export var floor_mode: bool = false:
 set(value):
  floor_mode=value
  refresh()
@export_range(1,4096,1) var pixels_per_meter: float = 512.0:
 set(value):
  pixels_per_meter=value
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
 if not picture: return
 var group=Node3D.new()
 group.set_meta("preview",true)
 add_child(group)
 texture_size=picture.get_size()
 var sprite=MeshInstance3D.new()
 var quad=QuadMesh.new()
 quad.size=Vector2(texture_size)/pixels_per_meter
 var mat=StandardMaterial3D.new()
 mat.albedo_texture=picture
 mat.cull_mode=BaseMaterial3D.CULL_DISABLED
 mat.transparency=BaseMaterial3D.TRANSPARENCY_ALPHA
 quad.material=mat
 sprite.mesh=quad
 group.add_child(sprite)
 sprite.position=Vector3(quad.size.x*(1-pivot%3)*0.5,quad.size.y*(1-floori(pivot/3.0))*0.5,0)
 if collision:
  var body=StaticBody3D.new()
  var shape=CollisionShape3D.new()
  shape.shape=BoxShape3D.new()
  shape.shape.size=Vector3(quad.size.x,quad.size.y,0.012)
  sprite.add_child(body)
  body.add_child(shape)
 group.rotation.x=-PI/2 if floor_mode else 0.0
 group.scale=Vector3(-1 if mirror_x else 1,-1 if mirror_y else 1,1)*size_factor

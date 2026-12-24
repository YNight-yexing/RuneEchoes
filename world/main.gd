extends Node3D
const S=6.0
const U=Vector3.UP
const D=[Vector3.FORWARD,Vector3.RIGHT,Vector3.BACK,Vector3.LEFT]
const C=[Color("ffbf48"),Color("43bfff"),Color("f576ff"),Color("63ffbb")]
var server=TCPServer.new()
var stream:StreamPeerTCP
var packets=PacketPeerStream.new()
var pid=-1
var cache={}
var preload_ids=[1,2,3,4,5,6,7,8,9,10,17,18,28,41,44,45,46,50,51,52,53,54,55,56,57,58,59,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75,76,77,79,81,82,84]
var loading=Label.new()
var dyn={}
var n=0
var cells=PackedByteArray()
var a=PackedFloat32Array()
var playing=false
var world=false
var waiting=false
var block_input=false
var pause_frames=0
var library=-1
var spin=0
var screen_full=false
var prev_full=false
var display_tex:ImageTexture
var ui=TextureRect.new()
var stats=Label.new()
var stage=Node3D.new()
var gallery=Node3D.new()
var cam=Camera3D.new()
var sleeve
var granite
var hand
var lamps=[]
var beams=[]
var sections=[]
var preview=false
var blank=0
var raw=PackedByteArray()
var elapsed=0.0
var smoke=""
var mat_cache={}
func _ready():
 get_window().min_size=Vector2i(960,540)
 DisplayServer.window_set_ime_active(false)
 add_child(stage)
 add_child(gallery)
 add_child(cam)
 cam.near=0.025
 cam.far=450
 cam.fov=64
 cam.current=true
 var layer=CanvasLayer.new()
 add_child(layer)
 layer.add_child(ui)
 layer.add_child(stats)
 layer.add_child(loading)
 loading.text="正在唤醒遗迹…"
 loading.set_anchors_and_offsets_preset(Control.PRESET_CENTER)
 loading.add_theme_font_size_override("font_size",26)
 loading.add_theme_color_override("font_color",Color("ffdc9b"))
 stats.position=Vector2(16,90)
 stats.add_theme_constant_override("outline_size",5)
 ui.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
 ui.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
 ui.mouse_filter=Control.MOUSE_FILTER_IGNORE
 var rock=Image.create_from_data(2048,2048,false,Image.FORMAT_RGB8,FileAccess.get_file_as_bytes("res://rock.bin"))
 rock.generate_mipmaps()
 granite=ImageTexture.create_from_image(rock)
 var env=Environment.new()
 env.background_mode=Environment.BG_SKY
 env.sky=Sky.new()
 var sky=ShaderMaterial.new()
 sky.shader=preload("res://night.gdshader")
 sky.set_shader_parameter("stars",load("res://art/078_078_albedo.png"))
 sky.set_shader_parameter("dust",load("res://art/089_089_albedo.png"))
 env.sky.sky_material=sky
 env.background_energy_multiplier=.87
 env.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
 env.ambient_light_color=Color(.7,.77,.93)
 env.ambient_light_energy=.68
 env.tonemap_mode=Environment.TONE_MAPPER_ACES
 env.ssao_enabled=true
 env.ssao_radius=.52
 env.glow_enabled=true
 env.glow_intensity=.56
 env.fog_enabled=true
 env.fog_density=.012
 env.fog_light_color=Color(.18,.28,.46)
 env.fog_sky_affect=.035
 cam.environment=env
 var sun=DirectionalLight3D.new()
 add_child(sun)
 sun.rotation_degrees=Vector3(-53,-28,0)
 sun.light_color=Color(.77,.85,1)
 sun.light_energy=1.18
 sun.shadow_enabled=true
 sun.directional_shadow_max_distance=48
 sun.shadow_bias=.043
 var fill=OmniLight3D.new()
 cam.add_child(fill)
 fill.position=Vector3(.18,.27,-.23)
 fill.omni_range=5.8
 fill.light_energy=1.25
 fill.light_color=Color(.8,.9,1)
 for j in 8:
  var l=OmniLight3D.new()
  stage.add_child(l)
  l.light_color=Color(1,.54,.225)
  l.light_energy=4.4
  l.omni_range=6.4
  l.visible=false
  lamps.append(l)
 for arg in OS.get_cmdline_user_args():
  if arg.begins_with("qa="):smoke=arg.substr(3)
 var port=30240
 while server.listen(port,"127.0.0.1")!=OK:
  port+=1
  if port>30300: return
 var base=ProjectSettings.globalize_path("res://").get_base_dir()
 if not FileAccess.file_exists(base+"/runtime/bin/javaw.exe"):base=ProjectSettings.globalize_path("res://../").simplify_path()
 pid=OS.create_process(base+"/runtime/bin/javaw.exe",["-Xmx768m","-Dsun.java2d.uiScale=1","-cp",base+"/app/RuneEchoes.jar","Bridge",str(port)])
 print("GPU ",RenderingServer.get_video_adapter_name()," Java ",pid," ",base)
 for k in preload_ids:ResourceLoader.load_threaded_request("res://art/%03d.glb"%k)
 if smoke!="":qa()
func _exit_tree():
 for item in cache.values():item.node.free()
 if not place.get_parent():place.free()
 if not horizon.get_parent():horizon.free()
 if pid>0 and OS.is_process_running(pid): OS.kill(pid)
func send(op,k,y=0):
 if stream:stream.put_data(("%d %d %d\n"%[op,k,y]).to_utf8_buffer())
func _notification(what):
 if what==NOTIFICATION_APPLICATION_FOCUS_OUT:send(6,0)
func _input(e):
 if block_input:return
 if e is InputEventKey and not e.echo:
  var k=int(e.keycode)
  k={KEY_ENTER:10,KEY_KP_ENTER:10,KEY_ESCAPE:27,KEY_SHIFT:16,KEY_LEFT:37,KEY_RIGHT:39,KEY_UP:38,KEY_DOWN:40,KEY_F11:122,KEY_F8:119,KEY_F3:114}.get(k,k)
  send(1 if e.pressed else 2,k)
 if e is InputEventMouseMotion:
  if playing and pause_frames<=0:send(3,roundi(e.screen_relative.x),roundi(e.screen_relative.y))
  else:send(4,e.position.x*1280/get_window().size.x,e.position.y*720/get_window().size.y)
 if e is InputEventMouseButton and e.button_index==1 and e.pressed:
  send(5,e.position.x*1280/get_window().size.x,e.position.y*720/get_window().size.y)
func _process(dt):
 elapsed+=dt
 pause_frames-=1
 if not stream:
  if server.is_connection_available():
   stream=server.take_connection()
   stream.set_no_delay(true)
   server.stop()
  elif elapsed>15:stats.text="Java connection failed"
  return
 stream.poll()
 if stream.get_status()!=StreamPeerTCP.STATUS_CONNECTED:
  get_tree().quit()
  return
 var available=stream.get_available_bytes()
 if available:
  raw.append_array(stream.get_data(available)[1])
 var offset=0
 var latest
 var pixels
 while raw.size()-offset>=4:
  var count=raw.decode_u32(offset)
  if raw.size()-offset<count+4:break
  offset+=4
  var end=offset+count
  var opt=offset+24
  if raw.decode_u32(offset):
   var size=raw.decode_u32(opt)
   opt+=4+size*size+5640
  latest=raw.slice(offset,opt)
  if opt<end:pixels=raw.slice(opt,end)
  offset=end
 if offset:raw=raw.slice(offset)
 if pixels:
  var bytes=pixels.decompress(3686400,FileAccess.COMPRESSION_DEFLATE)
  if bytes.size()==3686400:
   var im=Image.create_from_data(1280,720,false,Image.FORMAT_RGBA8,bytes)
   if not display_tex:
    display_tex=ImageTexture.create_from_image(im)
    var shader=Shader.new()
    shader.code="shader_type canvas_item; void fragment(){COLOR=texture(TEXTURE,UV).bgra;}"
    ui.material=ShaderMaterial.new()
    ui.material.shader=shader
    ui.texture=display_tex
   else:display_tex.update(im)
 if latest:
  if latest.decode_u32(0)==2 and not waiting:
   loading.show()
   set_process(false)
   await RenderingServer.frame_post_draw
   set_process(true)
  sync(latest)
  loading.visible=latest.decode_u32(0)==2
 if stats.visible:stats.text=str(Engine.get_frames_per_second())+" FPS   "+RenderingServer.get_video_adapter_name()+"   "+str(get_window().size)
func sync(b):
 world=b.decode_u32(0)>0
 playing=b.decode_u32(4)>0
 screen_full=b.decode_u32(8)>0
 if screen_full!=prev_full:
  get_window().mode=Window.MODE_FULLSCREEN if screen_full else Window.MODE_WINDOWED
  prev_full=screen_full
 stats.visible=b.decode_u32(12)>0
 var id=b.decode_u32(16)
 var angle=b.decode_s32(20)
 var mode=Input.MOUSE_MODE_CAPTURED if playing else Input.MOUSE_MODE_VISIBLE
 if Input.mouse_mode!=mode:
  Input.mouse_mode=mode
  pause_frames=3
 stage.visible=world
 gallery.visible=id>0
 if hand:
  hand.visible=world
  sleeve.visible=world
 if id>0:
  cam.position=Vector3(0,1.2,5)
  cam.look_at(Vector3.ZERO)
  if library!=id:
   for child in gallery.get_children():child.queue_free()
   var item=model(id,gallery,Vector3.ZERO,Vector3.ONE)
   item.scale*=4.2*cache[id].size/cache[id].size[cache[id].size.max_axis_index()]
  gallery.rotation.y=deg_to_rad(angle)
 library=id
 if not world:return
 n=b.decode_u32(24)
 var grid=b.slice(28,28+n*n)
 a=b.slice(28+n*n).to_float32_array()
 if b.decode_u32(0)==2 and not waiting:
  waiting=true
  allow_play()
 if b.decode_u32(0)==1:waiting=false
 if grid!=cells:
  print("build start ",Time.get_ticks_msec())
  cells=grid
  build()
  print("build end ",Time.get_ticks_msec())

 cam.position=Vector3(a[0],.205+a[5]+a[90],a[1])*S
 cam.rotation=Vector3(a[3],-PI/2-a[2],0)
 update_scene()
func allow_play():
 block_input=true
 await RenderingServer.frame_post_draw
 await RenderingServer.frame_post_draw
 send(8,1)
 block_input=false
 pause_frames=4
func cell(i):
 var k=int(i)
 return Vector3(k%n+.5,0,floori(float(k)/n)+.5)
func model(id,parent,p,dim,yaw=0.0):
 var variant=164 if id==64 and parent==place else id
 if not cache.has(variant):
  var path="res://art/"+str({80:"080a",90:"080b",91:"080c"}.get(id,"%03d"%(58 if id==158 else id)))
  var root=Node3D.new()
  if id in [83,85,86,87,88]:
   var q=MeshInstance3D.new()
   q.mesh=QuadMesh.new()
   var m=StandardMaterial3D.new()
   m.albedo_texture=load(path+".png")
   m.transparency=BaseMaterial3D.TRANSPARENCY_ALPHA
   m.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
   q.mesh.material=m
   root.add_child(q)
  else:
   var name_id=58 if id==158 else id
   var scene
   if name_id in preload_ids:
    scene=ResourceLoader.load_threaded_get(path+".glb")
    preload_ids.erase(name_id)
   else:scene=load(path+".glb")
   root.add_child(scene.instantiate())
  if id==64 and parent==place:root.get_child(0).rotate_y(deg_to_rad(26))
  var bounds=AABB()
  for o in root.find_children("*","MeshInstance3D",true,false):
   if id==158 and not ("Pillar" in o.name or "Sill" in o.name):
    o.visible=false
    continue
   if id==64 and parent==place and not "Span_" in o.name:
    o.visible=false
    continue
   var x=o.transform
   var par=o.get_parent()
   while par!=root:
    x=par.transform*x
    par=par.get_parent()
   var box=x*o.get_aabb()
   bounds=box if not bounds.has_surface() else bounds.merge(box)
   for j in o.mesh.get_surface_count():
    var m=o.get_active_material(j)
    if m is BaseMaterial3D:
     m.texture_filter=BaseMaterial3D.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS_ANISOTROPIC
     if id in [1,2,3,4,5,6] and m.albedo_texture and not ("moss" in m.albedo_texture.resource_path):
      if not mat_cache.has(m):
       var sh=ShaderMaterial.new()
       sh.shader=preload("res://rock.gdshader")
       sh.set_shader_parameter("grain",granite)
       sh.set_shader_parameter("source_tex",m.albedo_texture)
       sh.set_shader_parameter("pavement",id==4)
       mat_cache[m]=sh
      o.set_surface_override_material(j,mat_cache[m])
     if id>=78 and id!=84:
      m.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
      m.cull_mode=BaseMaterial3D.CULL_DISABLED
      if id in [80,90,91,81,82,89]:
       m.transparency=BaseMaterial3D.TRANSPARENCY_ALPHA
       if id==82 or id==89:
        m.blend_mode=BaseMaterial3D.BLEND_MODE_ADD
        m.albedo_color.a=.48
   if id in [1,4,3,7,8,9,5,10]:o.visibility_range_end=66 if id in [1,4,3] else 29
  if variant==164:
   bounds.position.x=-1.385
   bounds.position.z=-.3075
   bounds.size.x=2.77
   bounds.size.z=.615
  root.get_child(0).position-=bounds.get_center()
  cache[variant]={"node":root,"size":bounds.size.max(Vector3.ONE*.001)}
 var copy=cache[variant].node.duplicate()
 parent.add_child(copy)
 copy.position=p*S
 copy.scale=dim*S/cache[variant].size
 copy.rotation.y=yaw
 return copy
var fixtures=[]
var place=Node3D.new()
var horizon=Node3D.new()
func roof_material():
 if not mat_cache.has("roof"):
  var roof=StandardMaterial3D.new()
  roof.albedo_texture=granite
  roof.albedo_color=Color(.71,.74,.8)
  roof.uv1_triplanar=true
  roof.uv1_world_triplanar=true
  roof.uv1_scale=Vector3.ONE*.25
  roof.texture_filter=BaseMaterial3D.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS_ANISOTROPIC
  mat_cache["roof"]=roof
 return mat_cache["roof"]
func build():
 if place.get_parent():
  place.free()
  place=Node3D.new()
 stage.add_child(place)
 fixtures.clear()
 sections.clear()
 dyn.clear()
 for j in 6:
  var batch=Node3D.new()
  batch.name="Floor"+str(j+1)
  place.add_child(batch)
  sections.append(batch)
 var dirs=[-n,1,n,-1]
 var bridges=[]
 for i in int(a[92]):bridges.append(int(a[114+i]))
 var bed=MeshInstance3D.new()
 bed.mesh=BoxMesh.new()
 bed.mesh.size=Vector3(S*n,.12,S*n)
 bed.position=Vector3(n*.5,-.33,n*.5)*S
 place.add_child(bed)
 var dark=StandardMaterial3D.new()
 dark.albedo_color=Color(.22,.23,.26)
 bed.mesh.material=dark
 var backing=BoxMesh.new()
 backing.size=Vector3(S,S*1.29,S)
 backing.material=dark
 for i in n*n:
  var p=cell(i)
  var part=sections[int(6*p.z/n)]
  if cells[i]:
   var block=MeshInstance3D.new()
   block.mesh=backing
   block.position=(p+U*.635)*S
   part.add_child(block)
   block.material_override=roof_material()
   continue
  if not i in bridges:
   model(4,part,p-U*.025,Vector3(1.003,.05,1.003),i%4*PI/2)
  else:
   model(6,part,p-U*.28,Vector3(1,.54,1))
   model(84,part,p-U*.26,Vector3(1,.02,1))
   for x in [-1,1]:
    for y in [-1,1]:model(57,part,p+Vector3(.44*x,-.055,.44*y),Vector3(.064,.85,.064))
  for k in 4:
   if not cells[i+dirs[k]]:continue
   var d=D[k]
   var wall=p+d*.5
   var angle=-k*PI*.5
   model(1,part,wall+d*.03+U*.64,Vector3(1.002,1.31,.163),angle)
   model(3,part,wall+d*.06+U*1.285,Vector3(1,.052,.212),angle)
   model(2,part,wall+d*.006+U*.027,Vector3(.999,.073,.12),angle)
   var hashid=(i*31+k*13)
   if hashid%9==0 or (i==int(a[1])*n+int(a[0]) and k==(1 if cells[i+1] else 2)):
    if i!=int(a[1401]) and i!=int(a[1402]):
     model(10,part,wall-d*.13+U*.413,Vector3(.122,.318,.192),angle)
     fixtures.append((wall-d*.222+U*.416)*S)
   if hashid%3==0:
    var v=wall-d*.065+D[(k+1)%4]*.28
    model(8,part,v+U*1.023,Vector3(.152,.5,.065),angle)
    model(9,part,v+U*.879,Vector3(.144,.18,.075),angle)
   if hashid%4==1:
    model(7,part,wall-d*.069+U*.033,Vector3(.25,.081,.084),angle)
    model(5,part,wall-d*.102+U*.009,Vector3(.135,.028,.102),angle)
 if not hand:
  hand=model(17,cam,Vector3.ZERO,Vector3(.35,.75,.096)/S)
  sleeve=model(18,cam,Vector3.ZERO,Vector3(.164,.55,.145)/S)
  stage.add_child(horizon)
  model(79,horizon,Vector3(-14,16,-26),Vector3.ONE*3.2)
  for j in 10:
   var t=j*TAU/10
   var d=Vector3(sin(t),0,cos(t))
   for k in 3:
    model([91,90,80][k],horizon,d*(38-k*5)-U*(k*2+1),Vector3(26-k*3,14+sin(j),1),t+PI)
   model(81,horizon,d*21-U*2,Vector3(16,6,.25),t+PI)
  model(82,horizon,Vector3(19,12,-23),Vector3(37,13,1),-.69)
 for k in 4:
  var c=cell(a[93])+D[k]*2
  model(41,place,c+U*.57,Vector3(1.024,1.14,.171),-k*PI/2)
  for v in [-1,1]:model(45,place,c+U*.881+D[k]*v*.091,Vector3(.136,.136,.036),-k*PI/2)
 var h=cell(a[1400])
 var z=a[1407]
 model(63,place,h+U*(z-.23),Vector3(.38,.36,.38))
 for j in range(1,5):
  var end=cell(a[1400+j])
  var d=(end-h).normalized()
  var t=atan2(-d.z,d.x)
  for l in range(2,roundi(end.distance_to(h))):
   var p=h+d*l+U*z
   model(61,place,p-U*.056,Vector3(1,.116,.743),t)
   for k in [-1,1]:model(62,place,p+d.cross(U)*.353*k+U*.061,Vector3(.986,.144,.046),t)
  if j<3:
   model(158,place,end+U*(z+.136)*.5,Vector3(.803,z+.136,.108),t+PI/2)
  if j==3:
   model(65,place,end+U*(z+.424),Vector3(.192,.216,.192))
  if j==4:model(66,place,end+U*(z-.04),Vector3(.62,.088,.61))
  if j>=3:
   var aim=cell(a[97 if j==3 else 1405])+U*(2.52 if j==3 else 1.08)
   var pad=end+U*z-d*(0 if j==3 else .21)
   model(61,place,pad-U*.051,Vector3(.99 if j==3 else .57,.11,.74),t)
   var ring=model(67 if j==3 else 68,place,aim if j==3 else aim-U*.253,Vector3(.644,.644,.069) if j==3 else Vector3(.714,.868,.28),t+PI/2)
   if j==3:ring.look_at((end+U*(z+.205))*S,U,true)
 for j in int(a[92]):
  for k in 3:
   var p=cell(a[[104,109,119][k]+j])
   var disc=model(52 if not k else 50,place,p-U*.005,Vector3(.485,.485,.029))
   disc.rotation.x=-PI/2
   for l in j+1:
    var t=l*TAU/(j+1)
    model(51,place,p+Vector3(cos(t)*.142,.031,sin(t)*.142),Vector3(.035,.042,.035))
func put(key,id,p,dim,ang=0.0):
 if not dyn.has(key):dyn[key]=model(id,place,p,dim)
 var item=dyn[key]
 item.visible=true
 item.position=p*S
 item.rotation.y=ang
 return item
func line(key,p,q,c,r=.004):
 if p.distance_to(q)<.0001:return
 if not dyn.has(key):
  var mesh=MeshInstance3D.new()
  mesh.mesh=BoxMesh.new()
  var m=StandardMaterial3D.new()
  m.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
  m.albedo_color=c
  m.emission_enabled=true
  m.emission=c
  m.emission_energy_multiplier=1.8
  mesh.mesh.material=m
  place.add_child(mesh)
  dyn[key]=mesh
 var beam=dyn[key]
 beam.visible=true
 beam.position=(p+q)*.5*S
 beam.look_at(q*S,Vector3.RIGHT if abs((q-p).normalized().y)>.99 else U)
 beam.scale=Vector3(r,r,p.distance_to(q))*S
func optic(i):
 var p=cell(i)
 var dist=Vector2(p.x-a[0],p.z-a[1]).length()
 return p+U*(.34-.25*clamp((.53-dist)/.32,0,1))
func update_scene():
 horizon.position=cam.position
 for o in dyn.values():o.visible=false
 var cut=sin(PI*clamp(a[6]*2,0,1))
 hand.position=Vector3(.342-.51*cut,-.117+.094*cut,-.91)
 hand.rotation=Vector3(-.73,0,.31+cut*1.32)
 var cuff=hand.position+hand.quaternion*Vector3(.151,-.258,0)
 var elbow=Vector3(.76,-.76,-.48)
 sleeve.position=(cuff+elbow)/2
 sleeve.quaternion=Quaternion(U,(elbow-cuff).normalized())
 sleeve.scale.y=(elbow.distance_to(cuff)+.062)/cache[18].size.y
 hand.visible=world
 if Engine.get_process_frames()%7==0 or not lamps[0].visible:
  fixtures.sort_custom(func(x,y):return cam.position.distance_squared_to(x)<cam.position.distance_squared_to(y))
  for j in lamps.size():
   lamps[j].visible=j<fixtures.size()
   if lamps[j].visible:lamps[j].position=fixtures[j]
 for k in 4:
  var c=cell(a[93])+D[k]*2
  if not int(a[94])&(1<<k):put(100+k,44,c+U*.355,Vector3(.842,.71,.064),-k*PI/2)
  line(200+k,c+U*.76-D[(k+1)%4]*.226,c+U*.76+D[(k+1)%4]*.226,C[k],.026)
 var center=cell(a[93])
 put(46,46,center+U*.416,Vector3(.827,.827,.153))
 if a[10]:put(88,88,center+U*.416+D[2]*.087,Vector3(.52,.52,.01))
 for i in int(a[11]):
  var j=12+4*i
  if a[j+2]>=2:continue
  var p=Vector3(a[j],.254+sin(a[4]*2.9+i)*.014,a[j+1])
  put(300+i,28,p,Vector3(.316,.472,.172),atan2(a[0]-p.x,a[1]-p.z))
 var z=a[1407]
 var h=cell(a[1400])
 var u=(cell(a[1402])-h).normalized()
 var d=(cell(a[1403])-h).normalized()
 var axis=u*cos(a[1406]*PI/2)+d*sin(a[1406]*PI/2)
 put(64,64,h+U*(z-.05),Vector3(3.001,.119,.914),atan2(-axis.z,axis.x))
 for i in [1,2]:
  var end=cell(a[1400+i])
  var lift=a[88] if a[87]==a[1400+i] else 0
  put(400+i,59,end+U*(lift-.043),Vector3(.801,.095,.801))
  if a[87]!=a[1400+i]:put(410+i,61,end+U*(z-.05),Vector3(.991,.105,.744),atan2(-u.z,u.x))
 for i in int(a[92]):
  var p=cell(a[104+i])
  if Vector2(p.x-a[0],p.z-a[1]).length()>.235:put(500+i,53,p+U*(.285+.03*sin(a[4]*2+i)),Vector3(.19,.227,.17),a[4]*.44)
  var v=cell(a[109+i])
  v.y=-.183*clamp((.51-Vector2(v.x-a[0],v.z-a[1]).length())/.31,0,1)
  put(520+i,54,v+U*.113,Vector3(.226,.22,.212),PI/2)
  var wheel=put(530+i,55,v+U*.242,Vector3(.339,.339,.11))
  wheel.rotation.z=.785 if int(a[95])&(1<<i) else 0
  var q=cell(a[114+i])
  var active=int(a[95])&(1<<i)
  put(540+i,56,q-U*(.042 if active else .456),Vector3(.988,.092,.988))
  var m=optic(a[119+i])
  var angle=-.785 if int(a[96])&(1<<i) else .785
  var stand=put(550+i,69,Vector3(m.x,(m.y-.07)*.5,m.z),Vector3(.155,.313,.155))
  stand.scale.y=max(.021,m.y-.062)*S/cache[69].size.y
  var frame=put(560+i,70,m,Vector3(.387,.259,.037),angle)
  var glass=put(570+i,71,m,Vector3(.346,.225,.012),angle)
  frame.visible=m.y>.146
  glass.visible=frame.visible
 for j in 2:
  var p=optic(a[97+j])
  var terminal=put(580+j,72+j,p-U*.103,Vector3(.329,.482,.276))
  terminal.visible=p.y>.15
  if a[79]==a[97+j]:put(74,74,p+U*.184,Vector3(.196,.43,.07),a[4]*.24)
 if a[85]:
  var target=cell(a[97])+U*2.52
  line(590,cell(a[1403])+U*(z+.49),target,C[2],.009)
  if Vector2(a[0],a[1]).distance_to(Vector2(target.x,target.z))>.17:line(591,target,optic(a[97]),C[2],.009)
 if a[86]:line(592,cell(a[1404])+U*(z+.06),cell(a[1405])+U*1.08,C[1],.009)
 for j in range(1,int(a[129])):
  line(600+j,optic(a[129+j]),optic(a[130+j]),C[2],.012)
 if a[83]>=0:
  var p=optic(a[83])
  var dir=D[int(a[84])%4]
  var delta=[-n,1,n,-1][int(a[84])%4]
  line(650,p,p+dir*(.49 if cells[int(a[83])+delta] else 1.),C[2],.012)
 for j in range(1,int(a[155])):
  line(700+j,cell(a[155+j])+U*.018,cell(a[156+j])+U*.018,C[0],.012)
 if a[99]>=0:
  var t=cell(a[99])
  put(75,75,t+U*((0 if a[89] else a[90])-.42),Vector3(.88,.851,.88))
  var vec=Vector3(cos(a[100]),tan(.15),sin(a[100]))
  for j in [1,2]:
   var r=.31 if j==1 else .988
   put(750+j,75+j,t+U*1.755+vec*1.54*j+Vector3(-vec.z,0,vec.x)*a[154],Vector3(r,r,.056),PI/2-a[100])
 if a[101]>0:
  var fx=put(83,83,cell(a[102])+U*.027,Vector3(.492,.492,.01))
  fx.rotation.x=-PI/2
func tap(k):
 send(1,k)
 send(2,k)
func qa():
 while not display_tex:await get_tree().process_frame
 await get_tree().create_timer(.5).timeout
 tap(10)
 await get_tree().create_timer(.8).timeout
 tap(10)
 await get_tree().create_timer(6).timeout
 print("QA ",world," ",n," ",cam.position," FPS ",Engine.get_frames_per_second())
 if DisplayServer.get_name()!="headless":
  get_viewport().get_texture().get_image().save_png(smoke+"/start.png")
  send(3,644,0)
  await get_tree().create_timer(1).timeout
  get_viewport().get_texture().get_image().save_png(smoke+"/wall.png")
  tap(77)
  await get_tree().create_timer(1).timeout
  get_viewport().get_texture().get_image().save_png(smoke+"/map.png")
  tap(77)
  await get_tree().create_timer(.4).timeout
  set_process(false)
  for k in [93,119,1400,104,109,114]:
   var p=cell(a[k])
   var v=Vector3(.08,.48,.9) if k!=1400 else Vector3(.03,2.21,2.8)
   if k!=1400:
    for d in 4:
     if not cells[int(a[k])+[-n,1,n,-1][d]]:
      v=D[d]*.887+U*.41
      break
   cam.position=(p+v)*S
   cam.look_at((p+U*(1.6 if k==1400 else .254))*S)
   hand.visible=false
   sleeve.visible=false
   await get_tree().create_timer(.35).timeout
   get_viewport().get_texture().get_image().save_png(smoke+"/"+str(k)+".png")
 get_tree().quit()

shader_type spatial;
uniform sampler2D source_tex : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D grain : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform bool pavement;
varying vec3 world_pos;
varying vec3 world_n;
void vertex(){
 world_pos=(MODEL_MATRIX*vec4(VERTEX,1.0)).xyz;
 world_n=normalize(MODEL_NORMAL_MATRIX*NORMAL);
}
void fragment(){
 vec3 w=pow(abs(world_n),vec3(6.0));
 w/=max(dot(w,vec3(1.)),0.001);
 vec3 p=world_pos*.6;
 vec3 rock=texture(grain,p.zy).rgb*w.x+texture(grain,p.xz).rgb*w.y+texture(grain,p.xy).rgb*w.z;
 vec3 base=texture(source_tex,UV).rgb;
 float val=dot(rock,vec3(.3,.55,.15));
 ALBEDO=mix(base*(.53+val*3.25),rock, pavement?.46:.28);
 ROUGHNESS=clamp(.88-val,.48,.94);
 vec3 dx=dFdx(VERTEX);
 vec3 dy=dFdy(VERTEX);
 vec3 a=cross(dy,NORMAL);
 vec3 b=cross(NORMAL,dx);
 float d=dot(dx,a);
 vec3 grad=(a*dFdx(val)+b*dFdy(val))*sign(d);
 NORMAL=normalize(max(abs(d),.000001)*NORMAL-.011*grad);
}

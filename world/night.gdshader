shader_type sky;
uniform sampler2D stars : source_color, filter_linear_mipmap, repeat_enable;
uniform sampler2D dust : source_color, filter_linear_mipmap, repeat_enable;
void sky(){
 vec2 p=SKY_COORDS;
 vec2 q=vec2(fract(p.x+.5),p.y);
 float fade=smoothstep(.0,.11,min(p.x,1.-p.x));
 vec3 main=mix(texture(stars,q).rgb,texture(stars,p).rgb,fade);
 vec3 specks=mix(texture(dust,q).rgb,texture(dust,p).rgb,fade);
 COLOR=main*.44+specks*.26+vec3(.004,.012,.033);
}

const V stone{.63,.72,.82},brass{.88,.59,.26},sea{.05,.64,.7};
void face(V a,V b,V c,V d,double u,double t,V color){
 if(Bake::current){Bake::current->panel(a,b,c,d,u,t,color);return;}
 glBegin(GL_QUADS);col(color*.8);uv(a,0,0);uv(b,u,0);col(color);uv(c,u,t);uv(d,0,t);glEnd();
}
void slab(double l,double t,double r,double b,double n,double s,double h,V tint,int id=9){
 V a{l,t,n},q{r,t,n},c{r,b,s},d{l,b,s},k=Z*h;
 tex(id);face(a,q,c,d,(r-l)*1.6,(b-t)*1.6,tint);
 tex(7);
 for(auto e:vector<pair<V,V>>{{a,q},{q,c},{c,d},{d,a}})
  face(e.first-k,e.second-k,e.second,e.first,(e.first-e.second).len()*2,h*3,tint*.69);
 face(a-k,q-k,c-k,d-k,r-l,b-t,tint*.52);
}
void column(V p,double h,double r){
 tex(5);
 rod(p,p+Z*h,r*.77,r*.66,stone,22);
 for(double z:{.0,.035,.077,h-.115,h-.07,h-.035})
  rod(p+Z*z,p+Z*(z+.038),r*1.12,r,stone*1.2,24);
 for(int i=0;i<14;i++){
  double a=i*pi/7;V d{cos(a),sin(a),0};
  rod(p+Z*.1+d*(r*.745),p+Z*(h-.1)+d*(r*.65),r*.075,r*.06,stone*.8,6);
 }
 tex(4);for(double z:{.12,h-.14})rod(p+Z*z,p+Z*(z+.021),r*.84,r*.84,brass,24);
}
void glyph(V p,double r,V color){
 tex(0);ring(p,r,.008,color,40);
 for(int i=0;i<4;i++){
  V d{cos(i*pi/2),0,sin(i*pi/2)};
  rod(p+d*(r*.74),p+d*(r*1.24),.012,.001,color,6);
 }
}
void lightRay(V a,V b,V color){
 tex(0);rod(a,b,.008,.008,color,8);
 glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);
 rod(a,b,.028,.028,color*.14,8);
 glDepthMask(1);glDisable(GL_BLEND);
}
void doorTrim(double x,double y,V light){
 for(int i:{-1,1}){
  V p{x+.437*i,y,0};
  column(p,.852,.054);
  tex(0);rod(p+Z*.23,p+Z*.71,.014,.014,light,6);
 }
 slab(x-.51,y-.064,x+.51,y+.064,.956,.956,.112,brass,5);
 glyph({x,y+.084,.89},.076,light);
}
void paving(double x,double y,double z,V color){
 slab(x-.497,y-.497,x+.497,y+.497,z,z,.137,stone*1.23);
 tex(0);
 for(int i:{-1,1}){
  rod({x-.41,y+.405*i,z+.004},{x+.41,y+.405*i,z+.004},.009,.009,color);
  rod({x+.405*i,y-.41,z+.004},{x+.405*i,y+.41,z+.004},.009,.009,color);
 }
 glPushMatrix();glTranslated(x,y,z+.012);rot(90,1,0,0);glyph({},.187,color);glPopMatrix();
}
// World-space apparatus for the braided maze. No court or puzzle screen.
namespace WeaveArt {
const V colors[]={{1,.76,.32},{.24,.85,.99},{1,.39,.85},{.35,1,.61}};
bool close(V p,double r=6.8){return hypot(p.x-camX,p.y-camY)<r;}
void rune(V p,double r,V c){
 glPushMatrix();move(p);rot(90,1,0,0);glyph({},r,c);glPopMatrix();
}
void needle(V p,V d,V c){
 V t=cross(d,Z);
 for(int k:{-1,1})rod(p+d*.094,p-d*.045+t*(.06*k),.009,.003,c,5);
}
void disk(V p,int color,int number,bool lit){
 if(!close(p))return;
 V c=colors[color];tex(5);
 rod(p,p+Z*.018,.248,.235,stone,32);
 rune(p+Z*.023,.204,lit?c:brass);
 tex(0);
 for(int j=0;j<number;j++){
  double a=2*pi*j/number;
  V d{cos(a),sin(a),0};
  rod(p+d*.139+Z*.02,p+d*.139+Z*.062,.012,.002,c);
 }
 if(color==0){
  for(int j=0;j<8;j++){
   V d{cos(j*pi/4),sin(j*pi/4),0};
   rod(p+Z*.023,p+d*(j%2?.064:.12)+Z*.023,.019,0,c);
  }
 }
 if(lit)aura(p+Z*.067,.26,c*.46);
}
void locks(double*f){
 int mid=int(f[93]),pass=int(f[94]);
 for(int k=0;k<4;k++){
  V p=center(mid)+axis(k-1)*2;
  if(!close(p))continue;
  glPushMatrix();move(p);rot(90*k,0,0,1);
  static GLuint frames[4]={};
  if(!frames[k]){
   frames[k]=glGenLists(1);glNewList(frames[k],GL_COMPILE);doorTrim(0,0,colors[k]);glEndList();
  }
  glCallList(frames[k]);
  if(!(pass>>k&1)){
   tex(4);for(int i=-4;i<=4;i++)rod({i*.099,0,0},{i*.099,0,.87},.022,.019,brass);
   for(double z:{.108,.59})rod({-.46,0,z},{.46,0,z},.023,.023,brass);
   for(int j:{-1,1})glyph({0,j*.036,.346},.187,colors[k]);
  }
  glPopMatrix();
  tex(0);aura(p+Z*.82,.39,colors[k]*.49);
 }
}
V optic(int c,double*f){
 V p=center(c)+Z*.34;
 if(c==int(f[97])||c==int(f[98]))return p-Z*(.24*clamp((.53-hypot(p.x-camX,p.y-camY))/.32,0.,1.));
 for(int j=0;j<int(f[92]);j++)if(c==int(f[119+j]))
  return p-Z*(.26*clamp((.53-hypot(p.x-camX,p.y-camY))/.32,0.,1.));
 return p;
}
void impact(double*f){
 int c=int(f[83]);if(c<0||!close(center(c),12))return;
 int k=(int(f[84])+3)%4;
 V start=optic(c,f),dir=axis(k);
 double dist=mapGrid[c+shift(k)]?.5:1.;
 for(auto q:impactFaces[c][k]){
  V e=q.b-q.a,h=q.c-q.a,p=cross(dir,h),d=start-q.a;
  double det=e.dot(p);if(abs(det)<1e-10)continue;
  double u=d.dot(p)/det,v=dir.dot(cross(d,e))/det,t=h.dot(cross(d,e))/det;
  if(u>=0&&v>=0&&u+v<=1&&t>0)dist=min(dist,t);
 }
 V hit=start+dir*dist;
 lightRay(start,hit,colors[2]);
 tex(0);aura(hit-dir*.009,.153,colors[2]*.69);
 glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);
 glBegin(GL_TRIANGLE_FAN);col(colors[2]);v(hit-dir*.013);
 for(int i=0;i<=32;i++){double a=i*pi/16;col({});v(hit-dir*.022+(cross(dir,Z)*cos(a)+Z*sin(a))*.117);}
 glEnd();glDepthMask(1);glDisable(GL_BLEND);
}
void gallery(double*f){
 double z=f[1407],angle=f[1406]*90;
 V h=center(int(f[1400])),a=center(int(f[1401])),b=center(int(f[1402]));
 V u=(b-a).unit(),s=(center(int(f[1403]))-h).unit();
 auto span=[&](V p,V d,double half,V color){
  glPushMatrix();move(p);rot(atan2(d.y,d.x)*180/pi,0,0,1);
  slab(-half,-.375,half,.375,0,0,.098,stone);
  for(int k:{-1,1}){
   tex(4);rod({-half,.341*k,0},{half,.341*k,0},.021,.021,brass,8);
   for(double x:{-half+.08,half-.08})rod({x,k*.353,0},{x,k*.353,.12},.023,.014,brass,8);
   tex(0);rod({-half+.08,k*.353,.12},{half-.08,k*.353,.12},.006,.006,color,6);
  }
  tex(0);for(int k:{-1,1})needle({k*.11,0,.014},{double(k),0,0},color);
  glPopMatrix();
 };
 for(int j=1;j<=4;j++){
  int id=int(f[1400+j]);V end=center(id),d=(end-h).unit(),c=j<3?colors[0]:colors[j==3?2:1];
  int len=int(round((end-h).len()));
  for(int l=2;l<len;l++)span(h+d*l+Z*z,d,.497,c);
  if(j<3){
   double lift=int(f[87])==id?f[88]:0;
   if(close(end,10)){
    for(int k:{-1,1}){
     V p=end+cross(d,Z)*(.358*k);
     tex(4);rod(p,p+Z*(z+.15),.039,.03,brass,10);
     tex(0);rod(p-d*.031,p-d*.031+Z*z,.007,.007,c);
     ball(p+Z*(z+.15),{.043,.043,.043},c);
    }
    tex(5);rod(end+Z*(lift-.075),end+Z*(lift+.006),.399,.399,stone,32);
    rune(end+Z*(lift+.014),.303,c);
    if(hypot(end.x-camX,end.y-camY)>.4)for(int k=0;k<3;k++){
     V p=end+Z*(lift+.18+k*.047);
     for(int sign:{-1,1})rod(p+Z*.02,p+u*(sign*.05)-Z*.015,.005,.004,c);
    }
   }
   if(int(f[87])!=id)span(end+Z*z,d,.496,c);
  }else{
   V pad=end+Z*z-d*(j==3?0:.21);
   span(pad,d,j==3?.496:.286,c);rune(pad+Z*.017,.212,c);
   V target=center(int(f[j==3?97:1405]))+Z*(j==3?2.52:1.08);
   V r=target-end-Z*(z+.205);
   glPushMatrix();move(target);rot(atan2(r.y,r.x)*180/pi+90,0,0,1);
   rot(atan2(r.z,hypot(r.x,r.y))*180/pi,1,0,0);
   glyph({},j==3?.29:.195,c);ring({},j==3?.318:.213,.012,brass,36);glPopMatrix();
   tex(0);aura(target,.24,c*.6);
   if(j==3){
    V p=end+Z*(z+.49);tex(0);rod(end+Z*.019+Z*z,p,.006,.006,c*.52);
    tex(0);ball(p,{.068,.068,.068},c);
    V foot=optic(int(f[97]),f);
    if(f[85])lightRay(p,target,c);
    auto shaft=[&](V a,V b){if(f[85])lightRay(a,b,c);else{tex(0);rod(a,b,.004,.004,c*.49);}};
    if(!f[89]&&hypot(camX-foot.x,camY-foot.y)<.082){
     shaft(target,foot+Z*.22);shaft(foot+Z*.042,foot);
    }else shaft(target,foot);
   }else{
    tex(4);V base=target-Z*1.08;
    for(int k:{-1,1}){
     V foot=base+u*(k*.36);
     rod(foot,foot+Z*.94,.039,.025,brass);
     rod(foot+Z*.94,target,.024,.018,brass);
    }
    tex(0);ball(target,{.056,.056,.056},f[86]?colors[3]:c);
    if(f[86])lightRay(end+Z*(z+.06),target,c);
   }
  }
 }
 column(h+Z*1.15,.34,.19);
 double t=angle*pi/180;
 span(h+Z*z,u*cos(t)+s*sin(t),1.493,colors[0]);
 rune(h+Z*(z+.018),.263,colors[0]);
}
void draw(double *f){
 int n=int(f[92]),pass=int(f[94]),water=int(f[95]),glass=int(f[96]);
 locks(f);
 gallery(f);
 for(int i=0;i<n;i++){
  V a=center(int(f[104+i])),b=center(int(f[109+i])),q=center(int(f[114+i])),m=center(int(f[119+i]));
  disk(a,0,i+1,f[124+i]>0);
  if(close(a)&&hypot(a.x-camX,a.y-camY)>.24){
   tex(0);double h=.29+.027*sin(now*2+i);
   for(int j=0;j<4;j++){
    double t=now*.41+j*pi/2;
    V v=a+V{.044*cos(t),.044*sin(t),h};
    rod(v,a+Z*(h+.115),.008,0,colors[0]);rod(v,a+Z*(h-.115),.008,0,colors[0]);
   }
   aura(a+Z*h,.19,colors[0]*.71);
  }
  if(close(b)){
   disk(b,1,i+1,true);
   glPushMatrix();glTranslated(0,0,-.18*clamp((.5-hypot(b.x-camX,b.y-camY))/.3,0.,1.));
   glPushMatrix();move(b+Z*.24);rot(90,1,0,0);rot(i*15+(water>>i&1)*45,0,1,0);
   tex(0);ring({},.146,.013,brass);ring({},.124,.005,colors[1]);
   for(int j=0;j<6;j++)rod({},V{cos(j*pi/3),0,sin(j*pi/3)}*.171,.008,.013,brass);
   glPopMatrix();tex(4);rod(b,b+Z*.24,.049,.031,brass);
   tex(0);ball(b+Z*.256,{.038,.038,.038},colors[1]);glPopMatrix();
  }
  if(close(q)){
   int c=int(f[114+i]);double z=(water>>i&1)?0:-.39;
   glPushMatrix();move(q);if(mapGrid[c+1])rot(90,0,0,1);
   static GLuint deck=0;
   if(!deck){deck=glGenLists(1);glNewList(deck,GL_COMPILE);paving(0,0,0,colors[1]);glEndList();}
   glPushMatrix();glTranslated(0,0,z);glCallList(deck);
   if(i<2){
    V tint=(int(f[82])>>i&1)?colors[3]:int(f[81])==i?colors[0]:brass;
    tex(0);
    for(int k:{-1,1})needle({k*.316,0,.022},{double(k),0,0},tint);
    if(int(f[81])==i)rune({0,0,.024},.26,tint);
   }
   glPopMatrix();
   tex(0);glBegin(GL_QUAD_STRIP);
   for(int j=0;j<=22;j++)for(int k:{-1,1}){
    double s=sin(now*1.8+j*.55+k);
    col(sea*(.54+.19*s));v({j/22.-.5,k*.499,z-.071+s*.01});
   }glEnd();
   for(int j:{-1,1})for(int k:{-1,1}){
    V p{.439*j,.437*k,-.51};
    tex(4);rod(p,p+Z*.85,.033,.024,brass);
    tex(0);ball(p+Z*.85,{.033,.033,.033},colors[1]);
   }
   glPopMatrix();
  }
  if(close(m)){
   glPushMatrix();glScaled(1,1,optic(int(f[119+i]),f).z/.34);
   tex(0);tex(4);
   V p=m+Z*.34,d=V{.129,(glass>>i&1)?.129:-.129,0};
   rod(m,p,.069,.032,brass,20);
   tex(6);face(p-d-Z*.125,p+d-Z*.125,p+d+Z*.125,p-d+Z*.125,.46,.46,colors[2]);
   tex(0);
   for(int k:{-1,1}){
    rod(p-d+Z*(k*.125),p+d+Z*(k*.125),.012,.012,colors[2]);
    rod(p+d*k-Z*.125,p+d*k+Z*.125,.012,.012,brass);
   }
   glPopMatrix();disk(m,2,i+1,false);
  }
 }
 for(int i=0;i<2;i++){
  V p=center(int(f[97+i]));if(!close(p))continue;
  disk(p,2,0,true);glPushMatrix();glScaled(1,1,optic(int(f[97+i]),f).z/.34);tex(5);rod(p,p+Z*.26,.108,.06,stone);
  tex(0);ball(p+Z*.34,{.08,.08,.08},i&&!f[80]?dark:colors[2],24);
  if(int(f[79])==int(f[97+i])&&hypot(camX-p.x,camY-p.y)>.35){
   V c=colors[2],head=p+Z*(.61+.012*sin(now*2));
   ball(head,{.044,.044,.061},c,16);
   for(int k=0;k<12;k++){
    V d{cos(k*pi/6),sin(k*pi/6),0};
    rod(head-Z*.062+d*.024,head-Z*.113+d*.108,.005,.003,c);
    rod(head-Z*.113+d*.108,p+d*.182+Z*.06,.003,.001,c);
   }
   aura(head,.24,c*.55);
  }
  for(int j=0;j<2;j++){
   glPushMatrix();move(p+Z*.34);rot(90*j,0,0,1);glyph({},.138,i?ice:fire);glPopMatrix();
  }
  glPopMatrix();
 }
 for(int j=1;j<int(f[129]);j++){
  V a=optic(int(f[129+j]),f),b=optic(int(f[130+j]),f);
  lightRay(a,b,colors[2]);
 }
 impact(f);
 int tower=int(f[99]);
 if(tower>=0){
  V p=center(tower);double lift=f[89]?0:f[90];
  if(close(p)){
   tex(5);rod(p,p+Z*(lift+.005),.441,.441,stone,40);rune(p+Z*(lift+.014),.386,brass);
   disk(p+Z*lift,3,4,true);
  }
  V d{cos(f[100]),sin(f[100]),tan(.15)};
  for(int k:{1,2}){
   glPushMatrix();move(p+Z*1.755+d*(1.54*k)+V{-sin(f[100]),cos(f[100]),0}*f[154]);rot(f[100]*180/pi+90,0,0,1);
   glyph({},k==1?.155:.494,k==1?colors[3]:brass*1.65);glPopMatrix();
  }
 }
 if(f[101]>0){
  V a=center(int(f[102]))+Z*.024;double t=4-f[101];
  if(t<1.4)rune(a,.075+t*.28,colors[3]*(1-t/1.4));
  if(f[103]>=0&&n==3&&tower<0)needle(a+axis(int(f[103])-1)*.36,axis(int(f[103])-1),colors[3]);
 }
 tex(0);
 for(int i=1;i<int(f[155]);i++){
  V a=center(int(f[155+i]))+Z*.02,b=center(int(f[156+i]))+Z*.02;
  if(close(a,5.5))rod(a,b,.009,.009,colors[0],5);
 }
}
}


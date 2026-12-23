#define NOMINMAX
#include <windows.h>
#include <imm.h>
#include <GL/gl.h>
#include <GL/glu.h>
#include <jni.h>
#include <cmath>
#include <vector>
#include <algorithm>
#include <random>
using namespace std;
constexpr double pi=3.14159265358979,H=1.29;
struct V {
 double x,y,z;
 V operator+(V b)const{return{x+b.x,y+b.y,z+b.z};}
 V operator-(V b)const{return{x-b.x,y-b.y,z-b.z};}
 V operator*(double f)const{return{x*f,y*f,z*f};}
 double dot(V b)const{return x*b.x+y*b.y+z*b.z;}
 double len()const{return sqrt(dot(*this));}
 V unit()const{return *this*(1/max(.00001,len()));}
};
V cross(V a,V b){return {a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x};}
#include "StoneBatch.h"
void col(V c){glColor3d(c.x,c.y,c.z);}
void v(V p){glVertex3d(p.x,p.y,p.z);}
void uv(V p,double u,double t){glTexCoord2d(u,t);v(p);}
void move(V p){glTranslated(p.x,p.y,p.z);}
void rot(double d,double x,double y,double z){glRotated(d,x,y,z);}
void tex(int id){if(Bake::current){Bake::current->material=id;return;}if(id){glEnable(GL_TEXTURE_2D);glBindTexture(GL_TEXTURE_2D,id);}else glDisable(GL_TEXTURE_2D);}
HWND windowGL;HDC dc;HGLRC rc;GLUquadric* quad;
bool campaign=false;int pit[1600];
int N,mapGrid[1600],sites[4],W=0,B=0;
GLuint lists[1600];int age[1600],frame;
double now,camX,camY,dir,tilt;
struct Light{V p,c;};vector<Light> lamps;
mt19937 gen;
double rnd(){return gen()/4294967296.;}
V axis(int k){return {cos(k*pi/2),sin(k*pi/2),0};}
V center(int i){return {i%N+.5,i/N+.5,0};}
int shift(int k){return k==0?1:k==1?N:k==2?-1:-N;}
bool solid(int x,int y){return x<0||y<0||x>=N||y>=N||mapGrid[x+y*N];}
// Shadow rays traverse the solid masonry grid until light, sky or first hit.
bool visible(V p,V q){
 V d=q-p;int x=floor(p.x),y=floor(p.y);
 int a=d.x>0?1:-1,b=d.y>0?1:-1;
 double u=1/max(1e-9,abs(d.x)),t=1/max(1e-9,abs(d.y));
 double s=(a>0?x+1-p.x:p.x-x)*u,r=(b>0?y+1-p.y:p.y-y)*t;
 while(min(s,r)<1){
  if(p.z+min(s,r)*d.z>H)return true;
  if(s<r){s+=u;x+=a;}else{r+=t;y+=b;}
  if(solid(x,y))return false;
 }return true;
}
vector<Light> nearLights;
V moon;
V irradiance(V p,V n){
 double ao=.58+.42*min(1.,p.z*5);
 if(n.z>.9)ao=.64+.36*min(1.,min(abs(p.x-round(p.x)),abs(p.y-round(p.y)))*6);
 V c=V{.28,.355,.46}*(ao*(.85+.15*n.z));
 double a=n.dot(moon);
 if(a>0&&visible(p,p+moon*4))c=c+V{.27,.32,.37}*a;
 for(auto l:nearLights){
  V d=l.p-p;double r=d.dot(d),f=d.dot(n);
  if(r<2.8&&f>0&&visible(p,l.p))
   c=c+l.c*(f/(sqrt(r)+.0001)*.12/(.026+r)*(1-r/2.8));
 }return c;
}
void ball(V p,V size,V c,int seg=12){
 if(Bake::current){Bake::current->sphere(p,size,c,seg);return;}
 glPushMatrix();move(p);glScaled(size.x,size.y,size.z);col(c);gluSphere(quad,1,seg,seg/2);glPopMatrix();
}
void rod(V a,V b,double r,double s,V c,int count=10){
 if(Bake::current){Bake::current->shaft(a,b,r,s,c,count);return;}
 V d=b-a;glPushMatrix();move(a);double h=d.len();
 if(h<1e-7){glPopMatrix();return;}
 if(hypot(d.x,d.y)>1e-8)rot(acos(clamp(d.z/h,-1.,1.))*180/pi,-d.y,d.x,0);
 else if(d.z<0)rot(180,1,0,0);
 glMatrixMode(GL_TEXTURE);glPushMatrix();glScaled(1,max(.06,min(2.5,h/(max(.001,r)*5))),1);glMatrixMode(GL_MODELVIEW);col(c);gluCylinder(quad,r,s,h,count,1);glTranslated(0,0,h);gluDisk(quad,0,s,count,1);glPopMatrix();glMatrixMode(GL_TEXTURE);glPopMatrix();glMatrixMode(GL_MODELVIEW);
}
void ring(V p,double radius,double gauge,V c,int sections=40){
 glBegin(GL_QUADS);
 for(int i=0;i<sections;i++)for(int j=0;j<8;j++)for(int k:{0,1,2,3}){
  double a=(i+(k==1||k==2))*2*pi/sections,b=(j+(k>=2))*pi/4;
  col(c*(.69+.31*cos(b+.6)));double r=radius+gauge*cos(b);
  v(p+V{cos(a)*r,gauge*sin(b),sin(a)*r});
 }glEnd();
}
void aura(V p,double radius,V c){
 double mv[16];glGetDoublev(GL_MODELVIEW_MATRIX,mv);V right={mv[0],mv[4],mv[8]},up={mv[1],mv[5],mv[9]};
 glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);
 for(double r:{1.,.53,.24}){
  glBegin(GL_TRIANGLE_FAN);col(c*.52);v(p);col({0,0,0});
  for(int i=0;i<=32;i++){double a=i*pi/16;v(p+(right*cos(a)+up*sin(a))*(radius*r));}glEnd();
 }glDepthMask(1);glDisable(GL_BLEND);
}
const V Z{0,0,1},dark{.067,.066,.058},gold{.61,.399,.16},ice{.17,.9,.99},fire{1,.55,.16};
void lantern(V p,V out){
 V side=cross(out,Z);tex(4);
 // out points INTO the masonry. Riveted mounting plate + diagonal brace.
 V anchor=p+out*.15;
 rod(anchor,anchor-out*.039,.061,.057,gold*.56,16);
 rod(anchor-out*.025,p+out*.058,.014,.011,dark,12);
 rod(anchor-out*.031-Z*.036,p+out*.068,.009,.009,gold*.58);
 for(int k=0;k<4;k++)ball(anchor-out*.04+side*(k%2?.031:-.031)+Z*(k<2?.031:-.031),{.006,.006,.006},gold);
 rod(p-Z*.122,p-Z*.082,.024,.065,gold*.56,6);
 rod(p-Z*.082,p-Z*.07,.072,.07,dark,6);
 rod(p+Z*.07,p+Z*.13,.084,.015,dark,6);
 for(int i=0;i<8;i++){
  double a=i*pi/4;V q=p+(side*cos(a)+out*sin(a))*.061;
  rod(q-Z*.08,q+Z*.08,.006,.005,gold*.48,6);
 }
 for(int j=0;j<4;j++){double h=.054-j*.036;rod(p+Z*h,p+Z*(h+.003),.063,.063,gold*.68,24);}
 rod(p-Z*.07,p-Z*.053,.029,.025,gold);
 tex(0);ball(p-Z*.016,{.019,.019,.045},{1,.91,.54});
 rod(p,p+Z*.06+out*.007,.017,.001,fire);
}
bool lampAt(int i,int k){
 return ((i*31+k*13)%11==0||(i==N+1&&k==(mapGrid[N+2]?0:1)));
}

// Segmented fluted pier and eroded cap stones, local +Y points into corridor.
void pier(V p,double angle){
 glPushMatrix();move(p);rot(angle,0,0,1);
 tex(5);
 double z[]={0,.045,.061,.094,.123,.139,.84,.863,.88,.949,.97,1.026,1.042};
 double r[]={.104,.104,.089,.087,.071,.065,.065,.073,.085,.097,.106,.106,.115};
 for(int i=0;i<12;i++){
  tex(i==5||i==1||i==6?1:5);
  rod(Z*z[i],Z*z[i+1],r[i],r[i+1],V{.42,.46,.49}*(i%2?.88:1.),24);
 }
 tex(1);
 for(int i=0;i<14;i++){
  V offset=V{cos(pi*i/7),sin(pi*i/7),0}*.064;
  rod(offset+Z*.143,offset+Z*.835,.008,.008,V{.27,.32,.35}*(.68+.31*cos(i*pi/7)),8);
 }
 tex(4);
 for(double h:{.137,.839,.876,.969}){
  rod(Z*h,Z*(h+.007),h>.86?.094:.075,h>.86?.094:.075,gold*.67,28);
 }
 tex(0);glPopMatrix();
}
void leaves(V p,V side,V out){
 for(int j=0;j<4;j++){
  double a=rnd()*6.28,w=.006+.013*rnd();
  V base=p+side*((rnd()-.5)*.045)-Z*(rnd()*.016);
  V u=side*(w*cos(a))+out*(w*sin(a)),b=base+out*.006-Z*w*.49;
  V tip=base+side*(w*sin(a))-Z*1.89*w+out*.013;
  V c=V{.137,.181,.075}*(.46+rnd()*.59);
  if(auto m=Bake::current){
   for(int sign:{1,-1}){
    m->point(base,c*.47,0,0);m->point(b,c*1.28,0,0);m->point(base+u*sign,c,0,0);
    m->point(tip,c*.55,0,0);m->point(base+u*sign,c,0,0);m->point(b,c*1.39,0,0);
   }
   continue;
  }
  glBegin(GL_TRIANGLES);
  for(int sign:{1,-1}){
   col(c*.47);v(base);col(c*1.28);v(b);col(c);v(base+u*sign);
   col(c*.55);v(tip);col(c);v(base+u*sign);col(c*1.39);v(b);
  }glEnd();
 }
}

void masonry(int i,int k){
 V out=axis(k),u=cross(out,Z),o=center(i)+out*.5;
 // Recessed mortar, individually displaced blocks, chipped bevels and broken crown.
 tex(0);col({.042,.046,.049});glBegin(GL_QUADS);
 for(int j:{0,1,2,3})v(o+u*((j==1||j==2)?.5:-.5)+Z*(j>=2?H-.075:0));glEnd();
 tex(7);
 double y0=0;for(int row=0;row<14;row++){
  double y1=row==13?H:(row+1)*H/14+(rnd()-.5)*.042;double l=-.5,base=y0,h=y1-y0-.0015;y0=y1;
  while(l<.4999){
   double end=min(.5,l+.085+.212*rnd());if(end>.421)end=.5;
   double w=end-l-.002,depth=.008+.014*rnd(),bevel=.003+.005*rnd();
   double hh=row==13?h*(.44+.62*rnd()):h;
   V a=o+u*(l+.001)+Z*base;
   V outer[4],inner[4],light[4];
   double s=rnd(),t=rnd(),tone=.78+rnd()*.44;tex(t<.41?10:7);
   for(int j=0;j<4;j++){
    bool right=j==1||j==2,top=j>=2;
    outer[j]=a+u*(right?w:0)+Z*(top?hh:0);
    inner[j]=outer[j]+u*((right?-1:1)*bevel*(.4+1.4*rnd()))+Z*((top?-1:1)*bevel*(.5+rnd()))-out*(depth+.006*rnd());
    light[j]=irradiance(inner[j],out*(-1))*tone;
   }
   glBegin(GL_QUADS);
   auto pt=[&](V p,int j,double f){col(light[j]*f);uv(p,s*.14+.86*(s>.5?1-(p-a).dot(u)/w:(p-a).dot(u)/w),.06+t*.11+.81*(1-(p-a).z/hh));};
   for(int j=0;j<4;j++)pt(inner[j],j,1);
   for(int j=0;j<4;j++){
    int b=(j+1)%4;double f=j==2?1.27:j==0?.41:.69;
    pt(outer[j],j,.32);pt(outer[b],b,.32);pt(inner[b],b,f);pt(inner[j],j,f);
   }glEnd();
   l=end;
  }
 }
 tex(0);
 // Volumetric moss cushions, hanging root stems and angled leaves.
 for(int patch=0;patch<6;patch++){
  V p=o+u*(rnd()*.9-.45)-out*.028+Z*((patch<4?10:patch<7?0:int(rnd()*10))*H/11+.012);
  int length=patch<4?int(4+rnd()*12):3;
  for(int j=0;j<length;j++){
   V q=p+u*(rnd()*.03-.015)-Z*.021;
   if(q.z<0)q.z=.016;
   rod(p,q,.003,.002,{.079,.084,.038},5);
   double f=.45+.55*rnd();
   ball(q,{.014,.014,.014},V{.15,.19,.068}*f,6);
   leaves(q,u,out);V edge=q+u*((j%2?1:-1)*(.02+.02*rnd()))-out*.013;
   glBegin(GL_TRIANGLES);col(V{.17,.23,.09}*f);v(q);v(edge);v(q-Z*.042-out*.02);glEnd();p=q;
  }
 }
 // Columns are freestanding inside the three courts only.
 if(lampAt(i,k))lantern(o-out*.15+Z*.407,out);
}
void cellMesh(int i){
 gen.seed(i*7531+47);nearLights.clear();
 for(auto l:lamps)if((center(i)-l.p).len()<2.6)nearLights.push_back(l);
 if(campaign&&(pit[i]>0||pit[i]==-2)){
  V p=center(i);tex(0);glBegin(GL_QUADS);
  for(int k=0;k<4;k++){
   V a=axis(k)*.5,b=axis(k+1)*.5;
   col(k%2?V{.026,.127,.157}:V{.018,.192,.223});v(p+a+b-Z*.5);
  }glEnd();
  for(int k=0;k<4;k++){
   int adj=i+shift(k);
   if(mapGrid[adj])masonry(i,k);
   if(pit[adj]<=0&&pit[adj]!=-2){
    V a=p+axis(k)*.5,b=axis(k+1)*.5;
    tex(7);col({.38,.43,.48});glBegin(GL_QUADS);
    uv(a+b,0,0);uv(a-b,2,0);uv(a-b-Z*.53,2,2);uv(a+b-Z*.53,0,2);glEnd();
   }
  }
  tex(0);return;
 }
// Shared, jittered slab corners keep a continuous substrate. Each face has
// its own worn bevel, slight lean and variation in height.
 tex(0);col({.027,.029,.033});glBegin(GL_QUADS);
 for(int j=0;j<4;j++)v(center(i)+V{j==1||j==2?.5:-.5,j>=2?.5:-.5,-.006});glEnd();
 constexpr int side=8;
 V node[side+1][side+1];
 for(int a=0;a<=side;a++)for(int b=0;b<=side;b++){
  double dx=a>0&&a<side?(rnd()-.5)*.048:0,dy=b>0&&b<side?(rnd()-.5)*.036:0;
  node[a][b]=center(i)+V{a/8.-.5+dx,b/8.-.5+dy,-.0059};
 }
 for(int a=0;a<side;a++)for(int b=0;b<side;b++){
  V p[]={node[a][b],node[a+1][b],node[a+1][b+1],node[a][b+1]},q[4],light[4],mid=(p[0]+p[1]+p[2]+p[3])*.25;
  double height=.005+.003*rnd(),shade=.56+rnd()*.33,u=rnd(),t=rnd();
  tex((a+3*b)%6?9:10);
  for(int j=0;j<4;j++){
   q[j]=p[j]+(mid-p[j])*(.025+.052*rnd())+Z*(height+rnd()*.0018);
   light[j]=irradiance(q[j]+Z*.008,Z)*shade;
  }
  auto corner=[&](int k,bool high,double strength){
   col(light[k]*strength);
   uv(high?q[k]:p[k],.02+u*.45+.52*(k==1||k==2),.07+t*.28+.57*(k>=2));
  };
  glBegin(GL_QUADS);
  for(int j=0;j<4;j++)corner(j,true,1);
  for(int j=0;j<4;j++){
   int k=(j+1)%4;corner(j,false,.16);corner(k,false,.16);corner(k,true,.73);corner(j,true,.73);
  }glEnd();
 }
 for(int k=0;k<4;k++)if(mapGrid[i+shift(k)])masonry(i,k);
 tex(0);
 if(!campaign)for(int r=0;r<3;r++)for(int a:{-1,1})for(int b:{-1,1}){
  if(i==sites[r]+a+b*N)pier(center(i)+V{.254*a,.254*b,0},0);
 }
 for(int j=0;j<9;j++){
  double s=rnd()*.012+.003;
  ball(center(i)+V{rnd()-.5,rnd()-.5,0},{s,s*.79,s*.44},V{.18,.19,.2}*(.45+rnd()*.56),6);
 }
}
void lighting(bool on){
 if(!on){glDisable(GL_LIGHTING);return;}
 glEnable(GL_LIGHTING);glEnable(GL_LIGHT0);glEnable(GL_COLOR_MATERIAL);glEnable(GL_NORMALIZE);
 GLfloat spec[]={.47,.49,.51,1};
 glMaterialfv(GL_FRONT_AND_BACK,GL_SPECULAR,spec);glMaterialf(GL_FRONT_AND_BACK,GL_SHININESS,26);glLightfv(GL_LIGHT0,GL_SPECULAR,spec);
 GLfloat d[]={-.4f,.2f,.9f,0},light[]={.69f,.78f,.94f,1},ambient[]={.36f,.39f,.46f,1};
 glLightfv(GL_LIGHT0,GL_POSITION,d);glLightfv(GL_LIGHT0,GL_DIFFUSE,light);glLightModelfv(GL_LIGHT_MODEL_AMBIENT,ambient);
}
GLuint stars=0;
void sky(){
 if(!stars){stars=glGenLists(1);glNewList(stars,GL_COMPILE);
 tex(3);glBegin(GL_QUADS);
 for(int i=-80;i<80;i++)for(int j=0;j<40;j++)for(int k=0;k<4;k++){
  double u=(i+(k==1||k==2))/160.,t=(j+(k>=2))/40.,a=u*pi*2,b=t*pi/2;
  col(V{.72,.79,.88}*(1-.74*pow(t,9)));
  uv(V{cos(a)*cos(b),sin(a)*cos(b),sin(b)}*48,.5+2*u,1-t);
 }glEnd();tex(0);
 gen.seed(43);glPointSize(1);glBegin(GL_POINTS);
 for(int i=0;i<4800;i++){V p=V{rnd()-.5,rnd()-.5,rnd()*.5}.unit();col(V{.79,.87,1}*(.2+.8*rnd()));v(p*(29+15*rnd()));}glEnd();
 glEndList();}glCallList(stars);
 V m=moon*24;tex(10);ball(m,{.91,.91,.91},{1,1,1},64);tex(0);aura(m-moon,3.5,{.27,.37,.52});
 // Finite translucent ribbons across the celestial vault.
 glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);
 for(int j=0;j<3;j++){
  glBegin(GL_QUAD_STRIP);
  for(int i=0;i<=320;i++){
   double a=i*pi/160,z=10+2.4*sin(a*4+now*.045+j*.4)+sin(a*11),r=18-j;
   col(V{.005,.043,.034}*(.48+.22*sin(a*13)+.2*cos(a*66)));
   v({r*cos(a),r*sin(a),z});col({0,0,0});v({r*cos(a),r*sin(a),z+4+cos(a*33)});
  }glEnd();
 }glDepthMask(1);glDisable(GL_BLEND);
}
void altar(int id,bool solved){
 V c=solved?gold*1.48:ice;
 lighting(true);tex(5);
 for(int i=0;i<6;i++){
  double radii[]={.199,.178,.145,.113,.13,.16,.161},levels[]={0,.026,.048,.066,.173,.197,.22};
  rod(Z*levels[i],Z*levels[i+1],radii[i],radii[i+1],i==1||i==4?gold:V{.73,.69,.56},8);
 }
 tex(0);lighting(false);V p=Z*(.365+.009*sin(now*2));
 glPushMatrix();move(p);rot(now*24,0,0,1);
 for(int i=0;i<3;i++){for(int j=0;j<24;j++){double a=j*pi/12,r=.128-i*.013;ball({r*cos(a),0,r*sin(a)},{.005,.005,.005},j%4?gold:c,10);}ring({},.128-i*.013,.004,gold);rot(58,0,0,1);rot(24,1,0,0);}
 for(int i:{1,-1})for(int j=0;j<8;j++){
  glBegin(GL_TRIANGLES);col(c*(.45+.4*cos(j*.785+now)));
  for(int k=0;k<2;k++){double a=(j+k)*pi/4;v({.042*cos(a),.042*sin(a),0});}
  col(c*1.5);v(Z*(i*.089));glEnd();
 }
 glPopMatrix();aura(p,.18,c*.72);
}
void gateway(bool open){
 V p=Z*.414;glPushMatrix();move(p);
 static GLuint rim=0;
 if(!rim){rim=glGenLists(1);glNewList(rim,GL_COMPILE);
 // Ashlar voussoirs with beveled front edges and recessed bronze tracks.
 for(int i=0;i<36;i++){
  glPushMatrix();rot(i*10,0,1,0);
  double layers[]={.329,.34,.348,.41,.423,.445,.458},depth[]={.042,.083,.079,.081,.053,.073,.025};
  for(int j=0;j<6;j++){
   tex(j==2||j==4?5:4);glBegin(GL_QUADS);
   for(int k=0;k<4;k++){
    int a=k==1||k==2,b=k>=2,m=j+b;
    double angle=(a?.084:-.084),r=layers[m];
    col((j==1||j==3?gold:V{.57,.58,.57})*((i%3==0?.95:.82)*(k>=2?.79:1)));
    uv({sin(angle)*r,-depth[m],cos(angle)*r},a,b);
   }glEnd();
  }
  tex(0);ball({0,-.082,.379},{.009,.005,.014},i%3?gold:ice);
  glPopMatrix();
 }
 glEndList();}
 glCallList(rim);
 for(int i=0;i<12;i++)aura({.38*sin(i*pi/6),-.094,.38*cos(i*pi/6)},.032,ice*.65);
 ring({0,-.068,0},.331,.004,open?ice:gold,96);
 if(open){
  tex(3);
  glMatrixMode(GL_TEXTURE);glPushMatrix();glTranslated(.5,.5,0);rot(now*.18*180/pi,0,0,1);glTranslated(-.5,-.5,0);glMatrixMode(GL_MODELVIEW);
  static GLuint swirl=0;
  if(!swirl){swirl=glGenLists(1);glNewList(swirl,GL_COMPILE);glBegin(GL_QUADS);
  for(int j=0;j<50;j++)for(int i=0;i<96;i++)for(int k=0;k<4;k++){
   double a=(i+(k==1||k==2))*pi/48,r=(j+(k>=2))*.02,b=a+r*3.8;
   col({.8,1,1});uv({sin(a)*r*.334,.26*(1-r*r)-.051,cos(a)*r*.334},.5+cos(b)*r*.48,.5+sin(b)*r*.48);
  }glEnd();glEndList();}
  glCallList(swirl);glMatrixMode(GL_TEXTURE);glPopMatrix();glMatrixMode(GL_MODELVIEW);tex(0);aura({0,-.086,0},.37,ice);
  static GLuint mote=0;
  if(!mote){mote=glGenLists(1);glNewList(mote,GL_COMPILE);ball({0,0,0},{.0016,.002,.0016},ice,8);glEndList();}
  for(int i=0;i<74;i++){
   double a=i*2.39+now*.4,r=.325-.125*pow(sin(17*i+.3*now),6);
   V q={r*cos(a),-.09,r*sin(a)};glPushMatrix();move(q);glCallList(mote);glPopMatrix();aura(q,.016,ice);
  }
 }
 glPopMatrix();
}
void shadow(V p,double r){
 glDepthMask(0);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
 glBegin(GL_TRIANGLE_FAN);glColor4f(.003,.005,.01,.91);v(p+Z*.002);
 for(int j=0;j<=48;j++){double a=j*pi/24;glColor4f(0,0,0,0);v(p+V{cos(a)*r,sin(a)*r,.002});}
 glEnd();glDisable(GL_BLEND);glDepthMask(1);
}
void seals(int i,double *f){
 V base=center(sites[i]);
 if((base-V{camX,camY,0}).len()>4.8)return;
 V theme=i==0?V{.31,.69,.84}:i==1?V{.97,.56,.17}:V{.54,.41,.99};
 glPushMatrix();move(base+Z*.005);
 glRotated(90,1,0,0);
 for(double radius:{.32,.348,.89,.92})ring({},radius,.003,theme*.62,112);
 for(int j=0;j<32;j++){
  double a=j*pi/16;
  V r={sin(a),0,cos(a)};
  rod(r*.89,r*(j%4==0?.815:.866),.004,.002,gold,6);
 }
 if(i==0){
  for(int j=0;j<8;j++){
   double a=j*pi/4;
   rod(V{sin(a),0,cos(a)}*.79,V{sin(a+pi*.75),0,cos(a+pi*.75)}*.79,.002,.002,theme*.6,6);
  }
 }else if(i==1){
  for(int side:{-1,1})ring({.51*side,0,0},.176,.004,theme,40);
 }else for(int j=0;j<4;j++){
  rot(90,0,1,0);ring({.57,0,0},.144,.004,theme,40);
 }
 glPopMatrix();
 for(int k=0;k<4;k++){
  V p=base+V{k==0||k==3?-1.:1.,k<2?-1.:1.,0};
  bool lit=int(f[79+i])&(1<<k);
  V c=lit?ice:V{1,.52,.145};
  shadow(p,.31);glPushMatrix();move(p);
  tex(5);
  rod({},Z*.042,.184,.15,{.35,.39,.42},8);
  rod(Z*.042,Z*.168,.111,.08,{.42,.45,.47},8);
  rod(Z*.168,Z*.194,.13,.14,{.51,.46,.37},12);
  tex(0);rod(Z*.194,Z*.201,.139,.138,c*.69,16);
  int beads=i==1?int(f[85+k]):k+1;
  for(int j=0;j<beads;j++){
   double a=j*2*pi/beads;
   ball({cos(a)*.096,sin(a)*.096,.217},{.013,.013,.018},c,10);
  }
  if(i==0){
   rod(Z*.25,Z*.31,.03,.002,c,5);rod(Z*.25,Z*.20,.03,.002,c,5);
  }else if(i==1){
   tex(4);for(int k=0;k<beads;k++)rod(Z*(.205+k*.013),Z*(.215+k*.013),.065,.063,gold,12);tex(0);
  }else{
   rot(now*25,0,0,1);ring(Z*.285,.071,.006,c);ball(Z*.285,{.053,.053,.053},lit?ice:dark);
  }
  aura(Z*.272,.124,c*.48);
  glPopMatrix();
 }
}
// Mantle of the tomb warden, suspended over independently swinging strips.
void warden(bool stun){
 V bone={.66,.57,.39},steel={.42,.44,.47},cloth={.17,.185,.212},heat=stun?ice:V{1,.34,.08};
 double wave=sin(now*2.2);
 lighting(true);tex(6);
 rod(Z*.086,Z*.323,.091,.063,cloth,32);
 for(int j=0;j<28;j++){
  double a=2*pi*j/28;
  V d={cos(a),sin(a),0},side={-sin(a),cos(a),0};
  double end=.037+.039*sin(j*71.)+.013*wave;
  glBegin(GL_QUAD_STRIP);
  for(int h=0;h<=9;h++){
   double t=h/9.,r=.066+.051*t*t+.009*sin(j*27.);
   V p=d*r+Z*(.318*(1-t)+end*t)+V{sin(j*11.+now*2)*.017*t*t,.074*t*t,0};
   col(cloth*(.74+.37*cos(j*11.)));glNormal3d(d.x,d.y,.2);
   for(int k:{-1,1})uv(p+side*(k*r*.132),j*.061+k*.033,t);
  }glEnd();
 }
 ball({0,0,.337},{.091,.063,.122},steel,28);
 for(int j=0;j<8;j++){
  double z=.238+j*.016,r=.061+.002*j;
  tex(4);rod(Z*z,Z*(z+.018),r,r+.007,steel,16);
 }
 // Pointed hood with a recessed face.
 tex(6);
 for(int i=0;i<20;i++){
  double a=i*pi/20;
  V p={cos(a)*.068,.023,.427+sin(a)*.089};
  V q={cos(a+pi/20)*.068,.023,.427+sin(a+pi/20)*.089};
  glBegin(GL_QUADS);glNormal3d(cos(a),-.36,sin(a));col(cloth*1.55);
  uv(p+V{0,-.106,-.011},i*.061,0);uv(q+V{0,-.106,-.011},(i+1)*.061,0);
  uv(q+V{0,.056,-.042},(i+1)*.061,1);uv(p+V{0,.056,-.042},i*.061,1);glEnd();
 }
 ball({0,-.006,.438},{.061,.061,.073},cloth*.63,24);
 lighting(false);tex(8);
 // Curved, tapered bone mask with sculpted bridge, sockets and jaw.
 glBegin(GL_QUADS);
 for(int i=0;i<30;i++)for(int j=0;j<30;j++)for(int k=0;k<4;k++){
  double u=(i+(k==1||k==2))/30.,t=(j+(k>=2))/30.,x=2*u-1;
  double nose=.011*exp(-x*x*65-(t-.5)*(t-.5)*35);
  double socket=.006*exp(-pow(abs(x)-.52,2)*24-pow(t-.33,2)*104);
  double depth=.094-x*x*.039-.03*pow(2*t-1,2)+nose-socket;
  col(V{.95,.88,.79}*(.96-.39*x*x-.21*t));
  uv({x*(.052-.024*pow(t,3)),-depth,.499-.112*t},u,t);
 }glEnd();tex(0);lighting(true);
 for(int side:{-1,1}){
  double s=side;
  tex(1);V root={s*.053,.008,.474};
  for(int j=0;j<7;j++){
   V q=root+V{s*(.014+.009*sin(j*1.2)),.007*cos(j*2.),.012+j*.0026};
   rod(root,q,.015-.002*j,.013-.002*j,bone,10);
   if(j==1||j==3||j==4)rod(root,root+V{-.018*s,-.016,.066},.007,.0003,bone,10);
   root=q;
  }
  tex(4);
  for(int j=0;j<6;j++){
   V a={0,-.071,.275+j*.016},b={s*(.079+j*.003),-.034,.299+j*.018};
   rod(a,b,.007,.012,bone*.79);
   rod(b,{s*.099,.016,b.z+.026},.012,.004,steel);
  }
  V shoulder={s*.109,0,.371},elbow={s*.146,-.009,.265+.019*s*wave};
  V hand={s*.131,-.139,.206-.036*s*wave+.028*s};
  tex(6);
  for(int j=0;j<4;j++){
   V a=shoulder+V{s*j*.01,0,-.016*j};
   rod(a,a+Z*.031,.056,.033,steel,16);
   tex(4);rod(a,a+Z*.003,.058,.056,gold,20);tex(6);
  }
  for(int j=0;j<5;j++){
   V p=shoulder+V{j*.012*s,-.025+j*.011,0};
   rod(p,p+V{(.01+j*.017)*s,.02,.095-j*.016},.013,.0004,steel);
  }
  rod(shoulder,elbow,.029,.022,cloth);rod(elbow,hand,.032,.017,steel);
  tex(4);ball(hand,{.022,.018,.028},steel);
  for(int j=0;j<5;j++){
   V a=hand+V{.009*(j-2),-.009,0},b=a+V{.002*(j-2),-.023,-.034+.004*abs(j-2)};
   rod(a,b,.005,.004,bone);rod(b,b+V{-.004*s,.01,-.022},.004,.0002,bone);
  }
  if(side>0){
   V tip=hand+V{.055,0,.285};rod(hand-Z*.193,tip,.007,.01,gold*.65);
   tex(6);for(int j=0;j<12;j++){
    double a=j*.113;
    V p=tip+V{.117*sin(a),0,.104*(cos(a)-1)};
    rod(p,p+V{.014*cos(a),0,-.014*sin(a)},.019-j*.00155,.0175-j*.00155,steel);
   }
  }
 }
 tex(0);lighting(false);
 for(int i:{-1,1}){
  V p={i*.024,-.084,.461};ball(p,{.005,.002,.0025},heat);aura(p,.016,heat);
 }
 V p={0,-.087,.348};ring(p,.020,.002,gold);
 for(int i:{-1,1})rod(p,p+Z*(i*.027),.009,.0003,heat,6);aura(p,.037,heat*.62);
}
void sword(double pulse,double sway){
 double time=clamp((.5-pulse)*2,0.,1.),s=sin(pi*time),cut=s*s;
 glPushMatrix();glLoadIdentity();
 double tx=.391-.44*cut,ty=-.334+.026*s+sway,tz=-.729-.095*s;
 glTranslated(tx,ty,tz);
 rot(9+74*cut,0,0,1);rot(-39+12*s,1,0,0);
 V U={0,1,0},X={1,0,0},leather={.31,.203,.131},steel={.72,.77,.82},brass={.81,.628,.381};
 lighting(true);tex(6);
 // Keep the elbow below the frame as the wrist rotates through the arc.
 double rz=-(9+74*cut)*pi/180,rx=(39-12*s)*pi/180;
 double ex=.698-tx,ey=-.558-ty,ez=-.385-tz,y1=sin(rz)*ex+cos(rz)*ey;
 V fore={cos(rz)*ex-sin(rz)*ey,cos(rx)*y1-sin(rx)*ez,sin(rx)*y1+cos(rx)*ez};
 V wrist={.058,-.021,.058},axis=fore-wrist;
 rod(fore,wrist,.093,.062,steel,36);
 for(int i=0;i<7;i++){
  double r=.064+.005*i;
  V p=wrist+axis*(i*.142);
  tex(4);rod(p,p+axis*.135,r,r+.009,steel,32);
  tex(4);rod(p+axis*.109,p+axis*.137,r+.009,r+.009,i%3?steel:brass,32);
  ball(p+V{-.025,.031,.051},{.006,.006,.006},brass);
 }
 static GLuint grip=0;
 if(!grip){grip=glGenLists(1);glNewList(grip,GL_COMPILE);
 tex(4);rod(U*(-.18),U*.117,.026,.025,leather,24);
 for(int i=-15;i<10;i++)rod(U*(i*.01),U*(i*.01+.002),.027,.027,brass*.6,20);
 tex(6);ball({0,-.17,0},{.038,.042,.038},brass,32);
 ball({.039,0,.014},{.058,.072,.059},leather,32);
 for(int j=0;j<4;j++){
  double h=.05-j*.032;
  V a={.052,h,.051},b={.003,h,.052},c={-.03,h,.028},d={-.03,h,-.017};
  tex(4);rod(a,b,.018,.017,steel,20);rod(b,c,.017,.016,steel,20);
  rod(c,d,.016,.012,steel,20);
  for(V q:{a,b,c}){
   tex(6);ball(q,{.018,.016,.018},steel,20);
   tex(4);ball(q+V{-.006,.001,.016},{.004,.004,.004},brass);
  }
 }
 tex(6);rod({.068,.025,.048},{.001,.068,.047},.024,.019,steel,20);
 ball({.005,.066,.044},{.023,.019,.024},steel,20);
 for(int i:{-1,1}){
  for(int j=0;j<19;j++){
   auto point=[&](int k){double a=k/19.;return V{.173*i*a,.108+.032*sin(a*pi)-.016*a,.009*sin(a*pi)};};
   double r=.021-.00067*j;
   tex(6);rod(point(j),point(j+1),r,r-.0003,brass,16);
   tex(4);rod(point(j)+Z*r,point(j+1)+Z*(r-.0003),.003,.003,steel,12);
   if(j%4==0)ball(point(j),{r*1.09,r*1.09,r*1.09},brass,16);
  }
  tex(6);ball({.17*i,.093,0},{.011,.023,.013},brass,20);
 }
 tex(6);ball(U*.119,{.052,.057,.026},brass,32);
 lighting(false);tex(0);ring({0,.118,.027},.023,.003,brass);
 ball({0,.119,.028},{.012,.016,.011},ice*.62,24);glEndList();}
 glCallList(grip);aura({0,.119,.041},.028,ice*.48);
 tex(4);
 // Ground blade: spine, dark fuller, polished flats and sharpened bevels.
 double xs[]={0,.15,.24,.34,.86,1},zs[]={.006,.005,.01,.012,.005,0};
 double levels[]={.152,.213,.247,.297,.638,.759},widths[]={.031,.041,.041,.034,.023,.0002};
 for(int i:{-1,1})for(int j=0;j<5;j++)for(int l=0;l<5;l++){
  double light[]={.38,.77,.48,i>0?.56:1.,i>0?1.25:.69};
  glBegin(GL_QUADS);
  for(int k:{0,1,2,3}){
   int b=j+(k==1||k==2),a=l+(k>=2);
   col(steel*(light[j]*(.86+.14*sin(levels[a]*23+s*3))));
   uv({i*xs[b]*widths[a],levels[a],zs[b]*widths[a]/.035},.5+i*xs[b]*.085,levels[a]*2);
  }glEnd();
 }
 tex(0);
 for(int j=0;j<8;j++){
  double y=.209+j*.029;
  for(int i:{-1,1})rod({0,y,.009},{.0038*i,y+.006,.01},.0009,.0007,cut>.1?ice:brass,6);
 }
 if(cut>.1){
  glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);
  glBegin(GL_QUAD_STRIP);
  for(int i=0;i<=21;i++){
   double a=i*.028;col(ice*((1-i/21.)*cut*.65));
   v({sin(a)*.74,cos(a)*.74,0});col({0,0,0});v({sin(a)*.2,cos(a)*.2,0});
  }glEnd();glDepthMask(1);glDisable(GL_BLEND);
 }
 glPopMatrix();
}
#include "Well.h"
#include "Labyrinth.h"
#include "Weave.h"
extern "C" {
JNIEXPORT void JNICALL Java_MazeGame_ime(JNIEnv*,jclass){
 HWND f=GetForegroundWindow();DWORD pid=0;GetWindowThreadProcessId(f,&pid);
 if(pid==GetCurrentProcessId()&&IsWindowVisible(f))ImmAssociateContextEx(f,NULL,IACE_CHILDREN);
}
JNIEXPORT jboolean JNICALL Java_MazeGame_initGL(JNIEnv*,jclass){
 WNDCLASSW c={};c.style=CS_OWNDC;c.lpfnWndProc=DefWindowProcW;c.hInstance=GetModuleHandle(NULL);c.lpszClassName=L"RuinsSurface";RegisterClassW(&c);
 windowGL=CreateWindowW(c.lpszClassName,L"",WS_POPUP,0,0,2560,1440,NULL,NULL,c.hInstance,NULL);
 dc=GetDC(windowGL);
 PIXELFORMATDESCRIPTOR p={};p.nSize=sizeof(p);p.nVersion=1;p.dwFlags=PFD_DRAW_TO_WINDOW|PFD_SUPPORT_OPENGL|PFD_DOUBLEBUFFER;
 p.iPixelType=PFD_TYPE_RGBA;p.cColorBits=32;p.cDepthBits=24;
 if(!windowGL||!SetPixelFormat(dc,ChoosePixelFormat(dc,&p),&p))return false;
 rc=wglCreateContext(dc);if(!wglMakeCurrent(dc,rc))return false;
 // Negotiate 4x multisampling; keep the original context if unsupported.
 using ChooseAA=BOOL(WINAPI*)(HDC,const int*,const FLOAT*,UINT,int*,UINT*);
 auto choose=(ChooseAA)wglGetProcAddress("wglChoosePixelFormatARB");
 int opts[]={0x2001,1,0x2010,1,0x2011,1,0x2013,0x202B,0x2014,24,0x2022,24,0x2041,1,0x2042,2,0};
 int pf;UINT count=0;
 if(choose&&choose(dc,opts,nullptr,1,&pf,&count)&&count){
  HWND win=CreateWindowW(c.lpszClassName,L"",WS_POPUP,0,0,2560,1440,NULL,NULL,c.hInstance,NULL);
  HDC alt=GetDC(win);
  if(win&&SetPixelFormat(alt,pf,&p)){
   HGLRC multi=wglCreateContext(alt);
   if(multi&&wglMakeCurrent(alt,multi)){
    wglDeleteContext(rc);ReleaseDC(windowGL,dc);DestroyWindow(windowGL);windowGL=win;rc=multi;dc=alt;
    glEnable(0x809D);
   }else wglMakeCurrent(dc,rc);
  }
 }
 quad=gluNewQuadric();gluQuadricTexture(quad,GL_TRUE);
 glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glClearColor(.011,.017,.034,1);
 return true;
}
JNIEXPORT jstring JNICALL Java_MazeGame_renderer(JNIEnv* e,jclass){
 return e->NewStringUTF((const char*)glGetString(GL_RENDERER));
}
JNIEXPORT void JNICALL Java_MazeGame_texture(JNIEnv* e,jclass,jint id,jint w,jint h,jbyteArray data){
 tex(id);auto p=e->GetByteArrayElements(data,NULL);
 glTexParameteri(GL_TEXTURE_2D,0x8191,GL_TRUE);
 glTexImage2D(GL_TEXTURE_2D,0,GL_RGB,w,h,0,0x80E0,GL_UNSIGNED_BYTE,p);
 glTexParameterf(GL_TEXTURE_2D,0x84FE,8.f);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
 glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
 e->ReleaseByteArrayElements(data,p,JNI_ABORT);tex(0);
}
JNIEXPORT void JNICALL Java_MazeGame_layout3D(JNIEnv* e,jclass,jint n,jintArray m,jintArray a){
 for(auto &l:lists)if(l){glDeleteLists(l,1);l=0;}
 campaign=e->GetArrayLength(a)==4+n*n;
 if(campaign)e->GetIntArrayRegion(a,4,n*n,pit);
 N=n;e->GetIntArrayRegion(m,0,n*n,mapGrid);e->GetIntArrayRegion(a,0,4,sites);
 if(campaign)for(int i=0;i<n*n;i++)if(pit[i]<0)mapGrid[i]=0;
 double az=(mapGrid[N+2]?pi/2:0)+.185;
 moon=V{cos(az),sin(az),.735}.unit();
 lamps.clear();
 for(int i=0;i<n*n;i++)if(!mapGrid[i])for(int k=0;k<4;k++)
  if(mapGrid[i+shift(k)]&&lampAt(i,k))lamps.push_back({center(i)+axis(k)*.35+Z*.407,{1.55,.74,.25}});
 for(int i:sites)lamps.push_back({center(i)+Z*.4,{.12,.79,.93}});
}
JNIEXPORT void JNICALL Java_MazeGame_draw3D(JNIEnv* e,jclass,jintArray pixels,int w,int h,jdoubleArray params){
 double f[1800]={};e->GetDoubleArrayRegion(params,0,min(1800,(int)e->GetArrayLength(params)),f);
 camX=f[0];camY=f[1];dir=f[2];tilt=f[3];now=f[4];
 glViewport(0,0,w,h);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
 glMatrixMode(GL_PROJECTION);glLoadIdentity();double edge=.0059;
 glFrustum(-edge*w/h,edge*w/h,edge,-edge,.01,70);
 glMatrixMode(GL_MODELVIEW);glLoadIdentity();
 V right={-sin(dir),cos(dir),0},forward={cos(dir)*cos(tilt),sin(dir)*cos(tilt),sin(tilt)},up=cross(forward,right);
 double mat[]={right.x,up.x,-forward.x,0,right.y,up.y,-forward.y,0,0,up.z,-forward.z,0,0,0,0,1};
 glLoadMatrixd(mat);if(f[89])moon=V{.24,-1,.355}.unit();sky();glClear(GL_DEPTH_BUFFER_BIT);
 glTranslated(-camX,-camY,-.205-f[5]-f[90]);
 GLfloat haze[]={.04f,.073f,.11f,1};glFogfv(GL_FOG_COLOR,haze);glFogi(GL_FOG_MODE,GL_EXP2);glFogf(GL_FOG_DENSITY,f[91]<0&&f[90]>.88?.11:.155);glEnable(GL_FOG);
 if(f[89])wellScene(f);else {
 frame++;
 for(int i=0;i<N*N;i++)if(!mapGrid[i]){
  V delta=center(i)-V{camX,camY,0};
  if(delta.len()>11||delta.dot(forward)<-1.6){if(lists[i]&&frame-age[i]>180){glDeleteLists(lists[i],1);lists[i]=0;}continue;}
  bool show=delta.len()<2||(f[91]<0&&f[90]>.93);
  for(double dx:{-.47,0.,.47})for(double dy:{-.47,0.,.47})
    if(!show&&visible({camX,camY,.25},center(i)+V{dx,dy,.25}))show=true;
  if(!show)continue;
  age[i]=frame;
  if(!lists[i]){lists[i]=glGenLists(1);glNewList(lists[i],GL_COMPILE);cellMesh(i);glEndList();}
  glCallList(lists[i]);
 }
 for(auto l:lamps)if(l.c.x>1&&(l.p-V{camX,camY,0}).len()<6)aura(l.p,.168,fire*.72);
 if(campaign&&f[91]<0&&f[90]>.88){
  // Cap walls which used to be open when viewed from the belfry.
  tex(7);glBegin(GL_QUADS);
  for(int i=0;i<N*N;i++)if(mapGrid[i]){
   V p=center(i)+Z*(H-.042);
   if(hypot(p.x-camX,p.y-camY)>13)continue;
   col(stone*(.62+.09*sin(i*35.)));
   uv(p+V{-.5,-.5,0},0,0);uv(p+V{.5,-.5,0},2,0);
   uv(p+V{.5,.5,0},2,2);uv(p+V{-.5,.5,0},0,2);
  }
  glEnd();tex(0);
 }
 if(campaign&&f[91]<0)WeaveArt::draw(f);
 else if(campaign)for(int j=0;j<int(f[91]);j++)drawChamber(f+92+j*12,f[180+j]);
 for(int i=campaign?3:0;i<4;i++){
  if((center(sites[i])-V{camX,camY,0}).len()>7)continue;
  if(i<3)seals(i,f);
  shadow(center(sites[i]),.36);glPushMatrix();move(center(sites[i]));
  if(i==3){for(int k=0;k<4;k++)if(!mapGrid[sites[i]+shift(k)]){rot(k*90+90,0,0,1);break;}gateway(f[10]>0);}
  else altar(i,f[7+i]>0);
  glPopMatrix();
 }
 for(int i=0;i<f[11];i++){
  double *g=f+12+4*i;
  if(g[2]>=2||hypot(g[0]-camX,g[1]-camY)>6.2||!visible({camX,camY,.22},{g[0],g[1],.28}))continue;
  shadow({g[0],g[1],0},.215);glPushMatrix();glTranslated(g[0],g[1],.012*sin(now*2.9+i));rot(90+atan2(camY-g[1],camX-g[0])*180/pi,0,0,1);
  glScaled(.79,.81,.85);warden(g[3]>0);glPopMatrix();
 }
 if(f[78]>0){
  gen.seed(15);double t=.32-f[78];V p={f[76],f[77],.31};
  aura(p,.22,fire*f[78]*3);
  for(int i=0;i<26;i++){V d={rnd()-.5,rnd()-.5,rnd()-.27};V q=p+d*t-Z*(t*t*1.61);rod(q,q+d*.035,.003,.0002,i%3?fire:ice,4);}
 }
 }
 glDisable(GL_FOG);glClear(GL_DEPTH_BUFFER_BIT);sword(f[6],f[5]*2.8);
 auto out=e->GetPrimitiveArrayCritical(pixels,NULL);
 glReadPixels(0,0,w,h,0x80E1,GL_UNSIGNED_BYTE,out);e->ReleasePrimitiveArrayCritical(pixels,out,0);
}
}





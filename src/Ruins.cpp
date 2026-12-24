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
GLuint distant[1600]={};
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
#include "Relic.h"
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
 if(campaign&&pit[i]==-3)return false; // Lift guides occupy the wall fixture positions.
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

// Keep the triangles intersecting the beam centreline, including bevels.
struct Facet { V a,b,c; };
vector<Facet> impactFaces[1600][4];
void masonry(int i,int k){
 V out=axis(k),u=cross(out,Z),o=center(i)+out*.5;
 auto &facets=impactFaces[i][k];facets.clear();
 double angle=k*90.-90;
 tex(7);col({.15,.175,.2});glBegin(GL_QUADS);
 for(int j=0;j<4;j++)uv(o+out*.008+u*((j==1||j==2)?.507:-.507)+Z*(j>=2?H-.02:-.025),j==1||j==2?2:0,j>=2?3:0);
 glEnd();tex(0);
 asset(1,o+out*.074+Z*(H*.5-.024),1.003,.194,H+.048,angle);
 asset(2,o+out*.014+Z*.017,1.001,.113,.067,angle);
 asset(3,o+out*.071+Z*(H-.018),.998,.221,.057,angle);
 if((i+3*k)%3==0){
  V t=o-out*.039+u*(i%2?.29:-.29);
  asset(8,t+Z*1.03,.125,.053,.48,angle);
  asset(9,t+Z*.87,.138,.043,.163,angle);
 }
 if((i+k)%2)asset(7,o-out*.047+Z*.032,.273,.085,.073,angle);
 if(lampAt(i,k)){
  asset(10,o-out*.105+Z*.403,.122,.191,.326,angle);
  V flame=o-out*.15+Z*.406;
  sprite(86,flame-out*.047,u*.032,Z*.069,0,0,.119,.208,.8);
  glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);glDepthMask(0);
  glBegin(GL_TRIANGLE_FAN);col({.61,.264,.049});v(o-out*.028+Z*.41);
  for(int l=0;l<=24;l++){col({});v(o-out*.029+Z*.41+(u*cos(l*pi/12)+Z*sin(l*pi/12))*.39);}
  glEnd();glDepthMask(1);glDisable(GL_BLEND);
 }
}
void cellMesh(int i){
 gen.seed(i*7531+47);nearLights.clear();
 for(auto l:lamps)if((center(i)-l.p).len()<2.6)nearLights.push_back(l);
 if(campaign&&(pit[i]>0||pit[i]==-2)){
  asset(6,center(i)-Z*.287,1.002,1.002,.55);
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
 tex(7);col({.21,.23,.28});glBegin(GL_QUADS);
 V base=center(i)-Z*.012;
 for(int k=0;k<4;k++)uv(base+(axis(k)+axis(k+1))*.508,k==0||k==3?3:0,k<2?3:0);
 glEnd();tex(0);
 for(int k=0;k<4;k++)asset(4,center(i)+(axis(k)+axis(k+1))*.25-Z*.016,.505,.505,.034,((i+k)%4)*90);
 for(int k=0;k<4;k++)if(mapGrid[i+shift(k)]){
  masonry(i,k);
  if((i+k)%3==1)asset(5,center(i)+axis(k)*.398+Z*.006,.112,.085,.023,i%161);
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
#include "Firmament.h"
void gateway(bool open){
 asset(46,Z*.414,.81,.17,.81);
 if(open){glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);glDepthMask(0);
 for(int k:{-1,1})asset(88,{0,k*.098,.414},.54,.01,.54);
 glDepthMask(1);glDisable(GL_BLEND);}
}
void shadow(V p,double r){
 glDepthMask(0);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
 glBegin(GL_TRIANGLE_FAN);glColor4f(.003,.005,.01,.91);v(p+Z*.002);
 for(int j=0;j<=48;j++){double a=j*pi/24;glColor4f(0,0,0,0);v(p+V{cos(a)*r,sin(a)*r,.002});}
 glEnd();glDisable(GL_BLEND);glDepthMask(1);
}
// Mantle of the tomb warden, suspended over independently swinging strips.
void warden(bool stun){
 asset(28,Z*.251,.317,.183,.474);
 if(stun)aura(Z*.356,.13,ice);
}
void sword(double pulse,double sway){
 double time=clamp((.5-pulse)*2,0.,1.),s=sin(pi*time),cut=s*s;
 glPushMatrix();glLoadIdentity();
 double tx=.391-.44*cut,ty=-.334+.026*s+sway,tz=-.729-.095*s;
 glTranslated(tx,ty,tz);
 rot(9+74*cut,0,0,1);rot(-39+12*s,1,0,0);
 rot(-15,1,0,0);glTranslated(.003,0,.284);
 asset(17,{},.332,.091,.732);
 // Keep the sleeve connected to the off-screen elbow throughout the swing.
 double mv[16];glGetDoublev(GL_MODELVIEW_MATRIX,mv);
 V cuff={mv[12]+.143*mv[0]-.235*mv[8],mv[13]+.143*mv[1]-.235*mv[9],mv[14]+.143*mv[2]-.235*mv[10]};
 V elbow={.79,-.69,-.51},dir=(elbow-cuff).unit(),side=cross(dir,{0,0,1}).unit(),up=cross(dir,side);
 double frame[]={side.x,side.y,side.z,0,up.x,up.y,up.z,0,dir.x,dir.y,dir.z,0,0,0,0,1};
 glPushMatrix();glLoadIdentity();move((elbow+cuff)*.5);glMultMatrixd(frame);
 asset(18,{},.141,.128,(elbow-cuff).len()+.042);glPopMatrix();
 if(cut>.02){
  sprite(87,Z*.185,{.26,0,0},Z*.088,0,0,1,.408,cut);
  glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);glDepthMask(0);
  for(int i:{-1,1}){glBegin(GL_TRIANGLES);col(ice*cut);v({0,0,.41});v({0,0,-.1});col({});v({i*.132,0,.03});glEnd();}
  glDepthMask(1);glDisable(GL_BLEND);
 }
 glPopMatrix();
}
#include "Weave.h"
extern "C" {
JNIEXPORT jboolean JNICALL Java_MazeGame_relics(JNIEnv* e,jclass,jbyteArray bytes){
 int n=e->GetArrayLength(bytes);auto p=e->GetByteArrayElements(bytes,0);
 if(!p)return false;
 bool ok=Relic::load((unsigned char*)p,n);e->ReleaseByteArrayElements(bytes,p,JNI_ABORT);return ok;
}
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
 glPixelStorei(GL_UNPACK_ALIGNMENT,1);
 if(id==12)Vault::relief((unsigned char*)p,w,h);
 glTexParameteri(GL_TEXTURE_2D,0x8191,GL_TRUE);
 glTexImage2D(GL_TEXTURE_2D,0,GL_RGB,w,h,0,id>=11?GL_RGB:0x80E0,GL_UNSIGNED_BYTE,p);
 glPixelStorei(GL_UNPACK_ALIGNMENT,4);
 glTexParameterf(GL_TEXTURE_2D,0x84FE,8.f);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
 glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
 e->ReleaseByteArrayElements(data,p,JNI_ABORT);tex(0);
}
JNIEXPORT void JNICALL Java_MazeGame_layout3D(JNIEnv* e,jclass,jint n,jintArray m,jintArray a){
 for(auto &l:lists)if(l){glDeleteLists(l,1);l=0;}
 for(auto &l:distant)if(l){glDeleteLists(l,1);l=0;}
 for(auto &cell:impactFaces)for(auto &face:cell)face.clear();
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
 if(f[1799]>0){
  displayRelic(int(f[1799]),f[1798],{f[1795],f[1796],f[1797]});
  auto p=e->GetPrimitiveArrayCritical(pixels,0);glReadPixels(0,0,w,h,0x80E1,GL_UNSIGNED_BYTE,p);e->ReleasePrimitiveArrayCritical(pixels,p,0);return;
 }
 glMatrixMode(GL_PROJECTION);glLoadIdentity();double edge=.0059;
 glFrustum(-edge*w/h,edge*w/h,edge,-edge,.01,70);
 glMatrixMode(GL_MODELVIEW);glLoadIdentity();
 V right={-sin(dir),cos(dir),0},forward={cos(dir)*cos(tilt),sin(dir)*cos(tilt),sin(tilt)},up=cross(forward,right);
 double mat[]={right.x,up.x,-forward.x,0,right.y,up.y,-forward.y,0,0,up.z,-forward.z,0,0,0,0,1};
 glLoadMatrixd(mat);sky(.205+f[5]+f[90]);glClear(GL_DEPTH_BUFFER_BIT);
 glTranslated(-camX,-camY,-.205-f[5]-f[90]);
 float high=clamp(float((f[90]-.7)*1.3),0.f,1.f);
 GLfloat haze[]={.04f+.13f*high,.073f+.22f*high,.11f+.28f*high,1};glFogfv(GL_FOG_COLOR,haze);glFogi(GL_FOG_MODE,GL_EXP2);glFogf(GL_FOG_DENSITY,.155-.024*high);glEnable(GL_FOG);
 frame++;
 for(int i=0;i<N*N;i++)if(!mapGrid[i]){
  V delta=center(i)-V{camX,camY,0};
  if(delta.len()>11+4*high||delta.dot(forward)<-1.6){if(lists[i]&&frame-age[i]>180){glDeleteLists(lists[i],1);lists[i]=0;}continue;}
  bool show=delta.len()<2||(f[91]<0&&f[90]>.93);
  for(double dx:{-.47,0.,.47})for(double dy:{-.47,0.,.47})
    if(!show&&visible({camX,camY,.25},center(i)+V{dx,dy,.25}))show=true;
  if(!show)continue;
  // Never build a detailed brick mesh just because the rising camera clears a wall.
  if(delta.len()>(high>.1?4.8:6.8)){
   if(!distant[i]){
   distant[i]=glGenLists(1);glNewList(distant[i],GL_COMPILE);
   V p=center(i);
   if(pit[i]!=-2)slab(p.x-.5,p.y-.5,p.x+.5,p.y+.5,0,0,.03,stone*.37);
   for(int k=0;k<4;k++)if(mapGrid[i+shift(k)]){
    V a=p+axis(k)*.5,b=axis(k+1)*.5;
    tex(7);face(a+b,a-b,a-b+Z*H,a+b+Z*H,3,4,stone*.51);
   }
   glEndList();
   }
   glCallList(distant[i]);
   if(lists[i])age[i]=frame;
   continue;
  }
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
   if(hypot(p.x-camX,p.y-camY)>15)continue;
   col(stone*(.62+.09*sin(i*35.)));
   uv(p+V{-.5,-.5,0},0,0);uv(p+V{.5,-.5,0},2,0);
   uv(p+V{.5,.5,0},2,2);uv(p+V{-.5,.5,0},0,2);
  }
  glEnd();tex(0);
 }
 WeaveArt::draw(f);
 for(int i=3;i<4;i++){
  if((center(sites[i])-V{camX,camY,0}).len()>7)continue;
  shadow(center(sites[i]),.36);glPushMatrix();move(center(sites[i]));
  if(i==3){for(int k=0;k<4;k++)if(!mapGrid[sites[i]+shift(k)]){rot(k*90+90,0,0,1);break;}gateway(f[10]>0);}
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
 glDisable(GL_FOG);glClear(GL_DEPTH_BUFFER_BIT);sword(f[6],f[5]*2.8);
 auto out=e->GetPrimitiveArrayCritical(pixels,NULL);
 glReadPixels(0,0,w,h,0x80E1,GL_UNSIGNED_BYTE,out);e->ReleasePrimitiveArrayCritical(pixels,out,0);
}
}



// Sky geometry is drawn with its own depth range before the labyrinth.
namespace Vault {
constexpr double tau=2*pi;
GLuint dome=0,orb=0,peaks=0,cloud=0;
double sat(double t){return clamp(t,0.,1.);}
double ramp(double t){t=sat(t);return t*t*(3-2*t);}
V mix(V a,V b,double t){return a+(b-a)*sat(t);}
double hash2(int x,int y){
 unsigned k=unsigned(x)*0x9e3779b1u+unsigned(y)*0x85ebca77u;
 k^=k>>16;k*=0x7feb352du;k^=k>>15;k*=0x846ca68bu;k^=k>>16;
 return (k&65535)/65535.;
}
double noise(double x,double y){
 int a=int(floor(x)),b=int(floor(y));double s=ramp(x-a),t=ramp(y-b);
 return (hash2(a,b)*(1-s)+hash2(a+1,b)*s)*(1-t)
       +(hash2(a,b+1)*(1-s)+hash2(a+1,b+1)*s)*t;
}
double field(double x,double y){
 double v=0,w=.55;
 for(int k=0;k<5;k++){
  v+=w*noise(x,y);w*=.49;double u=x*1.74+y*1.19+5.4;y=y*1.74-x*1.19;x=u;
 }
 return v;
}
V polar(double a,double b){return {cos(a)*cos(b),sin(a)*cos(b),sin(b)};}
void shell(){
 // Continuous atmospheric sphere, down to the nadir.
 tex(0);
 for(int j=-32;j<32;j++){
  glBegin(GL_QUAD_STRIP);
  for(int i=0;i<=128;i++)for(int k:{0,1}){
   double a=tau*i/128,b=pi*(j+k)/64;
   double glow=exp(-pow(max(0.,b)/.208,1.4));
   V base=mix({.012,.024,.068},{.146,.346,.515},glow);
   if(b<0)base=mix(base,{.055,.125,.232},-b*1.7);
   col(base);v(polar(a,b)*62);
  }glEnd();
 }
 // One panorama. Blend its longitude edges and poles into the continuous sky.
 glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);tex(11);
 glPushMatrix();rot(-47,0,1,0);rot(22,1,0,0);
 for(int j=0;j<52;j++){
  glBegin(GL_QUAD_STRIP);
  for(int i=0;i<=192;i++)for(int k:{0,1}){
   double x=i/192.,t=(j+k)/52.,a=tau*x-1.88,b=t*2.46-1.07;
   double f=ramp(min(x,1-x)*12)*ramp((1-t)*6)*ramp(t*6);
   col(V{.54,.62,.73}*f);uv(polar(a,b)*58,.002+.996*x,.998-.996*t);
  }glEnd();
 }
 glPopMatrix();tex(0);
 mt19937 random(4273);
 auto r=[&](){return random()/4294967296.;};
 for(int layer=0;layer<3;layer++){
  glPointSize(1+layer*.6);glBegin(GL_POINTS);
  for(int j=0;j<(layer==0?12400:layer==1?1140:154);j++){
   double a=tau*r(),z=r(),s=r()*ramp(z*6);
   col(mix({.59,.82,1},{1,.86,.64},r())*(s*(.78+.14*layer)));
   v(polar(a,asin(z))*51);
  }glEnd();
 }
 glPointSize(1);glDepthMask(1);glDisable(GL_BLEND);
}
// Project the lunar scan onto the observer-facing hemisphere. Use its local
// contrast as a small relief approximation and shade the sphere by phase.
void relief(unsigned char *p,int w,int h){
 if(orb)glDeleteLists(orb,1);
 orb=glGenLists(1);glNewList(orb,GL_COMPILE);
 tex(12);
 auto sample=[&](int x,int y){return p[(clamp(y,0,h-1)*w+clamp(x,0,w-1))*3]/255.;};
 for(int j=0;j<48;j++){
  glBegin(GL_QUAD_STRIP);
  for(int i=0;i<=144;i++)for(int k:{0,1}){
   double a=tau*i/144,b=1.625*(j+k)/48;
   double x=sin(b)*cos(a),y=sin(b)*sin(a),z=cos(b);
   double u=.5+.49*x,t=.5-.49*y;
   int sx=int(u*w),sy=int(t*h);
   double l=sample(sx,sy),bump=l-.25*(sample(sx-6,sy)+sample(sx+6,sy)+sample(sx,sy-6)+sample(sx,sy+6));
   double light=ramp((-.74*x+.41*y+.46*z+.045)*7);
   col(mix({.09,.173,.33},{1.,1.,.976},light));
   uv(V{x,y,z}*(1.98+.027*bump),u,t);
  }glEnd();
 }
 tex(0);glEndList();
}
void lunar(){
 V m=moon*29,right=cross(moon,Z).unit(),up=cross(right,moon);
 aura(m,7.7,{.19,.24,.31});
 double mat[]={right.x,right.y,right.z,0,up.x,up.y,up.z,0,-moon.x,-moon.y,-moon.z,0,m.x,m.y,m.z,1};
 glPushMatrix();glMultMatrixd(mat);glCallList(orb);glPopMatrix();
 aura(m-moon*2.1,3.5,{.34,.37,.39});
}
// Folded curtains, each edge and vertical ray moves independently.
void curtains(){
 glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(0);
 double t=now*.044;
 for(int layer=0;layer<3;layer++){
  double phase=t+layer*2.17;
  for(int band=0;band<5;band++){
   glBegin(GL_QUAD_STRIP);
   for(int i=0;i<=480;i++){
    double a=tau*i/480,fold=sin(5*a+phase+.88*sin(3*a-t));
    double r=21+2*fold+sin(11*a-t+layer);
    double base=5.7+layer*2.54+1.45*fold+.72*sin(9*a+phase);
    double mask=.1+.9*pow(.5+.5*cos(2*a+phase+.7*sin(5*a)),2);
    double ray=.45+.32*noise(cos(a)*68,sin(a)*68+layer+now*.08)+.23*sin(a*125+phase);
    for(int k:{band,band+1}){
     const double h[]={0,.055,.15,.35,.67,1},lum[]={0,.69,1,.54,.16,0};
     double f=h[k],d=r-.85*f;
     V c=mix({.025,.77,.51},{.21,.16,.54},f*1.48+layer*.14);
     col(c*(mask*ray*lum[k]*.85));
     v({d*cos(a),d*sin(a),base+f*(4.9+2.8*ray+fold)});
    }
   }glEnd();
  }
 }
 glDepthMask(1);glDisable(GL_BLEND);
}
void ranges(){
 // Closed rings of ridged terrain. Snow catches more light on upper slopes.
 tex(13);
 for(int l=0;l<3;l++){
  constexpr int slices=768,rows=12;
  vector<V> grid(slices*(rows+1));
  for(int i=0;i<slices;i++){
   double a=tau*i/slices,x=cos(a),y=sin(a),q=field(5*x+10*l,y*5);
   double ridge=pow(sat((q-.14)*1.4),1.65);
   double top=.42+(2-l)*1.12+(9-2*l)*ridge;
   double radius=45-8*l+2.6*sin(5*a+l)+2*noise(x*11,y*11);
   for(int j=0;j<=rows;j++){
    double t=j/double(rows),d=radius-(1-t)*(7+4*q);
    double ripple=field(36*x+5*t,36*y+l*6-t);
    d+=(ripple-.5)*3;
    grid[j*slices+i]={x*d,y*d,-3+(top+3)*t+(ripple-.5)*3.6*t};
   }
  }
  for(int j=0;j<rows;j++){
   glBegin(GL_TRIANGLE_STRIP);
   for(int i=0;i<=slices;i++)for(int k:{j,j+1}){
    int id=k*slices+i%slices;
    V p=grid[id],dx=grid[k*slices+(i+1)%slices]-grid[k*slices+(i+slices-1)%slices];
    V dy=grid[min(k+1,rows)*slices+i%slices]-grid[max(k-1,0)*slices+i%slices];
    V normal=cross(dx,dy).unit();
    double sun=sat(normal.dot({.31,-.65,.69}));
    double snow=ramp((p.z-3.-l*.43)*.65+normal.z*1.2-.7);
    V rock=mix({.09,.18,.31},{.51,.69,.91},sun);
    V c=mix(rock,V{.84,.92,1}*(.68+.32*sun),snow);
    col(mix(c,{.36,.66,.92},.08+.135*(2-l)+.66*exp(-max(0.,p.z)*.57)));
    uv(p,i*double(21-4*l)/slices+.09*sin(p.z)+l*.3,.87-p.z*.097);
   }glEnd();
  }
 }
 tex(0);
 // Narrow banks of moisture skirt the ridges, softening the foot of the mesh.
 glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);glDepthMask(0);
 for(int l=0;l<3;l++)for(int k=0;k<7;k++){
  glBegin(GL_QUAD_STRIP);
  for(int i=0;i<=512;i++){
   double a=i*tau/512,x=cos(a),y=sin(a),r=32-l*6;
   double q=field(x*11+5*l,y*11),z=.18+(2-l)*.45+q*1.85;
   for(int j:{k,k+1}){
    double t=j/7.,w=field(x*32+t*3,y*32+l);
    double alpha=pow(sin(pi*t),2)*(.23+.63*q)*(.64+w);
    glColor4d(.22+.15*w,.41+.12*w,.61+.11*w,alpha);
    v({x*r,y*r,z+(t-.6)*(2.+2.8*q)+w*.48});
   }
  }glEnd();
 }
 glDepthMask(1);glDisable(GL_BLEND);
}
void mist(){
 // A rolling surface below the ramparts, continuous at every viewing angle.
 constexpr int n=148;
 vector<V> pts((n+1)*(n+1));
 for(int j=0;j<=n;j++)for(int i=0;i<=n;i++){
  double x=(i-n/2)*.48,y=(j-n/2)*.48;
  pts[j*(n+1)+i]={x,y,-1.7+2.6*field(x*.19,y*.29)};
 }
 for(int j=0;j<n;j++){
  glBegin(GL_TRIANGLE_STRIP);
  for(int i=0;i<=n;i++)for(int k:{j,j+1}){
   V p=pts[k*(n+1)+i];
   double light=sat(.52+p.z*.49);
   col(mix({.086,.176,.31},{.36,.55,.68},light));
   v(p);
  }glEnd();
 }
}
void cached(GLuint &id,void (*draw)()){
 if(!id){id=glGenLists(1);glNewList(id,GL_COMPILE);draw();glEndList();}
 glCallList(id);
}
}
void sky(double eye){
 using namespace Vault;
 glDisable(GL_DEPTH_TEST);glDepthMask(0);
 asset(78,{},90,90,90);
 glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);
 asset(89,{},84,84,84);
 glDisable(GL_BLEND);asset(79,moon*29,3.85,3.85,3.85);
 glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
 for(int j=0;j<8;j++){
  double t=j*pi/4;V d{cos(t),sin(t),0};
  if(j==1){
   glBlendFunc(GL_SRC_ALPHA,GL_ONE);
   asset(82,d*34+Z*19,51,.6,16,j*45-90,21);
   glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
  }
  for(int l=0;l<3;l++)
   asset(l==2?80:91-l,d*(32-l*4)+Z*(1-l*1.8-eye),27-l*3,.85,14-l,j*45-90);
  asset(81,d*21-Z*(2+eye),18,.26,7,j*45-90);
 }
 glDisable(GL_BLEND);glDepthMask(1);glEnable(GL_DEPTH_TEST);
 glPushMatrix();glTranslated((N*.5-camX)*.37,(N*.5-camY)*.37,-eye*.75);
 GLfloat air[]={.155f,.295f,.472f,1};
 glFogfv(GL_FOG_COLOR,air);glFogi(GL_FOG_MODE,GL_LINEAR);
 glFogf(GL_FOG_START,20);glFogf(GL_FOG_END,75);glEnable(GL_FOG);
 cached(peaks,ranges);glDisable(GL_FOG);glPopMatrix();
 glPushMatrix();glTranslated((N*.5-camX)*.69+.84*sin(now*.043),(N*.5-camY)*.69,-eye);
 cached(cloud,mist);glPopMatrix();
}

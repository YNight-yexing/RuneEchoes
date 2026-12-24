// GLB meshes cooked in pack.py. Unit bounding boxes, Z up, front -Y.
#include <cstring>
namespace Relic {
int surface[165]={};
GLuint list[165]={};
struct Reader{
 unsigned char *p,*end;
 unsigned char *take(size_t n){if(n>size_t(end-p))throw 1;auto a=p;p+=n;return a;}
 int num(){int i;memcpy(&i,take(4),4);return i;}
};
bool load(unsigned char *p,int len){
 Reader r{p,p+len};
 try{
 glPixelStorei(GL_UNPACK_ALIGNMENT,1);
 for(int t=r.num();t>0;t--){
  int id=r.num(),w=r.num(),h=r.num();if(w<=0||h<=0||w>2048||h>2048)throw 1;
  tex(id);glTexParameteri(GL_TEXTURE_2D,0x8191,GL_TRUE);
  glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,r.take(w*h*4));
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
 }
 for(int k=r.num();k>0;k--){
  int id=r.num();if(id<1||id>164)throw 1;
  list[id]=glGenLists(1);glNewList(list[id],GL_COMPILE);
  for(int j=r.num();j>0;j--){
   int t=r.num(),n=r.num();auto a=(float*)r.take(size_t(n)*32);
   surface[id]=t;tex(t);glBegin(GL_TRIANGLES);
   for(int l=0;l<n;l++,a+=8){
    double gain=id==1?.39+.22*(a[7]+.5):id==4?.41:id>=78&&id<=91?.79:id==28?.93:.84;
    glColor3f(a[2]*gain,a[3]*gain,a[4]*gain);
    glTexCoord2fv(a);glVertex3fv(a+5);
   }
   glEnd();
  }
  tex(0);glEndList();
 }
 tex(0);glPixelStorei(GL_UNPACK_ALIGNMENT,4);
 return r.p==r.end&&list[164];
 }catch(...){return false;}
}
}
void asset(int id,V p,double w,double d,double h,double yaw=0,double pitch=0){
 glPushMatrix();move(p);rot(yaw,0,0,1);rot(pitch,1,0,0);glScaled(w,d,h);
 glCallList(Relic::list[id]);glPopMatrix();
}
void sprite(int id,V p,V x,V y,double u,double v0,double w,double h,double gain){
 tex(Relic::surface[id]);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);glDepthMask(0);
 glBegin(GL_QUADS);col({gain,gain,gain});
 uv(p-x+y,u,v0);uv(p+x+y,u+w,v0);uv(p+x-y,u+w,v0+h);uv(p-x-y,u,v0+h);
 glEnd();glDepthMask(1);glDisable(GL_BLEND);tex(0);
}
void displayRelic(int id,double angle,V size){
 glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
 glMatrixMode(GL_PROJECTION);glLoadIdentity();glOrtho(-.85,.85,.85,-.85,.1,8);
 glMatrixMode(GL_MODELVIEW);glLoadIdentity();gluLookAt(0,-3,1,0,0,0,0,0,1);
 glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
 asset(id,{},size.x,size.y,size.z,angle);glDisable(GL_BLEND);
}

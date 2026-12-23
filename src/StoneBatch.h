// Bake opaque, unlit scenery into one triangle stream per material, once.
// Keep data in GPU buffers, with a client-array fallback.
namespace Bake {
struct Vertex { float u,v,r,g,b,x,y,z; };
struct Mesh {
 vector<Vertex> streams[11];
 int material=0;bool ready=false;
 void point(V p,V c,double u,double v){
  streams[material].push_back({float(u),float(v),float(c.x),float(c.y),float(c.z),float(p.x),float(p.y),float(p.z)});
 }
 void panel(V a,V b,V c,V d,double u,double t,V color){
  point(a,color*.8,0,0);point(b,color*.8,u,0);point(c,color,u,t);
  point(a,color*.8,0,0);point(c,color,u,t);point(d,color,0,t);
 }
 void shaft(V a,V b,double r,double s,V c,int n){
  V axis=b-a;double h=axis.len();if(h<1e-7)return;
  V w=axis.unit(),u=cross({0,0,1},w);
  if(u.len()<1.e-6)u={1,0,0};else u=u.unit();
  V v=cross(w,u);
  double m=clamp(h/(max(.001,r)*5),.06,2.5);
  for(int i=0;i<n;i++){
   double l=double(i)/n,k=double(i+1)/n;
   V p=u*cos(2*pi*l)+v*sin(2*pi*l),q=u*cos(2*pi*k)+v*sin(2*pi*k);
   point(a+p*r,c,l,0);point(a+q*r,c,k,0);point(b+q*s,c,k,m);
   point(a+p*r,c,l,0);point(b+q*s,c,k,m);point(b+p*s,c,l,m);
   point(b,c,.5,.5*m);point(b+p*s,c,.5+.5*cos(2*pi*l),(.5+.5*sin(2*pi*l))*m);
   point(b+q*s,c,.5+.5*cos(2*pi*k),(.5+.5*sin(2*pi*k))*m);
  }
 }
 void sphere(V a,V size,V c,int n){
  for(int i=0;i<n;i++)for(int j=0;j<n/2;j++)for(int k:{0,1,2,0,2,3}){
   double u=(i+(k==1||k==2))/double(n),v=(j+(k>=2))/double(n/2);
   double s=sin(v*pi);
   point(a+V{size.x*s*sin(2*pi*u),size.y*s*cos(2*pi*u),-size.z*cos(v*pi)},c,u,v);
  }
 }
 struct Batch { GLuint id=0; int count=0; };
 Batch buffers[11];
 void emit(){
  using Bind=void(APIENTRY*)(GLenum,GLuint);
  using Gen=void(APIENTRY*)(GLsizei,GLuint*);
  using Upload=void(APIENTRY*)(GLenum,ptrdiff_t,const void*,GLenum);
  static auto bind=(Bind)wglGetProcAddress("glBindBuffer");
  static auto gen=(Gen)wglGetProcAddress("glGenBuffers");
  static auto upload=(Upload)wglGetProcAddress("glBufferData");
  bool gpu=bind&&gen&&upload;
  glEnableClientState(GL_VERTEX_ARRAY);glEnableClientState(GL_COLOR_ARRAY);glEnableClientState(GL_TEXTURE_COORD_ARRAY);
  for(int i=0;i<11;i++)if(!streams[i].empty()||buffers[i].count){
   if(i){glEnable(GL_TEXTURE_2D);glBindTexture(GL_TEXTURE_2D,i);}else glDisable(GL_TEXTURE_2D);
   auto &b=buffers[i];
   if(!b.count){
    b.count=streams[i].size();
    if(gpu){
     gen(1,&b.id);bind(0x8892,b.id);
     upload(0x8892,b.count*sizeof(Vertex),streams[i].data(),0x88E4);
     vector<Vertex>().swap(streams[i]);
    }
   }
   if(gpu)bind(0x8892,b.id);
   uintptr_t addr=gpu?0:reinterpret_cast<uintptr_t>(streams[i].data());
   glTexCoordPointer(2,GL_FLOAT,sizeof(Vertex),(void*)addr);
   glColorPointer(3,GL_FLOAT,sizeof(Vertex),(void*)(addr+offsetof(Vertex,r)));
   glVertexPointer(3,GL_FLOAT,sizeof(Vertex),(void*)(addr+offsetof(Vertex,x)));
   glDrawArrays(GL_TRIANGLES,0,b.count);
  }
  if(gpu)bind(0x8892,0);
  glDisableClientState(GL_TEXTURE_COORD_ARRAY);glDisableClientState(GL_COLOR_ARRAY);glDisableClientState(GL_VERTEX_ARRAY);
 }
};
Mesh *current=nullptr;
template<class F> void cached(Mesh &scene,F build){
 if(!scene.ready){current=&scene;build();current=nullptr;scene.ready=true;}
 scene.emit();
}
}

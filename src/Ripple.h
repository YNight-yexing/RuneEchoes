// Fixed spatial phases. Evaluate only the three time harmonics each frame.
struct Ripple {
 float a,b,c,d,e,f,shine;
 struct Point {float r,g,b,alpha,x,y,z;} p;
};
struct Pool {
 vector<Ripple> grid;
 vector<GLuint> indices;
 void build(double l,double t,double r,double b,double alpha){
  int nx=int(ceil((r-l)/.067)),ny=int(ceil((b-t)/.067));
  for(int i=0;i<=nx;i++)for(int j=0;j<=ny;j++){
   float x=float(min(r,l+i*.067)),y=float(min(b,t+j*.067));
   float a=11*x+9*y,c=18*y,e=27*x-30*y;
   grid.push_back({sin(a),cos(a),.62f*cos(c),.62f*sin(c),.31f*sin(e),.31f*cos(e),
    float(.19*pow(cos(4*x+.2*sin(8*y)),14)),{0,0,0,float(alpha),x,y,0}});
   GLuint k=i*(ny+1)+j;
   if(i<nx&&j<ny)indices.insert(indices.end(),{k,k+ny+1,k+1,k+1,k+ny+1,k+ny+2});
  }
 }
 void draw(double z){
  float c=cos(now*1.5),s=sin(now*1.5),u=cos(now*2),v=sin(now*2),w=cos(now),q=sin(now);
  for(auto &h:grid){
   float m=h.a*c+h.b*s+h.c*u+h.d*v+h.e*w+h.f*q;
   float a=max(0.f,.54f*m);a=a*a*a;
   float k=.53f+.11f*m+.39f*a*a+h.shine;
   h.p.r=.035f*k;h.p.g=.52f*k;h.p.b=.65f*k;h.p.z=float(z)+.007f*m;
  }
  glColorPointer(4,GL_FLOAT,sizeof(Ripple),&grid[0].p.r);
  glVertexPointer(3,GL_FLOAT,sizeof(Ripple),&grid[0].p.x);
  glDrawElements(GL_TRIANGLES,indices.size(),GL_UNSIGNED_INT,indices.data());
 }
};
void pools(double t,double west,double east){
 static Pool p[6];
 if(p[0].grid.empty()){
  p[0].build(.7,.18,10.95,16.,1);
  p[1].build(2,4.94,5,6,.88);
  p[2].build(5.65,2,7.35,4.6,.88);
  p[3].build(9,6,10,8,.72);
  p[4].build(2.6,6,9,7,.72);
  p[5].build(2.6,4,3.6,6,.72);
 }
 tex(0);glEnableClientState(GL_COLOR_ARRAY);glEnableClientState(GL_VERTEX_ARRAY);
 p[0].draw(-.72);
 glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
 p[1].draw(west-.104);p[2].draw(east-.104);
 if(t<.93)for(int i=3;i<6;i++)p[i].draw(-.016-t*.42);
 glDisable(GL_BLEND);glDisableClientState(GL_COLOR_ARRAY);glDisableClientState(GL_VERTEX_ARRAY);
}

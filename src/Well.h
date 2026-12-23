// Sunken Bell | +Y south, Z up. Static architecture compiled once.
const V stone{.63,.72,.82},brass{.88,.59,.26},sea{.05,.64,.7};
void face(V a,V b,V c,V d,double u,double t,V color){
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
void wallRun(V a,V b,double h){
 V u=(b-a).unit(),v=cross(Z,u);
 double len=(b-a).len();
 tex(10);face(a-v*.02,b-v*.02,b-v*.02+Z*h,a-v*.02+Z*h,len,h,stone*.44);
 for(double z=0;z<h;){
  double m=.135+rnd()*.11;
  for(double x=0;x<len;){
   double w=min(len-x,.27+rnd()*.37),off=.01+rnd()*.035;
   V p=a+u*x+Z*z+v*off,q=p+u*w,k=Z*m;
   V tint=stone*(.53+.31*rnd()+.26*z/h);
   double u0=sin(x*1.44)*sin(x*1.44)+pow(z-2.1,2);
   tint=tint+fire*(.34/(.5+u0*1.8));
   tex(7);face(p,q,q+k,p+k,1,1,tint);
   tex(10);face(p-v*.07,p,p+k,p+k-v*.07,.25,1,tint*.72);
   face(q-v*.07,q,q+k,q+k-v*.07,.25,1,tint*.72);
   face(p+k,q+k,q+k-v*.07,p+k-v*.07,1,.3,tint);
   face(p,q,q-v*.07,p-v*.07,1,.3,tint*.5);
   x+=w+.004;
  }
  z+=m+.004;
 }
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
void rail(V a,V b){
 tex(4);int m=max(1,int((a-b).len()/.38));
 for(int i=0;i<=m;i++){
  V p=a+(b-a)*(double(i)/m);
  rod(p,p+Z*.116,.017,.011,brass);ball(p+Z*.116,{.018,.018,.018},gold);
 }
 for(double k:{.05,.115})rod(a+Z*k,b+Z*k,.008,.008,brass);
}
void spanDeck(double*d,double dz){
 double l=d[0],t=d[1],r=d[2],b=d[3],n=d[4]+dz,s=d[5]+dz;
 slab(l,t,r,b,n-.008,s-.008,.137,stone*.49);
 int nx=ceil((r-l)/.52),ny=ceil((b-t)/.29);
 for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){
  double y=t+(b-t)*j/ny,h=(b-t)/ny,x=l+(r-l)*i/nx,w=(r-l)/nx;
  double z=n+(s-n)*j/ny,z2=n+(s-n)*(j+1)/ny;
  V c=stone*(1.02+.13*sin(19*i+27*j));
  for(V a:vector<V>{{2,8,0},{8.83,8,0},{5.16,3.03,.34},{1.12,2.36,.34},{1.12,5.83,1.54},{7.37,5.86,1.54},{5.23,1.63,1.54},{7.77,1.63,1.54},{4.3,6.23,-.38},{5.93,6.23,-.38},{7.63,6.23,-.38}}){
   double dist=(a-V{x+w*.5,y+h*.5,z}).len(); c=c+fire*(.56/(.45+dist*dist*3));
  }
  slab(x+.0015,y+.0015,x+w-.0015,y+h-.0015,z,z2,.01,c);
 }
 V a{l,t,n+.003},q{r,t,n+.003},c{r,b,s+.003},p{l,b,s+.003};
 tex(4);
 if(d[6]==1){rail(a,q);rail(p,c);}
 else if(d[6]==2){rail(a,p);rail(q,c);}
 else return;
 V u=d[6]==1?q-a:p-a,v=d[6]==1?p-a:q-a;
 for(double k:{.06,.94})rod(a+v*k,a+v*k+u,.011,.011,brass*1.5);
 for(int j=0;j<10;j++){
  V e=a+u*((j+.5)/10.);
  for(double k:{.26,.74})rod(e+v*k,e+v*.5+u*.04,.006,.006,brass);
 }
}
void wheel(V p,double t,bool active){
 tex(5);rod(p,p+Z*.19,.14,.085,stone,24);
 tex(4);rod(p+Z*.19,p+Z*.31,.055,.034,brass);
 glPushMatrix();move(p+Z*.31);rot(t*240,0,1,0);
 tex(0);ring({},.169,.014,brass,56);ring({},.133,.006,gold);
 for(int j=0;j<8;j++){
  V d{cos(j*pi/4),0,sin(j*pi/4)};
  tex(4);rod(d*.035,d*.205,.012,.009,brass);
  ball(d*.205,{.016,.016,.016},gold);
 }
 rod({0,-.038,0},{0,.038,0},.055,.055,brass,24);tex(0);
 for(double k:{-.043,.043})ball({0,k,0},{.032,.014,.032},active?ice:fire);
 glPopMatrix();
 tex(0);aura(p+Z*.31,.26,(active?ice:fire)*.53);
}
V chimes[]={{5.8,10.17,.25},{4.75,10.17,.25},{3.46,10.33,.18},{3.46,9.31,.18},{4.53,9.18,.18},{5.43,9.18,.18}};
void architecture(double*f){
 gen.seed(83);
 wallRun({.64,.1,-.9},{11,.1,-.9},5.3);
 wallRun({11,.1,-.9},{11,16.1,-.9},4.65);
 wallRun({11,16.1,-.9},{.64,16.1,-.9},4.2);
 wallRun({.64,16.1,-.9},{.64,.1,-.9},5);
 for(int i=0;i<17;i++)if(!f[102+7*i])spanDeck(f+96+i*7,0);
 for(double x:{2.16,8.45}){
  column({x,.24,-.82},4.65,.094);
  for(int i=0;i<13;i++){
   V a{x+.08*cos(i*2.4),.24+.08*sin(i*2.4),3.8};
   tex(5);rod(a,a+Z*(.15+.8*rnd()),.055,.006,stone);
  }
 }
 for(double x:{.88,10.75})for(double y:{.58,3.8,7.45,10.56}){
  column({x,y,-.84},4.46,.19);
  V out{x>5?1.:-1.,0,0};
  tex(0);
  for(int j=0;j<9;j++){
   V a=V{x,y,3.6}-out*.215+V{0,.032*(j-4),0};
   int n=12+int(rnd()*45);
   for(int k=0;k<n;k++){
    V b=a+V{0,.004*sin(k*.42),-.024};
    rod(a,b,.004,.003,{.089,.081,.048},4);leaves(b,{0,1,0},out);a=b;
   }
  }
 }
 for(double x:{5.25,7.22})column({x,5.44,-.83},2.225,.22);
 for(double x:{5.32,7.8})column({x,1,-.83},2.225,.22);
 // Masonry flanking the sunken service gallery. Leave its bend open.
 slab(3.6,4,3.79,5,.31,.31,1.2,stone);
 slab(2.06,4,2.6,5,.31,.31,1.2,stone);
 slab(2.06,6,2.6,7,.18,.18,1.1,stone);
 slab(2.6,7,9,7.98,.05,.05,.94,stone);
 slab(10,6,10.9,8,0,0,.95,stone);
 slab(3.6,5.98,10,6,.2,.2,1.1,stone);
 slab(4.21,6,7.74,7,.34,.34,.14,stone);
 for(double x:{4.3,5.93,7.63}){
  for(double y:{6.056,6.938})column({x,y,-.39},.59,.045);
  lantern({x,6.21,-.048},{0,-1,0});
 }
 rail({1,3.15,.34},{1,5,1.54});rail({1.8,3.15,.34},{1.8,5,1.54});
 rail({4.5,12,0},{4.5,15.7,2.12});rail({7.5,12,0},{7.5,15.7,2.12});
 rail({4.4,3.2,.34},{5.3,3.2,.34});rail({5.3,3.2,.34},{5.3,.35,.34});
 column({3.1,2.7,-.84},1.03,.26);
 column({4.88,.79,-.84},1.03,.2);
 column({1.32,2.72,-.84},1.03,.2);
 tex(4);rod({3.1,2.7,.186},{3.1,2.7,.2},.57,.57,brass,48);
 for(int i=0;i<64;i++){
  double a=i*pi/32;
  V p{3.1+1.25*cos(a),2.7+1.25*sin(a),.06};
  V q{3.1+1.25*cos(a+pi/32),2.7+1.25*sin(a+pi/32),.06};
  rod(p,q,.019,.019,brass);
  if(i%8==0)rod(p,p-Z*.88,.057,.092,gold);
 }
 // Raised cisterns, open channels below the west trough
 slab(2,4.94,5,6,.32,.32,.04,stone);
 for(double y:{4.90,6.01})slab(2,y,5,y+.035,1.43,1.43,1.16,stone);
 for(double x:{5.61,7.35})slab(x,2,x+.04,4.6,1.43,1.43,2.26,stone);
 slab(5.65,2,7.35,4.6,.25,.25,1.1,stone);
 for(double x:{5.65,7.25})for(double y:{2.15,4.41})column({x,y,-.8},2.23,.075);
 
 rail({1,6,1.54},{2,6,1.54});rail({5,6,1.54},{7.5,6,1.54});
 rail({7.5,4.6,1.54},{7.5,6,1.54});
 rail({2,8,0},{8.95,8,0});rail({9,8,0},{9,7,-.38});rail({10,8,0},{10,7,-.38});
 for(double x:{2.,9.}){
  column({x,10,0},1.36,.15);
  column({x,11.9,0},1.36,.15);
 }
 rail({2,10,0},{2,12,0});rail({9,10,0},{9,12,0});
 rail({2,12,0},{4.5,12,0});rail({7.5,12,0},{9,12,0});
 rail({2,8,0},{2,10,0});rail({10,8,0},{10,10,0});
 for(double x:{4.,8.8})column({x,10,0},.84,.12);
 tex(4);
 for(double x=4.12;x<8.78;x+=.137)rod({x,10,0},{x,10,.61},.012,.006,gold);
 for(double z:{.06,.51})rod({4,10,z},{8.8,10,z},.02,.02,brass);
 // The great bronze bell and its suspended clapper.
 for(double x:{5.71,6.29})column({x,9.56,0},.87,.066);
 tex(4);rod({5.57,9.56,.87},{6.43,9.56,.87},.042,.042,brass);
 V p{6,9.56,.18};
 rod(p+Z*.42,p+Z*.69,.023,.023,brass);
 rod(p-Z*.09,p+Z*.12,.025,.021,brass);ball(p-Z*.07,{.05,.05,.05},gold);
 for(int j=0;j<16;j++){
  double r=.13+.11*exp(-.49*j),s=.13+.11*exp(-.49*(j+1));
  tex(5);rod(p+Z*(j*.027),p+Z*((j+1)*.027),r,s,brass,42);
  if(j%5==0){tex(4);rod(p+Z*(j*.027),p+Z*(j*.027+.013),r+.01,r+.01,brass*1.45,42);}
 }
 rod(p+Z*.432,p+Z*.49,.13,.054,brass,32);
 rod({6,9.56,.016},{6,8.48,.016},.015,.015,brass);
 for(V a:chimes){
  tex(4);rod(a-Z*a.z,a,.025,.014,gold);
  rod(a-Z*.015,a+Z*.012,.092,.084,brass,20);
 }
 for(V a:vector<V>{{2,8,0},{8.83,8,0},{5.16,3.03,.34},{1.12,2.36,.34},{1.12,5.83,1.54},{7.37,5.86,1.54},{5.23,1.63,1.54},{7.77,1.63,1.54}}){
  column(a,.63,.079);lantern(a+Z*.44+V{0,.194,0},{0,-1,0});
 }
 for(V a:vector<V>{{2.13,4.96,0},{4.88,4.96,0},{6.13,4.49,0},{6.87,2.11,0}}){
  tex(4);rod(a-Z*.8,a+Z*1.87,.03,.03,brass);
  for(double z=.04;z<1.87;z+=.15)rod(a+Z*z,a+Z*(z+.018),.045,.045,brass*1.55);
 }
}
void waterSurface(double l,double t,double r,double b,double z,double alpha){
 tex(0);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
 for(double x=l;x<r;x+=.067){
  glBegin(GL_TRIANGLE_STRIP);
  for(double y=t;y<b+.067;y+=.067)for(double u:{x,min(r,x+.067)}){
   double w=min(y,b),m=sin(u*11+w*9+now*1.5)+.62*cos(18*w-2*now)+.31*sin(27*u-w*30+now);
   double k=.53+.11*m+.39*pow(max(0.,m*.54),6)+.19*pow(cos(4*u+sin(w*8)*.2),14);
   glColor4d(.035*k,.52*k,.65*k,alpha);
   v({u,w,z+.007*m});
  }glEnd();
 }glDisable(GL_BLEND);
}
void wellScene(double*f){
 glFogf(GL_FOG_DENSITY,.064);
 static GLuint ruins=0;
 if(!ruins){ruins=glGenLists(1);glNewList(ruins,GL_COMPILE);architecture(f);glEndList();}
 glCallList(ruins);
 tex(0);
 for(V a:vector<V>{{2,8,0},{8.83,8,0},{5.16,3.03,.34},{1.12,2.36,.34},{1.12,5.83,1.54},{7.37,5.86,1.54},{5.23,1.63,1.54},{7.77,1.63,1.54}}){
   aura(a+V{0,.194,.44},.52,fire*.93);
 }
 double t=f[91];t=t*t*(3-2*t);
 double west=.49+t*1.05,east=1.54-t*1.05;
 spanDeck(f+96+8*7,west-1.54);spanDeck(f+96+10*7,east-1.54);
 double u=f[88];u=u*u*(3-2*u);
 glPushMatrix();glTranslated(3.1,2.7,0);rot(90*u,0,0,1);glScaled(1,1-.16*pow(sin(pi*u),.5),1);glTranslated(-3.1,-2.7,0);
 double bridge[]={2.65,1.4,3.55,4,.34,.34,2};spanDeck(bridge,0);glPopMatrix();
 wheel({3.83,.81,.34},u,true);
 wheel({6,8.48,0},t,f[93]);wheel({5.55,4.97,1.54},t,true);
 glPushMatrix();glTranslated(6.5,.97,1.54);glScaled(1.83,1.83,1.83);gateway(true);glPopMatrix();
 waterSurface(.7,.18,10.95,16.,-.72,1);
 waterSurface(2,4.94,5,6,west-.104,.88);
 waterSurface(5.65,2,7.35,4.6,east-.104,.88);
 if(t<.93){
  waterSurface(9,6,10,8,-.016-t*.42,.72);
  waterSurface(2.6,6,9,7,-.016-t*.42,.72);
  waterSurface(2.6,4,3.6,6,-.016-t*.42,.72);
 }
 for(int i=0;i<6;i++){
  V p=chimes[i]+Z*.02;
  double s=f[95]?max(0.,1-abs(f[92]-.23*i)*1.4):0;
  tex(0);ball(p,{.048,.048,.014},ice*(.19+s*1.8));
  if(s>0)aura(p,.29,ice*s);
 }
 tex(0);
 if(f[95])aura({6,9.56,.42},.64,fire*max(0.,1-abs(f[92]-1.47)));
 for(double x:{4.3,5.93,7.63})aura({x,6.23,-.048},.32,fire*.96);
 for(int i=0;i<45;i++){
  double t=fmod(i*.727+now*.55,1.);
  V p{7.42+.025*sin(i*4.),6.03,1.42-1.21*t*t};
  rod(p,p+Z*.023,.0025,.001,ice*.8,4);
 }
 if(f[92]<1.4){
  glPushMatrix();glTranslated(camX,camY,f[90]+.036);rot(90,1,0,0);
  ring({},.08+f[92]*1.57,.006,ice*(1-f[92]/1.4),72);glPopMatrix();
 }
}





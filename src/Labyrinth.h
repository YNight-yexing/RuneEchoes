// Local +Y points back towards the entry. Room order, heights and controls
// come from the same state snapshot used by the collision solver.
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
void mirrorNode(double x,int k,bool first){
 V p{x,.42,.317};
 tex(5);rod({x,.42,0},p,.126,.057,stone,24);
 
 // Four detents on a directional prism, lit face indicates the outgoing ray.
 double angle=(first?0:-pi/2)+k*pi/2;
 V dir{cos(angle),sin(angle),0};
 tex(5);ball(p,{.134,.134,.134},stone,24);
 glPushMatrix();move(p);rot(angle*180/pi+90,0,0,1);tex(0);
 ring({0,-.082,0},.117,.014,brass);ring({0,-.102,0},.093,.004,fire);glPopMatrix();
 tex(0);rod(p+dir*.103,p+dir*.126,.083,.081,ice,20);
 lightRay(p+Z*.116,p+Z*.116+dir*.18,gold*1.7);
 rod(p+Z*.116+dir*.12,p+Z*.116+dir*.22,.038,0,ice);
}
void echoDoor(double raised){
 glPushMatrix();glTranslated(0,4,1.04*raised);
 static GLuint stoneDoor=0;
 if(!stoneDoor){
  stoneDoor=glGenLists(1);glNewList(stoneDoor,GL_COMPILE);
  for(int j=-2;j<=2;j++)slab(.2*j-.099,-.105,.2*j+.099,.105,.98,.98,.99,stone,5);
  for(int k:{1,-1}){
   tex(4);for(double z:{.04,.67,.91})rod({-.5,k*.107,z},{.5,k*.107,z},.021,.021,gold);
   glyph({0,k*.122,.36},.185,brass);glyph({0,k*.125,.36},.112,ice);
  }
  glEndList();
 }
 glCallList(stoneDoor);tex(0);
 for(int k:{1,-1})aura({0,k*.139,.36},.25,ice*(.43+.2*sin(now*2)));
 glPopMatrix();
}
void drawChamber(const double *s,double shortcut){
 V o=center(int(s[0]));if(hypot(o.x-camX,o.y-camY)>8.2)return;
 glPushMatrix();move(o);rot(90*s[1],0,0,1);
 if(shortcut>=0)echoDoor(shortcut);
 int kind=int(s[2]),a=int(s[3]),echo=int(s[5]),phase=int(s[8]);
 double t=s[4],lit=s[9],age=s[10];t=t*t*(3-2*t);
 static GLuint trim[2]={};
 int solved=s[11]>0;
 glPushMatrix();glTranslated(kind==2?-2:0,-2.56,0);
 if(!trim[solved]){trim[solved]=glGenLists(1);glNewList(trim[solved],GL_COMPILE);doorTrim(0,0,solved?ice:brass*1.55);glEndList();}
 glCallList(trim[solved]);glPopMatrix();
 // Light individual shorelines and break up the submerged passages.
 if(kind!=5){
  tex(0);
  for(int j=0;j<24;j++){
   double y=kind==2?-2.46+fmod(j*.215+now*.06,4.92):-1.46+fmod(j*.041+now*.06,.92);
   double x=1.86*sin(19*j+.2*now);
   for(int k=0;k<=(kind==0);k++){
    V p{x,y+2*k,-.489};rod(p,p+V{.13,.002,.001},.003,.0004,sea*.65,4);
   }
  }
 }
 if(kind==0||kind==1||kind==6){
  for(int i:{1,-1}){
   double h=kind==0?0:(i>0?t:1-t)-1;
   bool found=kind==1||(echo&(i>0?1:2));
   double z=h*.38-(found?0:.32);
   if(kind!=0){
    glPushMatrix();glTranslated(0,i,h*.38-.076);tex(0);
    glBegin(GL_QUAD_STRIP);
    for(int j=0;j<=64;j++)for(int b:{-1,1}){
     double m=sin(j*.67+now*1.7+b)*.5+.5;
     col(V{.027,.226,.264}*(.72+.4*m));v({-2.5+5.*j/64,.496*b,.009*m});
    }glEnd();glPopMatrix();
   }
   for(int j=-2;j<=2;j++){
    bool path=j==a*i;
    if(path||kind!=1)paving(j,i,path?z:-.39,path&&found?ice:gold*.42);
   }
   if(kind!=0){
    V p{(i>0?-1.7:1.72)*a,i>0?2.:0.,0};wheel(p,t,true);
    tex(4);rod(p,p+V{0,-.48,0},.025,.025,gold);
   }
  }
  if(age<1.3){glPushMatrix();glTranslated(0,0,.026);rot(90,1,0,0);tex(0);ring({},age*2,.009,ice*(1-age/1.3));glPopMatrix();}
 }else if(kind==2){
  wheel({.77,-2,0},t,true);
  glPushMatrix();rot(90*t,0,0,1);glScaled(1,1-.14*sin(pi*t),1);
  static Bake::Mesh bridge;
  Bake::cached(bridge,[]{double d[]={-.5,-1.5,.5,1.5,0,0,2};spanDeck(d,0);});
  glPopMatrix();
  tex(4);rod({0,0,-.6},{0,0,-.14},.31,.26,brass,32);
  glPushMatrix();glTranslated(0,0,-.21);rot(90,1,0,0);tex(0);ring({},1.39,.026,brass,68);glPopMatrix();
 }else if(kind==3){
  int l=int(s[6]),r=int(s[7]);V p{-1.5,.42,.317},q{1.5,.42,.317},target{1.5,-2.33,.317};
  lightRay(p+Z*2.45,p,fire);mirrorNode(-1.5,l,true);mirrorNode(1.5,r,false);
  V end=l==0?q:p+axis(l)*(l==2?.88:l==1?1.97:2.77);
  lightRay(p,end,fire);aura(p,.24,fire*.48);
  if(l==0){lightRay(q,r==0?target:q+axis(r-1)*(r==1?.88:r==2?1.97:2.98),ice);aura(q,.24,ice*.48);}
  glyph(target,.223,lit>0?ice:brass);aura(target,.24,lit>0?ice*.73:fire*.31);
  if(lit>0)paving(0,-1,-.46*(1-lit),ice);
 }else if(kind==4){
  for(int i:{-1,1}){
   V p{1.66*i,1,.022};bool on=phase==(i<0?1:2);
   glPushMatrix();move(p);rot(90,1,0,0);glyph({},.31,on||lit>0?ice:brass*1.52);glPopMatrix();
   tex(0);
   for(int j=0;j<12;j++){
    double angle=2*pi*j/12+now*.5;
    V d{cos(angle),sin(angle),0};
    V point=p+d*.285;rod(point,point+Z*(.041+.027*sin(j+now*2)),.013,.002,on?ice:fire,6);
   }
   if(!on)aura(p+Z*.07,.22,fire*.5);
   if(on){
    // A hooded afterimage anchored to the seal, trailing into the floor.
    tex(0);
    for(int j=0;j<28;j++){
     double a=2*pi*j/28,b=2*pi*(j+1)/28;
     glBegin(GL_QUAD_STRIP);
     for(int m=0;m<6;m++)for(double t:{a,b}){
      double width[]={.122,.096,.077,.063,.056,.038};
      double height[]={0,.043,.155,.21,.25,.262};
      double w=width[m]+.005*sin(t*6+now*1.4);
      col(ice*((.58+.25*cos(t*6))*(m?1:.28)));
      v(p+V{cos(t)*w,sin(t)*w*.7,height[m]});
     }
     glEnd();
    }
    ball(p+Z*.298,{.046,.046,.062},sea*.71,20);
    ball(p+Z*.29+V{-i*.022,0,0},{.036,.036,.044},dark,20);
    for(double d:{-1.,1.}){
     V shoulder=p+V{0,d*.058,.233},elbow=p+V{0,d*.092,.167},hand=p+V{-i*.077,d*.041,.14};
     rod(shoulder,elbow,.032,.021,sea);rod(elbow,hand,.021,.016,ice*.72);
     ball(hand,{.014,.014,.021},ice);
     ball(p+Z*.29+V{-i*.057,d*.011,.01},{.004,.004,.004},ice);
    }
    aura(p+Z*.22,.285,ice*.34);
   }
   for(int j=0;j<7;j++){double k=j/7.;tex(0);V q=p*(1-k)+V{0,-.45,.01}*k;
    ball(q,{.022,.022,.009},on||lit>0?ice:gold);}
  }
  if(lit>0)paving(0,-1,-.46*(1-lit),ice);
 }else{
  slab(2*a-.5,-.5,2*a+.5,1.5,.72,0,.105,stone*1.3);
  slab(-2.5,-1.5,2.5,-.5,.72,.72,.108,stone*1.32);
  tex(4);for(int i=-11;i<=11;i++){
   V p{i*.207,-.506,.664};rod(p-Z*.04,p+Z*.04,.011,.011,brass);
  }
  tex(0);for(int i=0;i<5;i++){
   V p{2.*a,1.36-i*.36,.068+i*.1296};
   for(int k:{-1,1})rod(p,p+V{k*.12,.09,-.0324},.009,.009,brass);
  }
  for(int i:{-1,1}){
   column({2.27*i,-1,0},.61,.109);
   tex(4);rod({2*a+.43*i,-.5,.735},{2*a+.43*i,1.5,.015},.011,.011,brass);
  }
  glyph({0,-1.6,.925},.121,gold*1.52);glyph({0,-2.36,.925},.255,ice);
  glPushMatrix();glTranslated(0,-1,.73);rot(90,1,0,0);glyph({},.25,brass*1.6);glPopMatrix();
  tex(4);for(int j=-4;j<=4;j++)rod({j*.1,-2.43,.86*lit},{j*.1,-2.43,.84+.86*lit},.021,.013,brass);
 }
 glPopMatrix();tex(0);
}



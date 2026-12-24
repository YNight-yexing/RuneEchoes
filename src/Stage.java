import java.nio.*;
import static java.lang.Math.*;
class Stage extends Bridge {
 ByteBuffer buf; int total;
 record P(double x,double y,double z){
  P add(double a,double b,double c){return new P(x+a,y+b,z+c);}
  P up(double c){return add(0,0,c);}
  P go(double r,double t){return add(r*cos(t),r*sin(t),0);}
 }
 P at(int k){return new P(cx(k),cy(k),0);}
 void put(int id,P p,double w,double d,double h,double t){pose(id,p,w,d,h,t,0,0);}
 void pose(int id,P p,double w,double d,double h,double t,double pitch0,double roll){
  total++;buf.putInt(id);
  for(double a:new double[]{p.x,p.y,p.z,w,d,h,t,pitch0,roll})buf.putFloat((float)a);
 }
 void buildMaze(){
  int[] dirs={-n,1,n,-1};
  java.util.Random rand=new java.util.Random(seed);
  for(int i=0;i<wall.length;i++){
   if(solid(i)){put(1002,at(i).up(.605),.997,.997,1.355,0);continue;}
   P p=at(i);
   if(!contains(weave.bridge,i))put(4+100*rand.nextInt(3),p.up(-.026-rand.nextDouble()*.0015),1.002,1.002,.052,rand.nextInt(4)*PI/2);
   else put(6,p.up(-.32),1,1,.48,0);
   for(int k=0;k<4;k++){
    if(!solid(i+dirs[k]))continue;
    double t=k*PI/2;P q=p.go(.5,t-PI/2);
    
    put(1+100*rand.nextInt(3),q.go(.047,t-PI/2).up(.646),1.009,.174,1.31,t);
    put(3,q.go(.05,t-PI/2).up(1.3),1.006,.217,.053,t);
    put(2,q.up(.031),1.003,.119,.072,t);
    int r=rand.nextInt(15);
    if(r<2||i==start&&k==0)put(10,q.go(.128,t+PI/2).up(.4),.128,.196,.292,t);
    else if(r<6)put(8,q.go(.045,t+PI/2).up(1.054),.18,.048,.49,t);
    else if(r<10)put(r==6?5:7,q.go(.098,t+PI/2).up(.019),.21,.091,.048,t);
   }
  }
  for(int j=0;j<4;j++)put(41,at(weave.mid).go(2,(j-1)*PI/2).up(.57),1.02,.171,1.14,j*PI/2);
 }
 boolean contains(int[] l,int i){for(int v:l)if(i==v)return true;return false;}
 boolean solid(int i){return wall[i]!=0&&!contains(weave.gate,i)&&!contains(weave.bridge,i);}
 P optic(int i){P p=at(i);return p.up(.34-.25*max(0,min(1,(.53-hypot(p.x-x,p.y-y))/.32)));}
 void beam(P a,P b,int id){
  double dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z;
  pose(-id,new P((a.x+b.x)/2,(a.y+b.y)/2,(a.z+b.z)/2),hypot(hypot(dx,dy),dz),.013,.013,atan2(dy,dx),atan2(dz,hypot(dx,dy)),0);
 }
 void scene(ByteBuffer data,boolean reset,boolean world){
  buf=data;total=0;
  double[] a=new double[1410];if(world)weave.state(a);
  double eye=.205+a[90]+(bob?.003*bounce*sin(phase):0);
  data.putInt(reset?1:0);
  for(double v:library>=0?new double[]{0,0,0,0,0}:new double[]{x,y,eye,yaw,pitch})data.putFloat((float)v);
  int pos=data.position();data.putInt(0);
  if(library>=0){double[] e=entries[library];put(-(int)e[0],new P(.8,0,0),.56*e[1],.56*e[2],.56*e[3],turn*PI/180-PI/2);}
  else if(world){
   if(reset)buildMaze();
   P horizon=new P(x,y,0);
   put(-79,horizon.go(13,.74).up(9),2.2,2.2,2.2,0);
   for(int j=0;j<8;j++){
    double a0=j*PI/4;
    put(-80,horizon.go(16,a0).up(-1.4),14,.53,8+sin(a0*3),a0+PI/2);
   }
   P mid=at(weave.mid);
   for(int j=0;j<4;j++)if(((int)a[94]&(1<<j))==0)put(-44,mid.go(2,(j-1)*PI/2).up(.355),.842,.064,.71,j*PI/2);
   if(a[10]>0)put(-89,mid.up(.416),.53,.06,.53,elapsed*.1);
   put(-46,mid.up(.416),.827,.153,.827,0);
   double cut=pow(sin(PI*max(0,min(1,pulse*2))),2),side=.054-.104*cut;
   P hand=new P(x,y,eye).go(.15*cos(pitch)+.024*sin(pitch),yaw).go(side,yaw+PI/2).up(.15*sin(pitch)-.024*cos(pitch)+.017*cut);
   pose(-17,hand,.059,.016,.125,yaw-1.22,pitch*.56-.2,-.26-cut*1.4);
   pose(-18,hand.go(-.009+.07*sin(pitch),yaw).go(-.021+.049*cut,yaw+PI/2).up(-.074*cos(pitch)+.03*cut),.033,.033,.087,yaw,pitch-.22,.67+.44*cut);
   if(spark>0)for(int i=0;i<8;i++){
    double r=.32-spark;
    P ember=new P(sx,sy,.26+.55*r-r*r*1.6+i*.003).go(r*.46,i*2.4);
    beam(ember,ember.go(.024,i*2.4).up(.009),1001);
   }
   if(a[101]>3.1)for(int j=0;j<24;j++){
    P p=at((int)a[102]).up(.022);double r=(4-a[101])*.5;
    beam(p.go(r,j*PI/12),p.go(r,(j+1)*PI/12),1000);
   }
   if(a[79]>=0)put(-74,optic((int)a[79]).up(.184),.196,.07,.43,elapsed*.24);
   for(int j=0;j<guards.length;j++){
    Guard g=guards[j];double hit=max(0,g.stun-1.18)/.32;
    if(g.hits>=2&&hit<=0)continue;
    double dir=atan2(y-g.b,x-g.a),step=sin(elapsed*6+j);
    pose(-28,new P(g.a,g.b,.25+.012*step-(g.hits>=2?.27*(1-hit):0)).go(.08*max(0,g.cool-.9)/.3-.068*sin(PI*g.windup/.38),dir),.316,.172,.472,dir-PI/2,.22*hit-.3*sin(PI*g.windup/.38),.04*step);
   }
   P hub=at((int)a[1400]);double z=a[1407],u=0;
   put(-63,hub.up(z-.23),.38,.38,.36,0);
   for(int j=1;j<=4;j++){
    int index=(int)a[1400+j];P e=at(index);
    double t=atan2(e.y-hub.y,e.x-hub.x);
    if(j==2)u=t;
    for(int l=2;l<round(hypot(e.x-hub.x,e.y-hub.y));l++){
     P q=hub.go(l,t).up(z);
     put(-61,q.up(-.056),1,.743,.116,t);
     for(int s:new int[]{-1,1})put(-62,q.go(.353*s,t+PI/2).up(.061),.986,.046,.144,t);
    }
    if(j<3)for(int sideRail:new int[]{-1,1})put(-60,e.go(.43*sideRail,t+PI/2).up(z/2),.082,.062,z,t);
    if(j<3)put(-59,e.up((a[87]==index?a[88]:0)-.043),.801,.801,.095,0);
    if(a[87]!=index)put(-61,e.up(z-.05),.991,.744,.105,t);
    if(j==3)put(-65,e.up(z+.424),.192,.192,.216,t);
    if(j==4)put(-66,e.up(z-.04),.62,.61,.088,t);
   }
   P sun=at((int)a[1403]),aim=at((int)a[97]).up(2.52),well=at((int)a[1405]).up(1.08);
   double d=atan2(sun.y-hub.y,sun.x-hub.x);
   put(-64,hub.up(z-.05),3.001,.914,.119,u+atan2(sin(d-u),cos(d-u))*a[1406]);
   put(-67,aim,.644,.069,.644,d+PI/2);put(-68,well.up(-.253),.714,.28,.868,d+PI/2);
   if(a[85]>0){beam(sun.up(z+.49),aim,1000);beam(aim,optic((int)a[97]),1000);}
   if(a[86]>0)beam(at((int)a[1404]).up(z+.06),well,1001);
   for(int i=0;i<a[92];i++){
    P p=at((int)a[104+i]),v=at((int)a[109+i]),m=optic((int)a[119+i]);
    pose(-52,p,.485,.029,.485,0,0,PI/2);
    for(int j=0;j<=i;j++)put(-51,p.go(.14,2*PI*j/(i+1)).up(.03),.035,.035,.042,0);
    if(hypot(p.x-x,p.y-y)>.235)put(-53,p.up(.285+.03*sin(elapsed*2+i)),.19,.17,.227,elapsed*.44);
    boolean open=((int)a[95]&(1<<i))!=0;
    v=v.up(-.183*max(0,min(1,(.51-hypot(v.x-x,v.y-y))/.31)));
    put(-54,v.up(.113),.226,.212,.22,PI/2);pose(-55,v.up(.242),.339,.11,.339,0,open?.785:0,0);
    put(-56,at((int)a[114+i]).up(open?-.042:-.456),.988,.988,.092,0);
    double ang=((int)a[96]&(1<<i))!=0?.785:-.785;
    put(-69,m.up(-m.z*.5),.155,.155,m.z,0);
    put(-70,m,.387,.037,.259,ang);put(-71,m,.346,.012,.225,ang);
   }
   for(int j=0;j<2;j++)put(-72-j,optic((int)a[97+j]).up(-.103),.329,.276,.482,0);
   for(int j=1;j<a[129];j++)beam(optic((int)a[129+j]),optic((int)a[130+j]),1000);
   if(a[83]>=0){P end=optic((int)a[83]);beam(end,end.go(.48,(a[84]-1)*PI/2),1000);}
   for(int j=1;j<a[155];j++)beam(at((int)a[155+j]).up(.018),at((int)a[156+j]).up(.018),1001);
   if(a[99]>=0){
    P t=at((int)a[99]);put(-75,t.up((a[89]>0?0:a[90])-.42),.88,.88,.851,0);
    for(int j=1;j<=2;j++)put(-75-j,t.go(j*1.54,a[100]).go(a[154],a[100]+PI/2).up(1.755+j*.233),.58,.056,.58,a[100]-PI/2);
   }
  }
  data.putInt(pos,total);
 }
}








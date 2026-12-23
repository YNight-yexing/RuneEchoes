import static java.lang.Math.*;
import static java.awt.event.KeyEvent.*;
import java.util.*;
class CampaignTest extends Walk {
 Labyrinth.Chamber r;
 boolean capture;
 @Override void ok(boolean test){
  if(!test)throw new AssertionError("seed "+seed+" type "+r.type+" pos "+r.u()+","+r.v()+" z="+maze.z+" turn="+r.turn+" count="+count);
 }
 void local(double a,double b){
  go(cx(r.c)+a*(cx(r.cell(1,0))-cx(r.c))+b*(cx(r.cell(0,1))-cx(r.c)),
     cy(r.c)+a*(cy(r.cell(1,0))-cy(r.c))+b*(cy(r.cell(0,1))-cy(r.c)));
 }
 void to(int dest){
  int[] old=wall;wall=wall.clone();
  for(int j=0;j<wall.length;j++)if(maze.owners[j]>=0)wall[j]=1;
  int[] d=bfs(dest,false);wall=old;
  while(cell()!=dest){
   int c=cell();ok(d[c]>=1);
   for(int k:dir)if(d[c+k]==d[c]-1){go(cx(c+k),cy(c+k));break;}
  }
 }
 void pressF(){tap(VK_F);waitFor(1.35);}
 void look(String name,double angle,double tilt)throws Exception{
  if(capture)shot(name,(r.rot-1)*PI/2+angle,tilt);
 }
 void solveStage()throws Exception{
  int a=r.a;
  look("entry"+r.type,0,-.06);
  switch(r.type){
   case 0 -> {
    fire();waitFor(.8);local(a,2);local(a,0);fire();waitFor(.64);local(-a,0);local(-a,-2);local(0,-2);
   }
   case 1,6 -> {
    local(-1.3*a,2);if(r.type==6)fire();pressF();ok(r.turn==1);
    local(a,2);local(a,0);local(1.29*a,0);if(r.type==6)fire();pressF();ok(r.turn==0);
    local(-a,0);local(-a,-2);local(0,-2);
   }
   case 2 -> {
    local(0,-2);local(.34,-2);pressF();ok(r.turn==1);
    look("rotated",PI,-.15);local(.32,-2.37);local(2,-2.37);local(2,0);local(-2,0);local(-2,-4);local(0,-4);return;
   }
   case 3 -> {
    local(-1.5,1.0);for(int i=0;i<4&&r.left!=0;i++)tap(VK_F);
    local(1.5,1.0);for(int i=0;i<4&&r.right!=0;i++)tap(VK_F);
    waitFor(1);ok(r.unlocked);local(0,1);look("light",0,.08);local(0,-2);
   }
   case 4 -> {
    local(-1.66,1);pressF();local(0,1);look("shade",-1.57,-.05);local(1.66,1);waitFor(1);ok(r.unlocked);local(0,1);local(0,-2);
   }
   case 5 -> {
    local(2*a,2);local(2*a,-1);local(0,-1);yaw=(r.rot-1)*PI/2;pitch=0;
    look("focus",0,0);pressF();ok(r.unlocked);local(2*a,-1);local(2*a,2);local(0,2);local(0,-2);
   }
  }
  local(0,-4);
 }
 void testCampaign()throws Exception{
  shot("menu",0,0);tap(VK_DOWN);tap(VK_DOWN);tap(VK_ENTER);shot("choice",0,0);tap(VK_ENTER);
  if(maze==null||legacy)throw new AssertionError("Main menu");
  for(int level=0;level<3;level++){
   begin(level,DEMO);r=maze.rooms[0];
   waitFor(5);for(Guard h:guards)if(h.hits<2)ok(!safe(h.at));
   to(r.cell(0,3));local(0,2);solveStage();ok(count==1);
   Guard h=guards[0];h.reset();h.hits=0;x=h.a;y=h.b;hp=1;inv=0;
   h.step(.016);ok(cell()==maze.checkpoint&&hp==3&&count==1&&r.passed);
   x=h.a;y=h.b;fire();ok(h.hits==1);pulse=0;yaw=atan2(h.b-y,h.a-x);fire();ok(h.hits==2);
  }
  System.out.println("Menu, patrols, checkpoints, combat passed");
  for(int level=0;level<=2;level++){
   for(int j=0;j<300;j++){
    begin(level,j+DEMO);
    int[] d=bfs(start,false);
    for(int i=0;i<n*n;i++)if(wall[i]==0&&d[i]<0)throw new AssertionError("disconnected "+seed+" cell "+i);
    for(var stage:maze.rooms){
     int choke=stage.cell(0,2);
     // Remove the full first row to detect any outside bypass.
     for(int x=-2;x<=2;x++)wall[stage.cell(x,2)]=1;
     if(bfs(start,false)[sites[3]]>=0)throw new AssertionError("bypass "+seed+" at "+choke);
     for(int x=-2;x<=2;x++)wall[stage.cell(x,2)]=0;
    }
    for(var stage:maze.rooms)if(stage!=maze.rooms[0])wall[stage.cell(0,4)]=0;
    for(var stage:maze.rooms){
     int[] temp=wall.clone();
     for(int i=-2;i<=2;i++)for(int m=-2;m<=2;m++)if(!stage.floating(i,m)||stage.type==5&&m==-2)wall[stage.cell(i,m)]=1;
     if(bfs(start,false)[sites[3]]>=0)throw new AssertionError("unsolved path "+stage.type+" seed "+seed);
     wall=temp;
    }
    if(j>=15)continue;
    begin(level,j+DEMO);
    capture=j==0&&level==2;
    for(Guard h:guards)h.hits=2;
    spawnClock=1.e6;
    int expected=0;
    for(var hall:maze.rooms){
     r=hall;
     if(expected>0&&j%2==0){
      to(r.cell(0,5));waitFor(.55);look("seal",0,.07);fire();waitFor(1);ok(r.secret==1);
     }
     to(r.cell(0,3));local(0,2);
     if(capture)look("court"+r.type,0,-.305);
     if(j==2){tap(VK_R);ok(!r.unlocked);}
     waitFor(3);solveStage();ok(count==++expected);
    }
    if(capture){mapMode=1;shot("route",yaw,0);mapMode=0;}
    local(0,-5);ok(mode==Mode.WIN);
   }
   System.out.println("Level "+level+" 300 seeds, 15 traversal passes");
  }
 }
 public static void main(String[] args){try{new CampaignTest().testCampaign();}catch(Exception e){throw new RuntimeException(e);}}
}






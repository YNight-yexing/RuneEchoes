import java.awt.*;
import java.io.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static java.awt.event.KeyEvent.*;
class Walk extends MazeGame {
 Walk(){super(true);setSize(960,540);}
 void ok(boolean b){if(!b)throw new AssertionError("at "+x+","+y+" deck "+well.deck+" water "+well.water);}
 void tap(int k){press(k);keys.remove(k);}
 void waitFor(double t){for(int i=0;i<t*60;i++)tick(1./60);}
 void go(double a,double b){
  keys.add(VK_W);
  for(int i=0;i<900&&mode==Mode.PLAY&&hypot(a-x,b-y)>.018;i++){
   yaw=atan2(b-y,a-x); tick(.016);
  }
  keys.clear();ok(mode==Mode.WIN||hypot(a-x,b-y)<.022);
 }
 void shot(String name,double angle,double tilt)throws Exception{
  yaw=angle;pitch=tilt;
  if(name.equals("wmenu")||name.equals("wa")||name.equals("wj")||name.equals("wh"))setSize(2560,1440);
  var im=image(getWidth(),getHeight());var g=im.createGraphics();paintComponent(g);g.dispose();
  ImageIO.write(im,"png",new File(System.getProperty("shots","."),name+".png"));setSize(960,540);
 }
 void run()throws Exception{
  shot("wmenu",0,0);buttons.stream().filter(b->b.area().contains(284,424)).findFirst().orElseThrow().action().run();
  ok(well!=null);tap(VK_M);tap(VK_H);shot("wmap",0,0);tap(VK_M);tap(VK_ESCAPE);ok(mode==Mode.PAUSE);shot("wpause",0,0);tap(VK_ESCAPE);ok(mode==Mode.PLAY);well.hintTime=0;waitFor(10);shot("wa",-PI/2,-.18);go(6,11.55);ok(!well.step(6,10));
  fire();waitFor(1.7);ok(well.awake);go(3.2,10.65);go(3.2,8.94);go(6,8.94);
  shot("wb",-PI/2,.14);tap(VK_E);ok(!well.reversed);tap(VK_F);waitFor(1);ok(well.moving());tap(VK_F);waitFor(2.2);ok(well.water==1);tap(VK_F);waitFor(3.2);ok(well.water==0);tap(VK_F);waitFor(3.2);ok(well.water==1);
  go(9.5,8.48);shot("wc",-PI/2,-.19);go(9.5,6.52);go(7.94,6.52);shot("wd",PI,0);go(3.1,6.52);go(3.1,4.28);shot("wi",-PI/2,.05);go(3.1,.92);go(3.53,.92);tap(VK_F);waitFor(2.5);ok(well.turn==1);tap(VK_F);waitFor(2.5);ok(well.turn==0);tap(VK_F);waitFor(2.5);ok(well.turn==1);shot("wj",PI/2,-.16);
  go(3.5,1.23);go(4.88,1.23);go(4.88,2.7);go(1.45,2.7);
  shot("we",PI/2,.36);go(1.45,5.5);shot("wf",0,-.08);go(5.54,5.5);
  shot("wg",-1.13,-.13);tap(VK_F);waitFor(3.2);go(6.5,5.24);shot("wh",-PI/2,.08);tap(VK_M);shot("wfull",yaw,pitch);tap(VK_M);
  go(6.5,1);ok(mode==Mode.WIN);shot("wwin",0,0);
  for(int i=0;i<3;i++){begin(i,DEMO);ok(well==null);render();}
  System.out.println("PASS");
 }
 public static void main(String[]args){try{new Walk().run();}catch(Exception e){throw new RuntimeException(e);}}
}








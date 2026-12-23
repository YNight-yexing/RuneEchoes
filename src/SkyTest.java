import static java.lang.Math.*;
import static java.awt.event.KeyEvent.*;
class SkyTest extends Walk {
 void inspect() throws Exception {
  begin(2,DEMO);Weave m=weave;
  x=cx(m.west);y=cy(m.west);m.previous=m.west;
  double az=(wall[n+2]==0?0:PI/2)+.185;
  shot("courtyard",az,1.13);
  tap(VK_F);waitFor(1.7);ok(m.upstairs);
  setSize(1600,900);shot("bridge",yaw,-.16);
  go(cx(m.hub),cy(m.hub));
  for(int i=0;i<8;i++){
   setSize(960,540);shot("horizon"+i,i*PI/4,-.22);
   // Scan the raw 3D frame before HUD. A missing sky used to reveal the clear colour.
   for(int row=0;row<screen.getHeight()/2;row++){
    int run=0;
    for(int col=0;col<screen.getWidth();col++){
     int rgb=screen.getRGB(col,row);
     run=((rgb>>16&255)<=4&&(rgb>>8&255)<=6&&(rgb&255)<=10)?run+1:0;
     if(run>screen.getWidth()/6)throw new AssertionError("black band "+i+" at "+row);
    }
   }
  }
  setSize(1280,720);shot("polar",PI+.13,.41);
  setSize(2560,1440);shot("Night",az,.34);
  setSize(1280,720);shot("moon",az,.34);
  setSize(1280,720);shot("zenith",az,1.44);
  System.out.println("Gallery and 8 directions rendered");
 }
 public static void main(String[]a){try{new SkyTest().inspect();}catch(Exception e){throw new RuntimeException(e);}}
}


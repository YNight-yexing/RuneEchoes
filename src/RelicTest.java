import java.io.*;
import javax.imageio.ImageIO;
import static java.awt.event.KeyEvent.*;
class RelicTest extends Walk {
 public static void main(String[] args){try{new RelicTest().run();}catch(Exception e){throw new RuntimeException(e);}}
 void run()throws Exception{
  tap(VK_F8);ok(library==0);tap(VK_RIGHT);ok(library==1);tap(VK_ESCAPE);ok(library<0);
  prepare();System.out.println(renderer());
  for(int i=0;i<entries.length;i++){
   double[] a=new double[1800];a[1799]=entries[i][0];a[1798]=20;
   System.arraycopy(entries[i],1,a,1795,3);var pic=image(320,320);
   draw3D(pixels(pic),320,320,a);
   int seen=0;for(int px:pixels(pic))if(px!=pixels(pic)[0])seen++;
   if(seen<8)throw new AssertionError(captions[i]);
  }
  System.out.println("Rendered "+entries.length);
  begin(2,DEMO);guards[0].a=x+Math.cos(yaw)*.74;guards[0].b=y+Math.sin(yaw)*.74;guards[0].hits=0;
  shot("guard",yaw,.05);
  shot("heavens",yaw,.94);
 }
}


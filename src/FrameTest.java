import java.util.Arrays;
import java.awt.image.BufferedImage;
class FrameTest extends MazeGame {
 FrameTest(){super(true);}
 void run(){
  startWell();
  double[][] views={{6,15.52,-1.57,-.18,12,0},{6.8,6.5,3.14,0,3,1},{5.85,5.57,-1.2,-.14,9,1}};
  int reps=Integer.getInteger("frames",80);
  for(int w:new int[]{2560,1280}){
   setSize(w,w*9/16);
   var canvas=new BufferedImage(w,w*9/16,BufferedImage.TYPE_INT_RGB);
   var p=canvas.createGraphics();prepare();System.out.println(gpu);
   for(double[] v:views){
    x=v[0];y=v[1];pitch=v[3];well.deck=(int)v[4];well.water=v[5];well.awake=true;
    double[] times=new double[reps];double blit=0,mean=0;
    for(int i=-16;i<reps;i++){
     elapsed=20+i/60.;yaw=v[2]+.3*Math.sin(i*.04);
     long a=System.nanoTime();render();long b=System.nanoTime();
     p.drawImage(screen,0,0,null);well.hud(p);
     if(i>=0){blit+=(System.nanoTime()-b)/1e6; times[i]=(b-a)/1e6;mean+=times[i];}
    }
    Arrays.sort(times);
    System.out.printf("%d deck=%d mean %.2f p50 %.2f p95 %.2f offscreen %.2f ms%n",w,well.deck,mean/reps,times[reps/2],times[reps*95/100],blit/reps);
   }p.dispose();
  }
 }
 public static void main(String[] args){new FrameTest().run();}
}


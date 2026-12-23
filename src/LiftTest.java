import java.util.*;
class LiftTest extends Walk {
 void run(){
  setSize(1280,720);
  begin(2,DEMO);x=cx(weave.west);y=cy(weave.west);weave.previous=cell();
  weave.interact();render();render();
  double[] times=new double[45];
  for(int i=0;i<times.length;i++){
   tick(1./30);long t=System.nanoTime();render();times[i]=(System.nanoTime()-t)*1e-6;
  }
  ok(weave.upstairs);Arrays.sort(times);
  System.out.printf("%s median %.2f p95 %.2f max %.2f ms%n",gpu,times[22],times[42],times[44]);
 }
 public static void main(String[] a){new LiftTest().run();}
}

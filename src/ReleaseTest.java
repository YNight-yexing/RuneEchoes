import java.nio.*;
class ReleaseTest extends Stage{
 void verify(boolean ok){if(!ok)throw new AssertionError();}
 ByteBuffer packet=ByteBuffer.allocate(24000000);
 int countModel(int id){
  packet.clear();scene(packet,false,true);
  int hits=0;
  for(int i=28;i<packet.position();i+=40)if(packet.getInt(i)==id)hits++;
  return hits;
 }
 void verifyScene(){
  begin(2,42014);
  for(int k=0;k<4;k++){
   int c=weave.gate[k];
   verify(!free(cx(c),cy(c)));
   verify(free(cx(c)+(k%2)*.23,cy(c)+(1-k%2)*.23));
  }
  verify(guards.length==12&&delay()>=8&&delay()<=11);
  weave.rotateValve(0);
  elapsed+=.16;verify(Math.abs(weave.angle(0)-Math.PI/16)<1e-6);
  elapsed+=.16;verify(Math.abs(weave.angle(0)-Math.PI/8)<1e-6);
  verify(countModel(-1004)==32&&countModel(-64)==1&&countModel(-63)==1);
  int original=countModel(-28);
  verify(original>0);guards[0].hits=2;guards[0].stun=1.5;
  verify(countModel(-28)==original-1);
  int m=weave.mirror[0];P before=optic(m);x=cx(m);y=cy(m);verify(before.equals(optic(m)));
  verify(countModel(-56)==weave.len);
  System.out.println("gate, guard despawn, fixed optics, bridges PASS");
 }
 public static void main(String[] a){new ReleaseTest().verifyScene();}
}

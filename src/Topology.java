import java.util.*;
class Topology extends MazeGame{
 Topology(){super(true);}
 void run(){
  for(int l=0;l<3;l++){
   int min=999,max=0,loop=999,ml=0;
   for(int i=0;i<300;i++){
    begin(l,DEMO+i);
    int separation=Integer.bitCount(weave.advice(weave.links,3));
    for(int j=0;j<2;j++){
     int moves=weave.advice(weave.links,weave.water^weave.phaseMask(j));
     int best=weave.len-(separation+1)/2;
     if(Integer.bitCount(moves)<Math.min(best,(weave.len+1)/2)||moves==0)throw new AssertionError("initial tide "+seed);
    }
    if(weave.trace())throw new AssertionError("unpowered "+seed);
    weave.focused=true;
    if(weave.trace())throw new AssertionError("already solved "+seed);
    for(int state=0;state<=weave.all;state++){
     weave.glass=state;boolean on=weave.trace();
     if(state==weave.goalMask&&!on)throw new AssertionError("ray "+seed);
     if(weave.stop>=0&&wall[weave.stop+dir[weave.stopDir]]==0)throw new AssertionError("endpoint "+seed);
    }
    for(int c:weave.bridge)wall[c]=1;
    int[] d=bfs(start,false);
    if(d[weave.west]<0||d[weave.east]<0||wall[weave.bellows]!=0)throw new AssertionError("lift "+seed);
    for(int j=0;j<wall.length;j++)if(wall[j]==0&&d[j]<0&&span(j,weave.mid)>1)throw new AssertionError(seed+" "+j);
    int nodes=0,edges=0,branches=0;
    for(int c=0;c<wall.length;c++)if(d[c]>=0){
     nodes++;edges+=degree(c);if(degree(c)>=3)branches++;
    }
    int loops=edges/2-nodes+1;
    if(loops!=weave.loops||d[weave.mid]>=0)throw new AssertionError("graph "+seed+" "+loops);
    for(int mask=1;mask<=weave.all;mask++)
     if(weave.advice(weave.links,mask)==0||weave.advice(weave.coupling,mask)==0)throw new AssertionError("locked "+seed);
    min=Math.min(min,branches);max=Math.max(max,branches);loop=Math.min(loops,loop);ml=Math.max(ml,loops);
   }
   System.out.println(l+" branches "+min+"-"+max+" loops "+loop+"-"+ml);
  }
 }
 public static void main(String[]args){new Topology().run();}
}

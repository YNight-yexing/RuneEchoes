import java.io.*;
import java.net.*;
import java.nio.*;
import java.awt.*;
import java.awt.image.*;
import java.util.zip.*;
import static java.lang.Math.*;
class Bridge extends MazeGame {
 Bridge(){super(true);setSize(1280,720);remote=true;}
 @Override void fullscreen(){full=!full;}
 int hud=1; boolean loaded=false; int[] previousGrid;
 void input(String line){
  String[] p=line.split(" ");int op=Integer.parseInt(p[0]),k=Integer.parseInt(p[1]);
  if(op==8)loaded=true; if(op==1)press(k);
  if(op==2)keys.remove(k);
  if(op==3&&mode==Mode.PLAY&&mapMode==0){yaw+=k*.0022;pitch=max(-1.32,min(1.48,pitch-Integer.parseInt(p[2])*.0022));}
  if(op==4||op==5){
   mx=k;my=Integer.parseInt(p[2]);
   if(op==5&&library<0){
    if(mode==Mode.PLAY)fire();
    else for(Button b:buttons)if(b.area().contains(mx,my)){b.action().run();break;}
   }
  }
  if(op==6){keys.clear();if(mode==Mode.PLAY)change(Mode.PAUSE);}
  if(op!=3&&op!=4)hud=1;
 }
 void serve(int port)throws Exception{
  try(Socket s=new Socket("127.0.0.1",port)){
   s.setTcpNoDelay(true);
   BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream()));
   OutputStream out=s.getOutputStream();
   ByteBuffer data=ByteBuffer.allocate(6000000).order(ByteOrder.LITTLE_ENDIAN);
   BufferedImage ui=image(1280,720);
   ByteBuffer raw=ByteBuffer.allocate(1280*720*4).order(ByteOrder.LITTLE_ENDIAN);
   Deflater zip=new Deflater(1);
   long last=System.nanoTime(),prev=0;
   while(true){
    long now=System.nanoTime();
    while(in.ready()){String line=in.readLine();if(line==null)return;input(line);}
    if(wall!=previousGrid){loaded=false;previousGrid=wall;} if(loaded)tick((now-last)*1e-9);last=now;
    boolean play=mode==Mode.PLAY;
    boolean world=weave!=null&&mode!=Mode.MENU&&!(mode==Mode.GUIDE&&back==Mode.MENU);
    data.clear();data.position(4);
    data.putInt(world?(loaded?1:2):0).putInt(play&&mapMode==0?1:0).putInt(full?1:0).putInt(metrics?1:0);
    data.putInt(library<0?0:(int)entries[library][0]).putInt(turn);
    if(world){
     data.putInt(n);for(int w:wall)data.put((byte)w);for(int k:weave.gate)data.put(32+k,(byte)0);for(int k:weave.bridge)data.put(32+k,(byte)0);
     double[] a=new double[1410];
     a[0]=x;a[1]=y;a[2]=yaw;a[3]=pitch;a[4]=elapsed;a[5]=bob?.0026*bounce*sin(phase):0;a[6]=pulse;
     a[11]=guards.length;
     for(int i=0;i<guards.length;i++){
      Guard g=guards[i];int j=12+4*i;
      a[j]=g.a;a[j+1]=g.b;a[j+2]=g.hits;a[j+3]=g.stun;
     }
     weave.state(a);for(double v:a)data.putFloat((float)v);
    }
    if(hud!=0||now-prev>(play?65000000L:350000000L)){
     hud=0;prev=now;
     Graphics2D pen=ui.createGraphics();pen.setComposite(AlphaComposite.Clear);pen.fillRect(0,0,1280,720);pen.setComposite(AlphaComposite.SrcOver);
     if(library>=0){
      buttons.clear();pen.setColor(Color.WHITE);pen.setFont(new Font("Microsoft YaHei",0,23));
      pen.drawString(captions[library],34,48);pen.drawString("← → 切换    ↑ ↓ 旋转    Esc 返回",34,680);
     }else paintComponent(pen);
     pen.dispose();
     raw.clear();raw.asIntBuffer().put(pixels(ui));
     zip.reset();zip.setInput(raw.array());zip.finish();
     while(!zip.finished())data.position(data.position()+zip.deflate(data.array(),data.position(),data.remaining()));
    }
    data.putInt(0,data.position()-4);
    out.write(data.array(),0,data.position());
    long delay=10000000-(System.nanoTime()-now);
    if(delay>0)java.util.concurrent.locks.LockSupport.parkNanos(delay);
   }
  }
 }
 public static void main(String[] args){
  try{new Bridge().serve(Integer.parseInt(args[0]));}catch(Exception e){e.printStackTrace();}
  System.exit(0);
 }
}





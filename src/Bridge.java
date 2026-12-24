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
  try(ServerSocket server=new ServerSocket(port,1,InetAddress.getByName("127.0.0.1"))){
   server.setSoTimeout(180000);
   if(port==39414 && !Boolean.getBoolean("qa") && System.getProperty("jpackage.app-path")!=null){
    File base=new File(System.getProperty("jpackage.app-path")).getParentFile();
    new ProcessBuilder(new File(base,"UE/Echo/Binaries/Win64/Echo-Win64-Shipping.exe").getAbsolutePath(),"-dx12","-preferNvidia","-NoSplash").directory(base).start();
   }
   try(Socket s=server.accept()){
   s.setTcpNoDelay(true);
   BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream()));
   OutputStream out=s.getOutputStream();
   ByteBuffer data=ByteBuffer.allocate(6000000).order(ByteOrder.LITTLE_ENDIAN);
   BufferedImage ui=image(1280,720);
   ByteBuffer raw=ByteBuffer.allocate(1280*720*4).order(ByteOrder.LITTLE_ENDIAN);
   Deflater zip=new Deflater(1);
   long last=System.nanoTime(),prev=0;
   boolean shown=false; if(Boolean.getBoolean("qa"))begin(1,42014); while(true){
    long now=System.nanoTime();
    while(in.ready()){String line=in.readLine();if(line==null)return;input(line);}
    boolean fresh=wall!=previousGrid;if(wall!=previousGrid){loaded=false;previousGrid=wall;} if(loaded)tick((now-last)*1e-9);last=now;
    boolean play=mode==Mode.PLAY;
    boolean world=weave!=null&&mode!=Mode.MENU&&!(mode==Mode.GUIDE&&back==Mode.MENU);
    data.clear();data.position(4);
    data.putInt(play&&mapMode==0?1:0); ((Stage)this).scene(data,fresh||shown!=world,world);shown=world;loaded=true;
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
 }
 public static void main(String[] args){
  try{new Stage().serve(args.length==0?39414:Integer.parseInt(args[0]));}catch(Exception e){e.printStackTrace();}
  System.exit(0);
 }
}







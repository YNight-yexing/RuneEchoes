import java.io.*;
import java.net.*;
import java.nio.*;
import java.awt.*;
import java.awt.image.*;
import java.util.zip.*;
import static java.lang.Math.*;
class Bridge extends MazeGame {
 Bridge(){super(true);setSize(2560,1440);loadSensitivity();remote=true;}
 boolean toggle; @Override void fullscreen(){full=!full;toggle=true;}
 int lookSerial;
 boolean hoverOnly; boolean dragging; int hud=1; boolean loaded=false; int[] previousGrid;
 @Override void change(Mode next){super.change(next);hud=1;dragging=false;}
 void input(String line){
  String[] p=line.split(" ");int op=Integer.parseInt(p[0]);
  if(op==3){
   if(p.length>3)lookSerial=Integer.parseInt(p[3]);
   if(mode==Mode.PLAY&&mapMode==0){
    double gain=.000022*sensitivity;
    yaw+=Double.parseDouble(p[1])*gain;
    pitch=max(-1.32,min(1.48,pitch-Double.parseDouble(p[2])*gain));
   }
   return;
  }
  int k=Integer.parseInt(p[1]);
  if(op==8)loaded=true; if(op==1)press(k);
  if(op==2)keys.remove(k);
  if(op==7){dragging=false;return;}
  if(op==4||op==5){
   int y0=Integer.parseInt(p[2]); boolean moved=mx!=k||my!=y0;
   mx=k;my=y0;
   if(mode!=Mode.PLAY&&library<0&&(moved||op==5)){
    if(!dragging)for(int i=0;i<buttons.size();i++)if(buttons.get(i).area().contains(mx,my)&&focus!=i){if(hud==0)hoverOnly=true;focus=i;hud=1;}
    if(sliderIndex>=0&&sliderIndex<buttons.size()){
     Rectangle r=buttons.get(sliderIndex).area();
     if(dragging||op==5&&r.contains(mx,my)){
      dragging=true;adjust(10+(int)round((mx-r.getCenterX()+90)*1490/180));hud=1;return;
     }
    }
   }
   if(op==5&&library<0){
    if(mode==Mode.PLAY)fire();
    else for(Button b:buttons)if(b.area().contains(mx,my)){b.action().run();break;}
   }
  }
  if(op==6){dragging=false;keys.clear();if(mode==Mode.PLAY)change(Mode.PAUSE);}
  if(op!=3&&op!=4){hoverOnly=false;hud=1;}
 }
 void serve(int port)throws Exception{
  try(ServerSocket server=new ServerSocket(port,1,InetAddress.getByName("127.0.0.1"))){
   server.setSoTimeout(180000);
   if(port==39414 && !Boolean.getBoolean("qa") && System.getProperty("jpackage.app-path")!=null){
    File base=new File(System.getProperty("jpackage.app-path")).getParentFile();
    Process child=new ProcessBuilder(new File(base,"UE/Echo/Binaries/Win64/Echo-Win64-Shipping.exe").getAbsolutePath(),"-dx12","-preferNvidia","-NoSplash").directory(base).start();
    Runtime.getRuntime().addShutdownHook(new Thread(()->{if(child.isAlive())child.destroy();}));
   }
   try(Socket s=server.accept()){
   s.setTcpNoDelay(true);
   BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream()));
   OutputStream out=s.getOutputStream();
   ByteBuffer data=ByteBuffer.allocate(24000000).order(ByteOrder.LITTLE_ENDIAN);
   BufferedImage ui=image(2560,1440);
   ByteBuffer raw=ByteBuffer.allocate(2560*1440*4).order(ByteOrder.LITTLE_ENDIAN);
   Deflater zip=new Deflater(1);
   int[] previous=new int[2560*1440]; boolean first=true;
   long last=System.nanoTime(),prev=0;
   boolean shown=false; if(Boolean.getBoolean("qa")){begin(1,42014);inv=500;pitch=Double.parseDouble(System.getProperty("qaPitch","0")); guards[0].a=x+cos(yaw)*1.45;guards[0].b=y+sin(yaw)*1.45;guards[0].stun=500;guards[0].hits=0;} while(true){
    long now=System.nanoTime();
    while(in.ready()){String line=in.readLine();if(line==null)return;input(line);}
    boolean fresh=wall!=previousGrid;if(wall!=previousGrid){loaded=false;previousGrid=wall;} if(loaded)tick((now-last)*1.e-9);last=now;
    boolean play=mode==Mode.PLAY;
    boolean world=weave!=null&&mode!=Mode.MENU&&!(mode==Mode.GUIDE&&back==Mode.MENU);
    data.clear();data.position(4);
    data.putInt(play&&mapMode==0?1:0); ((Stage)this).scene(data,fresh||shown!=world,world);shown=world;loaded=true;
    if(hud!=0||play&&now-prev>80000000L){
     hud=0;prev=now;
     boolean band=hoverOnly&&mode==Mode.MENU&&library<0;
     hoverOnly=false;
     Graphics2D pen=ui.createGraphics();
     if(band)pen.setClip(260,650,620,620);pen.setComposite(AlphaComposite.Clear);pen.fillRect(0,0,2560,1440);pen.setComposite(AlphaComposite.SrcOver);
     if(library>=0){
      pen.scale(2,2);buttons.clear();pen.setColor(Color.WHITE);pen.setFont(new Font("Microsoft YaHei",0,23));
      pen.drawString(captions[library],34,48);pen.drawString("← → 切换    ↑ ↓ 旋转    Esc 返回",34,680);
     }else paintComponent(pen);
     pen.dispose();
     int[] pix=pixels(ui);
     int lo=1440,hi=-1,left=2560,right=-1;
     for(int y0=band?650:0;y0<(band?1270:1440);y0++){
      int start=2560*y0,end=start+2560;
      if(!first&&java.util.Arrays.equals(pix,start,end,previous,start,end))continue;
      lo=min(lo,y0);hi=y0;
      int l=start,r=end-1;
      if(!first){while(pix[l]==previous[l])l++;while(pix[r]==previous[r])r--;}
      left=min(left,l-start);right=max(right,r-start);
      System.arraycopy(pix,start,previous,start,2560);
     }
     first=false;
     if(hi>=lo){
      int width=right-left+1;
      data.putInt(left).putInt(lo).putInt(width).putInt(hi-lo+1);
      raw.clear(); IntBuffer rows=raw.asIntBuffer();
      for(int y0=lo;y0<=hi;y0++)rows.put(pix,y0*2560+left,width);
      zip.reset();zip.setLevel(band?0:1);zip.setInput(raw.array(),0,rows.position()*4);zip.finish();
      while(!zip.finished())data.position(data.position()+zip.deflate(data.array(),data.position(),data.remaining()));
     }
    }
    data.putInt(0,data.position()-4);
    out.write(data.array(),0,data.position());
    long delay=(mode==Mode.MENU?4000000:6000000)-(System.nanoTime()-now);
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








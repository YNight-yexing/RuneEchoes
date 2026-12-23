import javax.imageio.*;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
class Pack {
 public static void main(String[] args)throws Exception{
 int i=0;
 for(String name:new String[]{"rock","floor","night","metal","carve","armor","block","mask","paving","basalt"}){
  i++;
  BufferedImage b=ImageIO.read(new File("pack/art/"+name+".png"));
  int w=2048,h=i==3||i==7||i==10?1024:2048;
  BufferedImage t=new BufferedImage(w,h,BufferedImage.TYPE_3BYTE_BGR);
  Graphics2D g=t.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(b,0,0,w,h,null);g.dispose();
  try(FileOutputStream o=new FileOutputStream("pack/art/"+i+".bin")){o.write(((DataBufferByte)t.getRaster().getDataBuffer()).getData());}
 }
 }
}


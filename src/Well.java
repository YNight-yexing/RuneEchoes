import java.awt.*;
import static java.lang.Math.*;
import static java.awt.event.KeyEvent.*;

// Each deck is shared by movement, the survey map and the native mesh builder.
// Heights interpolate along Y. Type 1/2 are floating spans.
final class Well {
    record Deck(double l,double t,double r,double b,double north,double south,int type){
        double height(double y){return north+(south-north)*(y-t)/(b-t);}
    }
    static final double HIGH=1.54;
    static final Deck[] decks={
        new Deck(2,10,9,12,0,0,0),new Deck(2,8,10,10,0,0,0),
        new Deck(9,7,10,8,-.38,0,0),new Deck(2.6,6,10,7,-.38,-.38,0),
        new Deck(2.6,4,3.6,6,.34,-.38,0),new Deck(2.5,.35,5.3,1.4,.34,.34,0),
        new Deck(1,3.15,1.8,5,.34,HIGH,0),new Deck(1,5,2,6,HIGH,HIGH,0),
        new Deck(2,5,5,6,HIGH,HIGH,1),new Deck(5,4.6,7.5,6,HIGH,HIGH,0),
        new Deck(6,2,7,4.6,HIGH,HIGH,2),new Deck(5,0.45,8,2,HIGH,HIGH,0),
        new Deck(4.5,12,7.5,15.7,0,2.12,0),
        new Deck(2.65,1.4,3.55,4,.34,.34,3),new Deck(1.8,2.25,4.4,3.15,.34,.34,4),
        new Deck(4.4,1.4,5.3,3.2,.34,.34,0),new Deck(1,2.25,1.8,3.15,.34,.34,0)
    };
    final MazeGame g;
    int deck=12,hint;
    double turn;
    boolean sideways;
    boolean[] visited=new boolean[decks.length];
    double water,age=99,hintTime,ringTime;
    boolean reversed,awake;
    int note;
    Well(MazeGame game){
        g=game;g.x=6;g.y=15.52;g.yaw=-PI/2;g.pitch=-.18;visited[12]=true;
    }
    double z(){return decks[deck].height(g.y);}
    boolean moving(){return water!=(reversed?1:0);}
    int wheel(){
        if(deck==5&&hypot(g.x-3.83,g.y-.81)<.72)return 3;
        if(deck==1&&hypot(g.x-6,g.y-8.48)<.67)return 1;
        if(deck==9&&hypot(g.x-5.55,g.y-4.97)<.67)return 2;
        return 0;
    }
    void strike(){
        if(age<1.8)return;
        note=0;age=0; ringTime=g.y>8?1.45:.46;
        
    }
    void use(){
        if(wheel()==0)return;
        if(wheel()==3){
            if(turn!=(sideways?1:0))return;
            sideways=!sideways;hint=0;hintTime=0;g.sound(3);
            g.say("转桥启动");return;
        }
        if(!awake){g.say("左键   唤钟");return;}
        if(moving())return;
        reversed=!reversed;g.sound(3);hint=0;hintTime=0;
        g.say(reversed?"西池涨潮":"东池涨潮");
    }
    static final double[][] posts={
        {2,8,0,.15},{8.83,8,0,.15},{5.16,3.03,.34,.15},{1.12,2.36,.34,.15},
        {1.12,5.83,HIGH,.15},{7.37,5.86,HIGH,.15},{5.23,1.63,HIGH,.15},{7.77,1.63,HIGH,.15},
        {2,10,0,.2},{9,10,0,.2},{4,10,0,.18},{8.8,10,0,.18},{2,11.9,0,.2},{9,11.9,0,.2},
        {5.71,9.56,0,.14},{6.29,9.56,0,.14},{4.3,6.1,-.38,.12},{5.93,6.1,-.38,.12},{7.63,6.1,-.38,.12}
    };
    boolean step(double x,double y){
        // Physical parapets, grille, bell and wheel pedestals
        for(double[] a:posts)if(abs(z()-a[2])<.19&&hypot(x-a[0],y-a[1])<a[3])return false;
        if(y<1.4&&hypot(x-3.83,y-.81)<.25)return false;
        if(x>3.94&&abs(y-10)<.11 || hypot(x-6,y-9.56)<.34 ||
            hypot(x-6,y-8.48)<.23 || hypot(x-5.55,y-4.97)<.23&&z()>1)return false;
        for(int i=0;i<decks.length;i++){
            Deck d=decks[i];
            if(x<d.l||x>d.r||y<d.t||y>d.b||abs(z()-d.height(y))>.055)continue;
            if(d.type==3&&(turn!=0||sideways)||d.type==4&&(turn!=1||!sideways))continue;
            if((i==2||d.type==1)&&(water!=1||!reversed)||d.type==2&&(water!=0||reversed))continue;
            if(i!=deck){hintTime=0;hint=0;}
            boolean arrived=visited[i];visited[i]=true;deck=i;g.x=x;g.y=y;
            if((i==9||i==11)&&!arrived){g.sound(4);}
            return true;
        }
        return false;
    }
    void tick(double dt){
        hintTime-=dt;age+=dt;
        turn=sideways?min(1,turn+dt/2.4):max(0,turn-dt/2.4);
        if(ringTime>0&&age+ringTime>1&&note<3&&age>.45*note)g.sound(6+note++);
        if(ringTime>0&&(ringTime-=dt)<=0){
            if(age>1){if(!awake)g.say("钟鸣");awake=true;g.sound(10);}
            else g.sound(deck<6?6:8);
        }
        if(moving()){
            water=reversed?min(1,water+dt/3):max(0,water-dt/3);
            if(!moving())g.sound(2);
        }
        if(deck==11&&hypot(g.x-6.5,g.y-.97)<.4){g.sound(5);g.change(MazeGame.Mode.WIN);}
    }
    void state(double[] a){
        a[88]=turn;a[89]=1;a[90]=z();a[91]=water;a[92]=age;a[93]=awake?1:0;
        a[94]=moving()?1:0;a[95]=g.y>8?1:0;
        int j=96;
        for(Deck d:decks){
            a[j++]=d.l;a[j++]=d.t;a[j++]=d.r;a[j++]=d.b;
            a[j++]=d.north;a[j++]=d.south;a[j++]=d.type;
        }
    }
    String clue(){
        String[] s;
        if(deck==12||deck==0)s=new String[]{"铁栅挡住了去路，铜片却绕过了它","面朝星门，观察左侧的铜片","左键发出回响，从西侧绕到钟后"};
        else if(deck==1&&!reversed)s=new String[]{"铜钟与分水轮之间有联动轴","挥剑唤醒钟，留意东岸水中的石阶","到钟后靠近分水轮按 F，让东岸退水"};
        else if(deck<=3)s=new String[]{"观察东岸的水位刻度","东岸的石坡能通向桥底","沿东侧坡道下去，向西穿过检修道"};
        else if(sideways&&(deck==5||deck==15))s=new String[]{"转桥已指向东西两岸","北岸右侧有一条与东岸相连的折廊","从东侧平台向西过桥，再沿西墙向南上坡"};
        else if(deck==4||deck==13||deck==5||deck==15)s=new String[]{"桥的两端都有铜轨，北岸还有另一条路","观察北岸到东岸的折廊，试着换个方向过桥","在北岸按 F 转桥，走东侧折廊向南，再过桥去西岸"};
        else if(deck<=8||deck==14||deck==16)s=new String[]{"记住头顶的金边浮桥","从西北角绕上高处","到西墙沿坡向南，再向东过桥"};
        else if(deck==9&&reversed)s=new String[]{"为什么两座浮桥用了相同的滑轨？","井心的轮盘也能改变水位","让水回到东池，背后的桥将落下"};
        else s=new String[]{"抬头找北岸的光","留意石台北边的金色桥面","向北穿过浮桥，走入星门"};
        return s[min(2,hint-1)];
    }
    void hud(Graphics2D p){
        if(g.mapMode!=0){survey(p);return;}
        p.setColor(new Color(0,0,0,125));p.fillOval(637,357,6,6);
        p.setColor(MazeGame.PEARL);p.fillOval(638,358,4,4);
        if(g.elapsed<4){
            Graphics2D t=(Graphics2D)p.create();
            t.setComposite(AlphaComposite.SrcOver.derive((float)min(1,4-g.elapsed)));
            g.print(t,"沉 钟 井",640,111,30,MazeGame.PEARL);
            g.thread(t,640,131,104);g.star(t,640,131,7,MazeGame.GOLD);t.dispose();
        }
        if(hintTime>0)g.flashText(p,clue(),650,(float)hintTime*3);
        else if(g.notice>0)g.flashText(p,g.message,650,(float)g.notice*3);
        else if(wheel()!=0&&!moving()&&turn==(sideways?1:0))
            g.flashText(p,wheel()==3?"F   转桥":"F   调水",650,1);
        else if(!awake&&g.elapsed>4&&g.elapsed<9)g.flashText(p,"左键   回响",650,(float)(9-g.elapsed));
    }
    void survey(Graphics2D p){
        p.setColor(new Color(1,10,19,221));p.fillRect(0,0,1280,720);
        g.thread(p,640,83,173);
        g.print(p,"沉 钟 井",640,64,28,MazeGame.PEARL);
        p.setColor(new Color(170,194,202,23));
        for(int r:new int[]{116,211,241})p.drawOval(640-r,357-r,2*r,2*r);
        p.drawLine(640,110,640,604);p.drawLine(370,357,910,357);
        g.label(p,"N",640,119,16,MazeGame.GOLD);
        for(int i=0;i<decks.length;i++)if(visited[i]){
            Deck d=decks[i];
            if(d.type==3&&turn!=0||d.type==4&&turn!=1)continue;
            boolean low=d.type==1&&water<1||d.type==2&&water>0;
            Color c=low?new Color(0x264b63):i==deck?MazeGame.ICE:i<6||i>=12?new Color(0x849bb0):MazeGame.GOLD;
            double x=492+d.l*25,y=148+d.t*25,w=(d.r-d.l)*25,h=(d.b-d.t)*25;
            var shape=new java.awt.geom.Rectangle2D.Double(x,y,w,h);
            p.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),106));p.fill(shape);p.setColor(c);p.draw(shape);
        }
        Graphics2D marker=(Graphics2D)p.create();
        marker.translate(492+25*g.x,148+25*g.y);marker.rotate(g.yaw);
        marker.setColor(MazeGame.DARK);MazeGame.poly(marker,true,14,0,-8,-8,-5,0,-8,8);
        marker.setColor(Color.WHITE);MazeGame.poly(marker,true,11,0,-6,-6,-3,0,-6,6);marker.dispose();
        g.label(p,!awake?"沉寂":moving()?"调水中":reversed?"西池涨潮":"东池涨潮",640,608,16,MazeGame.GOLD);
        g.label(p,"M   收起",640,666,16,MazeGame.MIST);
    }
}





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
        if(g.y>8&&!awake)g.say("铜片依次震动，听听钟声从何处传来");
    }
    void use(){
        if(wheel()==0){g.say("靠近青铜分水轮再按 F");return;}
        if(wheel()==3){
            if(turn!=(sideways?1:0))return;
            sideways=!sideways;hint=0;hintTime=0;g.sound(3);
            g.say("铜轨转动   ·   留意桥的两端");return;
        }
        if(!awake){g.say("轮轴被锁住了，试着用剑唤醒南岸的钟");return;}
        if(moving())return;
        reversed=!reversed;g.sound(3);hint=0;hintTime=0;
        g.say(reversed?"水向西流   ·   东岸水线下降":"水向东流   ·   西岸水线下降");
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
            if(age>1){awake=true;g.sound(10);}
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
        var gold=MazeGame.GOLD;var ice=MazeGame.ICE;var dark=MazeGame.DARK;
        g.box(p,24,24,258,74,dark,new Color(0x89693e));
        g.label(p,"沉 钟 井    /    "+(deck==12?"望井台":deck==5||deck>=13?"转桥庭":deck<=1?"南岸":deck<=4?"井底":deck<=8?"西廊":deck==9?"井心":"渡槽"),153,54,20,gold);
        g.label(p,moving()?"水位变化中":!awake?"铜钟沉寂":reversed?"西池高   ·   东池低":"东池高   ·   西池低",153,82,16,ice);
        g.label(p,"H  提示     M  勘测图     Esc  暂停",1112,49,16,MazeGame.WHITE);
        double north=-PI/2-g.yaw;
        g.box(p,606,20,68,63,dark,gold);
        g.label(p,"北",640,41,15,gold);
        p.setColor(ice);
        int dx=(int)(16*sin(north)),dy=(int)(-16*cos(north));
        p.fillPolygon(new int[]{640+dx,640-dx/2-dy/2,640,640-dx/2+dy/2},new int[]{60+dy,60-dy/2+dx/2,60,60-dy/2-dx/2},4);
        p.setColor(MazeGame.WHITE);p.drawOval(637,357,6,6);
        String msg=hintTime>0?clue():g.notice>0?g.message:wheel()==3?"F    旋转石桥":wheel()>0?"F    转动分水轮":deck==5?"铜轨指向四岸    ·    寻找北岸的转轮":deck==0||deck==12?"WASD  移动    ·    左键  释放回响    ·    寻找通往星门的路":deck==1&&!reversed?"观察铜钟后的分水轮与东岸水线":moving()?"浮桥升降中，请在岸上等候":"";
        if(!msg.isEmpty()){int w=max(300,msg.length()*19+52);g.box(p,640-w/2,621,w,52,dark,gold);g.label(p,msg,640,654,19,ice);}
        if(g.mapMode!=0){
            g.box(p,426,104,428,490,dark,gold);
            g.label(p,"北   /   已勘测的遗迹",640,139,19,gold);
            for(int i=0;i<decks.length;i++)if(visited[i]){
                Deck d=decks[i];
                if(d.type==3&&(turn!=0||sideways)||d.type==4&&(turn!=1||!sideways))continue;
                p.setColor(d.type==1&&water<1||d.type==2&&water>0?new Color(0x24516a):i==deck?ice:i<6||i>=12?MazeGame.DIM:gold);
                p.fillRect(497+(int)(d.l*24),156+(int)(d.t*24),(int)round((d.r-d.l)*24),(int)round((d.b-d.t)*24));
            }
            int x=497+(int)(24*g.x),y=156+(int)(24*g.y);
            p.setColor(Color.RED);p.fillOval(x-5,y-5,10,10);p.drawLine(x,y,x+(int)(16*cos(g.yaw)),y+(int)(16*sin(g.yaw)));
            g.label(p,"灰蓝  下层     金  上层     青  所在区",640,560,17,gold);
        }
    }
}




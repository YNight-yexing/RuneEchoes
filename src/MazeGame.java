import javax.swing.*;
import javax.sound.sampled.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.util.*;
import java.util.concurrent.*;
import static java.lang.Math.*;
import static java.awt.event.KeyEvent.*;

public class MazeGame extends JPanel {
    static final String[] LEVEL={"轻松","标准","困难"}, NAME={"符文石板","符文回响","符文导管","传送门"};
    static final int[] SIZE={15,21,31};
    static final long DEMO=20261222L;
    static final Color GOLD=new Color(0xeac282), ICE=new Color(0x74fff4), WHITE=new Color(0xe0eeef),
        DIM=new Color(0x94aebb), DARK=new Color(5,15,24,239);
    enum Mode { MENU, PLAY, PAUSE, PUZZLE, WIN }
    Mode mode=Mode.MENU;
    int level,n,start,mapMode,active,mx,my,hp,count,echoIndex,lastNote,flashKey;
    long seed;
    boolean demo,first=true,test;
    Random rng;
    int[] wall,dir,sites,tiles,pipes,sequence,initialTiles,initialPipes,route;
    boolean[] seen,done;
    Guard[] guards;
    double x,y,yaw,pitch,elapsed,inv,hurt,pulse,tip,notice,echo,flash;
    String message="";
    Set<Integer> keys=new HashSet<>();
    Robot robot;
    Cursor hidden;
    javax.swing.Timer timer;
    long previous;
    int cell(){return (int)y*n+(int)x;}
    double cx(int c){return c%n+.5;}
    double cy(int c){return c/n+.5;}
    double dist(int c){return hypot(cx(c)-x,cy(c)-y);}
    int degree(int c){int k=0;for(int d:dir)if(wall[c+d]==0)k++;return k;}
    boolean safe(int c){
        if(c==start)return true;
        for(int s:sites)if(s==c)return true;
        return abs(cx(c)-cx(sites[3]))+abs(cy(c)-cy(sites[3]))<=1;
    }
    // One-dimensional cell ids. BFS also supplies a distance field for guards.
    int[] bfs(int from,boolean avoid){
        int[] a=new int[n*n],q=new int[n*n];
        Arrays.fill(a,-1);a[from]=0;q[0]=from;
        int tail=1;
        for(int i=0;i<tail;i++)for(int d:dir){
            int v=q[i]+d;
            if(wall[v]==0&&a[v]<0&&(!avoid||!safe(v))){
                q[tail++]=v;a[v]=a[q[i]]+1;
            }
        }
        return a;
    }
    void generate(){
        n=SIZE[level]; start=n+1;dir=new int[]{-n,1,n,-1};
        wall=new int[n*n];Arrays.fill(wall,1);seen=new boolean[n*n];
        int[] stack=new int[n*n],opts=new int[4];
        // Avoid blocking a through passage with a solid altar on a rare low-branching roll.
        int leaves;
        do {
        Arrays.fill(wall,1);
        stack[0]=start;wall[start]=0;
        for(int top=0;top>=0;){
            int c=stack[top],k=0;
            for(int d:dir){
                int v=c+d;
                if(v%n>0&&v%n<n-1&&v/n>0&&v/n<n-1&&wall[v+d]==1)opts[k++]=d;
            }
            if(k==0){top--;continue;}
            int d=opts[rng.nextInt(k)];
            wall[c+d]=wall[c+2*d]=0;stack[++top]=c+2*d;
        }
        leaves=0;
        for(int i=start+1;i<n*n;i++)if(wall[i]==0&&degree(i)==1)leaves++;
        }while(leaves<4);
        sites=new int[4];
        int[] a=bfs(start,false),near=a.clone();
        for(int i=0;i<a.length;i++)if(a[i]>a[sites[3]])sites[3]=i;
        int prev=sites[3];
        for(int j=0;j<3;j++){
            int[] b=bfs(prev,false);int best=-1;
            for(int i=0;i<a.length;i++){
                near[i]=min(near[i],b[i]);
                if(near[i]<=0)continue;
                int score=near[i]+(degree(i)==1?n*n:0);
                if(score>best){best=score;sites[j]=i;}
            }
            prev=sites[j];
        }
        ArrayList<Integer> pool=new ArrayList<>();
        for(int i=0;i<a.length;i++)if(a[i]>=6&&!safe(i))pool.add(i);
        Collections.shuffle(pool,rng);
        guards=new Guard[1+2*level];
        for(int i=0;i<guards.length;i++)guards[i]=new Guard(pool.get(i));
    }
    void flip(int i){
        for(int j=0;j<9;j++)if(abs(i/3-j/3)+abs(i%3-j%3)<=1)tiles[j]^=1;
    }
    boolean lit(){for(int t:tiles)if(t==0)return false;return true;}
    static int rotate(int a){return (a<<1&15)|(a>>3);}
    // NESW masks. Flow requires matching ports on both sides.
    int flow(){
        int reach=1,old;
        int[] offset={-4,1,4,-1};
        do{
            old=reach;
            for(int i=0;i<16;i++)if((reach>>i&1)!=0)for(int k=0;k<4;k++){
                int j=i+offset[k];
                if(j>=0&&j<16&&abs(j%4-i%4)<=1&&(pipes[i]>>k&1)!=0&&(pipes[j]>>(k^2)&1)!=0)reach|=1<<j;
            }
        }while(old!=reach);
        return reach;
    }
    void puzzles(){
        tiles=new int[9];
        do{
            Arrays.fill(tiles,1);
            for(int i=6+rng.nextInt(4);i>0;i--)flip(rng.nextInt(9));
        }while(lit());
        initialTiles=tiles.clone();
        do{sequence=rng.ints(4,0,4).toArray();}while(Arrays.stream(sequence).distinct().count()<2);
        route=new int[16];
        for(int i=0;i!=15;){
            boolean right=i/4==3||(i%4!=3&&rng.nextBoolean());
            route[i]|=right?2:4;i+=right?1:4;route[i]|=right?8:1;
        }
        pipes=route.clone();
        for(int i=0;i<16;i++)if(pipes[i]==0)pipes[i]=new int[]{1,3,5,7}[rng.nextInt(4)];
        do{
            for(int i=0;i<16;i++)for(int j=rng.nextInt(4);j>0;j--)pipes[i]=rotate(pipes[i]);
        }while(flow()>=32768);
        initialPipes=pipes.clone();echoIndex=0;flash=0;
    }
    void begin(int difficulty,long value){
        seed=value;level=difficulty;rng=new Random(seed);
        generate();puzzles();done=new boolean[3];count=mapMode=0;
        elapsed=notice=hurt=pulse=0;respawn();inv=0;
        tip=first?7:0;first=false;change(Mode.PLAY);
    }
    void respawn(){
        x=y=1.5;hp=3;inv=1;pitch=0;yaw=wall[start+1]==0?0:PI/2;seen[start]=true;
        for(Guard g:guards)g.reset();
    }
    boolean clear(double ax,double ay,double bx,double by){
        int steps=(int)(hypot(bx-ax,by-ay)*40)+1;
        for(int i=1;i<steps;i++)if(wall[(int)(ay+(by-ay)*i/steps)*n+(int)(ax+(bx-ax)*i/steps)]!=0)return false;
        return true;
    }
    boolean free(double a,double b){
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)
            if(wall[(int)(b+j*.22)*n+(int)(a+i*.22)]!=0)return false;
        for(int i=0;i<4;i++)if((i<3||count<3)&&hypot(a-cx(sites[i]),b-cy(sites[i]))<.35)return false;
        return true;
    }
    int target(){
        int best=3;
        for(int i=0;i<3;i++)if(!done[i]&&(best==3||dist(sites[i])<dist(sites[best])))best=i;
        return best;
    }
    int facing(){
        for(int i=0;i<4;i++){
            int c=sites[i];double r=dist(c);
            if(r<1.5&&(r<.32||(cx(c)-x)*cos(yaw)+(cy(c)-y)*sin(yaw)>.58*r)&&clear(x,y,cx(c),cy(c)))return i;
        }
        return -1;
    }
    void interact(){
        int i=facing();if(i<0)return;
        if(i==3){if(count==3){change(Mode.WIN);sound(5);}return;}
        seen[sites[i]]=true;
        if(done[i])return;
        active=i;if(i==1)replay(.35,false);
        change(Mode.PUZZLE);
    }
    void replay(double delay,boolean reset){
        echoError=delay>.6;echo=-delay;lastNote=-1;flash=0;if(reset)echoIndex=0;
    }
    void say(String s){message=s;notice=2.6;}
    void solve(){
        if(done[active])return;
        done[active]=true;count++;sound(4);say("机关解开！获得符文");change(Mode.PLAY);
    }
    void pick(int i){
        if(active==0){flip(i);sound(0);if(lit())solve();}
        else if(active==2){pipes[i]=rotate(pipes[i]);sound(0);if(flow()>=32768)solve();}
        else if(echo>=2.68){
            sound(6+i);flashKey=i;flash=.22;
            if(sequence[echoIndex]!=i)replay(.7,true);
            else if(++echoIndex==4)solve();
        }
    }
    class Guard{
        int spawn,at,to,back,hits;
        double a,b,stun,chase,cool;
        Guard(int c){spawn=c;reset();}
        void reset(){at=to=spawn;back=-1;a=cx(at);b=cy(at);stun=chase=cool=0;}
        double range(){return hypot(a-x,b-y);}
        void step(double dt){
            if(hits>=2)return;
            stun-=dt;cool-=dt;chase-=dt;if(stun>0)return;
            double r=range();
            if(safe(cell()))chase=0;
            else if(r<1.8||(r<=6&&((int)a==(int)x||(int)b==(int)y)&&clear(a,b,x,y)))chase=4;
            if(r<.7&&inv<=0&&cool<=0&&!safe(cell())&&clear(a,b,x,y)){
                sound(3);hp--;inv=1;cool=1.2;hurt=.4;
                if(hp==0){respawn();say("你被守卫拖回了入口");return;}
            }
            double dx=cx(to)-a,dy=cy(to)-b,len=hypot(dx,dy),v=dt*(chase>0?1.46:.84);
            if(len>v){a+=dx*v/len;b+=dy*v/len;return;}
            a=cx(to);b=cy(to);if(to!=at)back=at;at=to;
            int[] path=chase>0?bfs(cell(),true):null;
            if(path!=null&&path[at]==0)return;
            int k=0;
            for(int d:dir){
                int j=at+d;if(wall[j]!=0||safe(j))continue;
                if(path!=null&&path[at]>0){if(path[j]==path[at]-1){to=j;return;}}
                else if(j!=back&&rng.nextInt(++k)==0)to=j;
            }
            if(to==at&&back>=0)to=back;
        }
        void push(){
            hits++;stun=1.5;sound(2);
            // Knock back along the current corridor, preserving the next waypoint.
            int dest=hypot(cx(at)-x,cy(at)-y)>hypot(cx(to)-x,cy(to)-y)?at:to;
            if(at==to){
                double best=range();
                for(int d:dir)if(wall[at+d]==0&&!safe(at+d)&&dist(at+d)>best){best=dist(at+d);dest=at+d;}
                to=dest;
            }
            double dx=cx(dest)-a,dy=cy(dest)-b,f=min(1,.43/max(.001,hypot(dx,dy)));
            a+=dx*f;b+=dy*f;
        }
    }
    void fire(){
        if(pulse>0)return;
        pulse=.5;sound(1);
        for(Guard g:guards)if(g.hits<2&&g.range()<=2.2&&(g.a-x)*cos(yaw)+(g.b-y)*sin(yaw)>=.819*g.range()&&clear(x,y,g.a,g.b))g.push();
    }
    int key(int k){return keys.contains(k)?1:0;}
    void tick(double dt){
        if(mode==Mode.PUZZLE&&active==1){
            echo+=dt;flash-=dt;
            int i=(int)(echo/.67);
            if(echo>=0&&i<4&&i!=lastNote){sound(6+sequence[i]);lastNote=i;}
        }
        if(mode!=Mode.PLAY)return;
        elapsed+=dt;inv-=dt;hurt-=dt;pulse-=dt;notice-=dt;tip-=dt;
        yaw+=(key(VK_RIGHT)-key(VK_LEFT))*dt*2;
        double u=key(VK_W)-key(VK_S),v=key(VK_D)-key(VK_A);
        double speed=(key(VK_SHIFT)>0?4.2:2.8)*dt/max(1,hypot(u,v));
        double ax=x+(cos(yaw)*u-sin(yaw)*v)*speed,by=y+(sin(yaw)*u+cos(yaw)*v)*speed;
        if(free(ax,y))x=ax;if(free(x,by))y=by;
        seen[cell()]=true;
        if(cell()==start||cell()==sites[0]||cell()==sites[1]||cell()==sites[2])hp=3;
        for(Guard g:guards)g.step(dt);
    }
    // Pixel art and software projection
    static BufferedImage image(int w,int h){return new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);}
    static int[] pixels(BufferedImage b){return ((DataBufferInt)b.getRaster().getDataBuffer()).getData();}
    static int rgb(int r,int g,int b){return 0xff000000|min(255,max(0,r))<<16|min(255,max(0,g))<<8|min(255,max(0,b));}
    static void poly(Graphics2D g,boolean fill,int... p){
        Polygon q=new Polygon();for(int i=0;i<p.length;i+=2)q.addPoint(p[i],p[i+1]);
        if(fill)g.fill(q);else g.draw(q);
    }
    static void diamond(Graphics2D g,int x,int y,int r,boolean fill){poly(g,fill,x,y-r,x+r,y,x,y+r,x-r,y);}
    static void glow(Graphics2D g,int x,int y,int r,Color c){
        g.setPaint(new RadialGradientPaint(x,y,r,new float[]{0,1},new Color[]{c,new Color(c.getRGB()&0xffffff,true)}));
        g.fillOval(x-r,y-r,2*r,2*r);
    }
    static void rune(Graphics2D g,int x,int y,int r,int id,Color c){
        g.setColor(c);g.setStroke(new BasicStroke(max(1,r/7f)));
        int h=r/2;
        switch(id%4){
            case 0 -> {diamond(g,x,y,r,false);g.drawLine(x,y-r-h/2,x,y+r+h/2);g.drawLine(x-h,y,x+h,y);}
            case 1 -> {g.drawOval(x-r,y-r,2*r,2*r);diamond(g,x,y,h,true);g.drawLine(x,y-r,x,y+r);}
            case 2 -> {poly(g,false,x,y-r,x+r,y+h,x-r,y+h);g.drawLine(x,y,x,y+r);}
            case 3 -> {g.drawLine(x-r,y,x+r,y);g.drawLine(x,y-r,x,y+r);diamond(g,x,y,h,false);}
        }
        g.setStroke(new BasicStroke(1));
    }
    BufferedImage screen=image(640,360),stone=image(64,64),magic=image(64,64),menu=image(640,360);
    BufferedImage[] sprites=new BufferedImage[10];
    double[] z=new double[640];
    int[] edge=new int[640*360];
    void art(){
        Random r=new Random(37);
        for(int j=0;j<360;j++)for(int i=0;i<640;i++)edge[j*640+i]=(int)(72*pow((i-320)/320.,2)+62*pow((j-180)/180.,2));
        for(int j=0;j<64;j++)for(int i=0;i<64;i++){
            int u=(i+16*(j/16%2))%32,v=j%16;
            double grain=sin(i*.44+j*.16)+cos(j*.73-i*.21)+cos(i*.9+j*.4);
            int t=65+(int)(grain*4)+r.nextInt(17)-8+(v==1||u==1?19:v==15||u==31?-20:0)+((j/16*7+(i+16*(j/16%2))/32*11)%17);
            if(v==0||u==0||((v==1||v==15)&&(u==1||u==31)))t=23+r.nextInt(11);
            int moss=grain>1.4?12:0;
            stone.setRGB(i,j,rgb(t*7/10,t+moss,t+8-moss));
        }
        Graphics2D g=magic.createGraphics();g.drawImage(stone,0,0,null);
        glow(g,32,32,31,new Color(0,255,228,155));rune(g,32,32,15,0,ICE);g.dispose();
        for(int i=0;i<10;i++){
            sprites[i]=image(96,96);g=sprites[i].createGraphics();
            Color c=i%2==0?ICE:GOLD;
            g.setColor(new Color(0,0,0,145));g.fillOval(12,85,72,10);
            if(i<6){
                for(int j=0;j<5;j++){
                    int w=new int[]{34,26,16,21,29}[j],h=new int[]{85,79,60,55,50}[j];
                    g.setColor(new Color(0x162635));g.fillRect(48-w,h,2*w,j==2?19:6);
                    g.setColor(j%2==0?GOLD:c);g.drawLine(48-w,h,47+w,h);
                    g.setColor(new Color(0x42616b));g.fillRect(49-w,h+1,w-1,j==2?18:4);
                }
                rune(g,48,69,6,0,c);
                glow(g,48,30,37,new Color(c.getRed(),c.getGreen(),c.getBlue(),150));
                rune(g,48,29,15,i/2,c);
                for(int j=0;j<16;j++)g.fillRect(18+r.nextInt(60),r.nextInt(54),1,2);
            }else if(i<8){
                g.setColor(new Color(0x05121d));g.fillOval(9,9,78,82);
                glow(g,48,49,47,i==7?ICE:new Color(0x653c27));
                for(int j=0;j<3;j++){g.setColor(j==1?GOLD:c);g.drawOval(6+j*4,6+j*4,84-j*8,84-j*8);}
                for(int j=0;j<12;j++)rune(g,48+(int)(38*cos(j*PI/6)),48+(int)(38*sin(j*PI/6)),3,j,GOLD);
                rune(g,48,48,17,0,i==7?Color.WHITE:GOLD);
            }else{
                c=i==8?new Color(0xff5935):ICE;
                glow(g,48,40,43,new Color(c.getRed(),c.getGreen(),c.getBlue(),110));
                g.setColor(new Color(0x101323));poly(g,true,20,85,29,48,17,36,33,30,39,13,48,6,57,13,63,30,79,36,67,48,76,85,57,75,48,90,39,75);
                g.setColor(new Color(0x45526a));poly(g,true,48,7,33,32,18,36,30,44,23,78,44,40,36,32);
                g.setColor(GOLD);poly(g,false,31,32,48,44,65,32,48,57);
                g.setColor(c);poly(g,true,38,24,46,26,46,30,40,28);poly(g,true,58,24,50,26,50,30,56,28);
                rune(g,48,56,8,0,c);glow(g,48,26,12,c);
            }
            g.dispose();
        }
        backdrop();
    }
    record Sprite(double a,double b,int id,double depth){}
    void render(){
        double dx=cos(yaw),dy=sin(yaw);
        int horizon=180+(int)pitch;
        int[] buf=pixels(screen),base=pixels(stone),lit=pixels(magic);
        for(int j=0;j<360;j++){
            double d=246./max(1,abs(j-horizon));
            double a=x+d*(dx+dy*320/493.),b=y+d*(dy-dx*320/493.);
            int light=(int)((j>horizon?177:91)/(1+.24*d));
            for(int i=0;i<640;i++,a-=dy*d/493,b+=dx*d/493){
                int t=base[((int)(b*32)&63)*64+((int)(a*32)&63)]>>8&255;
                int l=t*light>>8;buf[j*640+i]=rgb(l*2/3+4,l+10,l+18);
            }
        }
        for(int i=0;i<640;i++){
            double f=(i-320)/493.,rx=dx-dy*f,ry=dy+dx*f;
            int sx=rx<0?-1:1,sy=ry<0?-1:1,c=cell();
            double ux=1/max(1e-10,abs(rx)),uy=1/max(1e-10,abs(ry));
            double tx=ux*(sx<0?x-(int)x:1-x+(int)x),ty=uy*(sy<0?y-(int)y:1-y+(int)y),d;
            boolean side;
            do{
                side=tx>ty;
                if(side){d=ty;ty+=uy;c+=sy*n;}else{d=tx;tx+=ux;c+=sx;}
            }while(wall[c]==0);
            z[i]=d;
            int[] tex=base;
            for(int s:sites)if(abs(cx(c)-cx(s))+abs(cy(c)-cy(s))==1)tex=lit;
            int u=(int)((side?x+d*rx:y+d*ry)*64)&63;
            double h=493/d;
            int light=(int)((side?223:278)/(1+.16*d+.024*d*d));
            for(int j=max(0,(int)(horizon-h/2));j<min(360,horizon+h/2);j++){
                int v=max(0,min(63,(int)(32+(j-horizon)*64/h)));
                int p=tex[v*64+u],l=light*(v<4||v>59?75:100)/100;
                buf[j*640+i]=rgb(4+((p>>16&255)*l>>8),11+((p>>8&255)*l>>8),17+((p&255)*l>>8));
            }
        }
        ArrayList<Sprite> list=new ArrayList<>();
        for(int i=0;i<4;i++){
            int s=sites[i];list.add(new Sprite(cx(s),cy(s),2*i+((i==3?count==3:done[i])?1:0),(cx(s)-x)*dx+(cy(s)-y)*dy));
        }
        for(Guard g:guards)if(g.hits<2)list.add(new Sprite(g.a,g.b,g.stun>0&&(int)(g.stun*9)%2==0?9:8,(g.a-x)*dx+(g.b-y)*dy));
        list.sort(Comparator.comparingDouble(Sprite::depth).reversed());
        for(Sprite s:list){
            double d=s.depth;if(d<.09)continue;
            double mid=320+493*((s.b-y)*dx-(s.a-x)*dy)/d,h=493/d*(s.id<6?.72:.96),top=horizon+246/d-h;
            int[] src=pixels(sprites[s.id]);
            for(int i=max(0,(int)(mid-h/2));i<min(640,mid+h/2);i++)if(d<z[i]){
                int u=max(0,(int)((i-mid)*96/h+48));
                for(int j=max(0,(int)top);j<min(360,top+h);j++){
                    int p=src[min(9215,max(0,(int)((j-top)*96/h))*96+u)],alpha=p>>>24;
                    if(alpha==0)continue;
                    int k=j*640+i,q=buf[k],b=256-alpha;
                    buf[k]=0xff000000|((((p&0xff00ff)*alpha+(q&0xff00ff)*b)>>>8)&0xff00ff)|((((p&65280)*alpha+(q&65280)*b)>>8)&65280);
                }
            }
        }
        double red=max(0,hurt*3),blue=max(0,(pulse-.24)*3);
        for(int k=0;k<buf.length;k++){
            int p=buf[k],e=edge[k],l=255-e;
            buf[k]=rgb(((p>>16&255)*l>>8)+(int)(e*red),((p>>8&255)*l>>8)+(int)((42+e)*blue),((p&255)*l>>8)+(int)((45+e)*blue));
        }
    }
    void backdrop(){
        Graphics2D g=menu.createGraphics();
        for(int i=0;i<640;i+=64)for(int j=0;j<360;j+=64)g.drawImage(stone,i,j,null);
        g.setColor(new Color(1,10,19,196));g.fillRect(0,0,640,360);
        Random r=new Random(52);
        g.translate(187,158);
        g.setColor(new Color(0x030f19));g.fillRoundRect(-131,-136,262,370,262,262);
        for(int k=0;k<2;k++){
            Graphics2D b=(Graphics2D)g.create();
            int R=135+k*23;
            for(int j=0;j<32;j++){
                b.setPaint(new TexturePaint(stone,new Rectangle(0,0,96,96)));
                b.fillRect(-14,-R-20,28,20);
                b.setColor(new Color(4,14,24,155+r.nextInt(65)));b.fillRect(-14,-R-20,28,20);
                b.setColor(new Color(0x486170));b.drawLine(-13,-R,13,-R);
                b.rotate(PI/16);
            }b.dispose();
        }
        for(int side:new int[]{-1,1}){
            int a=side*148;
            for(int j=-15;j<145;j+=32){
                g.drawImage(stone,a-19,j,38,32,null);g.setColor(new Color(2,13,19,164));g.fillRect(a-19,j,38,32);
                g.setColor(new Color(0x94744a));g.drawLine(a-19,j,a+18,j);
            }
            g.setColor(GOLD);poly(g,true,a-7,25,a,3,a+6,25,a,34);glow(g,a,21,50,new Color(255,154,50,116));
        }
        glow(g,0,4,149,new Color(0,178,197,165));
        for(int j=0;j<6;j++){
            int rad=new int[]{70,73,91,94,114,115}[j];
            g.setColor(j==2?GOLD:new Color(84,236,237,184-j*24));g.drawOval(-rad,-rad,rad*2,rad*2);
        }
        for(int j=0;j<24;j++){
            rune(g,0,-82,5,j,j%3==0?GOLD:ICE);g.drawLine(0,-97,0,-106);g.rotate(PI/12);
        }
        g.setColor(new Color(0x4eb3bb));diamond(g,0,0,69,false);diamond(g,0,0,58,false);
        glow(g,0,0,62,new Color(0,255,230,155));rune(g,0,0,37,0,ICE);
        for(int j=0;j<9;j++){
            int w=61+j*17,h=110+j*7+j*j/2;
            g.setColor(new Color(0x07131e));g.fillRect(-w,h,w*2,20);
            g.setColor(new Color(0x345463));g.drawLine(-w,h,w,h);
            g.setColor(new Color(0x318894));g.drawLine(-30-j*2,h,30+j*2,h);
        }
        for(int j=0;j<245;j++){
            g.setColor(j%4==0?GOLD:new Color(64,220,226,115));g.fillRect(r.nextInt(330)-165,r.nextInt(340)-150,1,1+r.nextInt(2));
        }
        g.translate(-187,-158);
        g.setPaint(new GradientPaint(305,0,new Color(2,10,18,0),427,0,new Color(2,10,18,239)));g.fillRect(0,0,640,360);
        g.dispose();
    }
    static final String FONT=new Font("Microsoft YaHei",0,18).canDisplay('深')?"Microsoft YaHei":"SansSerif";
    void label(Graphics2D g,String s,int x,int y,int size,Color c){
        g.setFont(new Font(FONT,size>=30?1:0,size));g.setColor(c);g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);
    }
    boolean over(int a,int b,int w,int h){return mx>=a&&my>=b&&mx<a+w&&my<b+h;}
    void box(Graphics2D g,int a,int b,int w,int h,Color fill,Color line){
        g.setColor(fill);g.fillRect(a,b,w,h);g.setColor(line);g.drawRect(a,b,w,h);
    }
    record Button(Rectangle area,Runnable action){}
    ArrayList<Button> buttons=new ArrayList<>();
    void button(Graphics2D g,int x,int y,int w,String title,Runnable action){
        boolean hot=over(x,y,w,54);
        box(g,x,y,w,54,hot?new Color(0x174151):new Color(0x0b1e2b),hot?ICE:new Color(0x967a51));
        g.setColor(hot?ICE:GOLD);diamond(g,x+18,y+27,5,hot);diamond(g,x+w-18,y+27,5,hot);
        label(g,title,x+w/2,y+34,19,hot?ICE:WHITE);
        buttons.add(new Button(new Rectangle(x,y,w,54),action));
    }
    void title(Graphics2D g){
        g.drawImage(menu,0,0,1280,720,null);
        g.setColor(new Color(0x92794f));g.drawRect(20,20,1239,679);
        for(int a:new int[]{20,1259})for(int b:new int[]{20,699})diamond(g,a,b,6,true);
        label(g,"深廊：符文回响",982,139,54,WHITE);
        label(g,"R U N E    E C H O E S",982,183,21,GOLD);
        label(g,"解开三座祭坛，寻回失落的符文",982,237,18,ICE);
        for(int i=0;i<3;i++){
            int j=i;
            button(g,788,275+i*70,388,LEVEL[i]+"     "+SIZE[i]+" × "+SIZE[i]+"     "+(1+i*2)+" 名守卫",()->begin(j,demo?DEMO:System.currentTimeMillis()));
        }
        box(g,858,498,18,18,demo?ICE:DARK,GOLD);
        label(g,"固定演示种子   20261222",1001,514,17,over(840,485,292,48)?ICE:DIM);
        buttons.add(new Button(new Rectangle(840,485,292,48),()->demo=!demo));
        label(g,"WASD 移动   ·   鼠标环视   ·   Shift 冲刺",982,586,17,WHITE);
        label(g,"F 交互   ·   左键脉冲   ·   M 地图   ·   Esc 暂停",982,622,17,DIM);
    }
    void overlay(Graphics2D g){
        g.setColor(new Color(0,5,12,153));g.fillRect(0,0,1280,720);
        box(g,260,60,760,600,DARK,GOLD);g.setColor(new Color(0x445150));g.drawRect(267,67,746,586);
        for(int a:new int[]{260,1020})for(int b:new int[]{60,660})rune(g,a,b,9,0,GOLD);
        if(mode==Mode.PUZZLE){panel(g);return;}
        boolean win=mode==Mode.WIN;
        rune(g,640,137,26,0,win?GOLD:ICE);
        label(g,win?"你已带着三枚符文离开深廊":"游戏暂停",640,223,36,WHITE);
        label(g,LEVEL[level]+"    ·    用时 "+(int)elapsed/60+" 分 "+(int)elapsed%60+" 秒    ·    种子 "+seed,640,271,18,GOLD);
        if(!win)button(g,470,307,340,"继续游戏",()->change(Mode.PLAY));
        button(g,470,382,340,win?"同种子重玩":"同种子重新开始",()->begin(level,seed));
        button(g,470,457,340,win?"新种子重玩":"新种子重新开始",()->begin(level,System.currentTimeMillis()));
        button(g,470,532,340,"返回主菜单",()->change(Mode.MENU));
    }
    void resetPuzzle(){
        if(active==0)tiles=initialTiles.clone();
        else if(active==1)replay(.35,true);
        else pipes=initialPipes.clone();
    }
    void panel(Graphics2D g){
        label(g,NAME[active],640,125,34,GOLD);
        label(g,new String[]{"点击石板翻转自身和上下左右邻板，点亮全部九块。","观察四次闪光，再依次点击对应的符文柱。","点击导管顺时针旋转，让左上角的光流入右下角。"}[active],640,167,19,WHITE);
        int flow=flow();
        for(int i=0;i<(active==1?4:active==0?9:16);i++){
            int k=i,w=active==0?112:active==1?144:88,cols=active==0?3:4;
            int a=640-cols*w/2+i%cols*w,b=(active==1?232:200)+i/cols*w,h=active==1?192:w;
            boolean on=active==0?tiles[i]!=0:active==2?(flow>>i&1)!=0:
                (echo>=0&&echo<2.68&&echo%.67<.45&&sequence[min(3,(int)(echo/.67))]==i)||(flash>0&&flashKey==i);
            int u=a+w/2,v=b+h/2;
            box(g,a+3,b+3,w-6,h-6,on?new Color(0x11616b):new Color(0x142634),over(a,b,w,h)?GOLD:on?ICE:new Color(0x405364));
            if(on)glow(g,u,v,w/2,new Color(0,247,236,100));
            if(active!=2)rune(g,u,v,active==1?34:24,active==1?i:i%4,on?WHITE:active==1?DIM:new Color(0x536978));
            else{
                g.setColor(on?ICE:new Color(0x697d8b));g.setStroke(new BasicStroke(10));
                for(int j=0;j<4;j++)if((pipes[i]>>j&1)!=0)g.drawLine(u,v,u+new int[]{0,40,0,-40}[j],v+new int[]{-40,0,40,0}[j]);
                g.fillOval(u-9,v-9,18,18);g.setStroke(new BasicStroke(2));
                if(i==0||i==15){g.setColor(GOLD);g.drawOval(u-16,v-16,32,32);}
                g.setStroke(new BasicStroke(1));
            }
            buttons.add(new Button(new Rectangle(a,b,w,h),()->pick(k)));
        }
        if(active==1){
            for(int i=0;i<4;i++){g.setColor(i<echoIndex?ICE:GOLD);diamond(g,580+40*i,464,8,i<echoIndex);}
            label(g,echo<0&&echoError?"序列错误，重新观察":echo<2.68?"请观察…":"请按顺序点击",640,524,21,ICE);
            button(g,550,576,180,"重播序列",()->replay(.35,true));
        }
        button(g,337,576,170,"重置",this::resetPuzzle);
        button(g,773,576,170,"返回",()->change(Mode.PLAY));
    }
    boolean echoError;
    void map(Graphics2D g){
        int size=mapMode==0?160:560,u=mapMode==0?1168:640,v=mapMode==0?108:360;
        int s=(int)(size*.71/n),left=u-n*s/2,top=v-n*s/2;
        g.setColor(new Color(1,11,19,221));g.fillOval(u-size/2,v-size/2,size,size);
        g.setColor(GOLD);g.drawOval(u-size/2,v-size/2,size,size);
        g.setColor(DIM);
        for(int i=0;i<n*n;i++)if(seen[i])g.fillRect(left+i%n*s,top+i/n*s,s,s);
        for(int i=0;i<4;i++){
            int c=sites[i];if(i==3?count<3:!seen[c])continue;
            g.setColor(i==3||done[i]?GOLD:ICE);diamond(g,left+(int)(cx(c)*s),top+(int)(cy(c)*s),max(4,s/2),true);
        }
        Graphics2D a=(Graphics2D)g.create();a.translate(left+x*s,top+y*s);a.rotate(yaw);
        a.setColor(ICE);poly(a,true,9,0,-6,-6,-3,0,-6,6);a.setColor(Color.BLACK);poly(a,false,9,0,-6,-6,-3,0,-6,6);a.dispose();
    }
    void hud(Graphics2D g){
        g.setColor(WHITE);g.drawLine(633,360,647,360);g.drawLine(640,353,640,367);
        box(g,22,22,245,65,new Color(4,14,24,191),new Color(0x846e4b));
        label(g,"符文  "+count+" / 3     ·     "+LEVEL[level],144,49,19,GOLD);label(g,"种子  "+seed,144,74,15,DIM);
        for(int i=0;i<3;i++){
            int a=51+i*47;
            g.setColor(i<hp?new Color(0xef5056):new Color(0x473645));
            int[] heart={a,631,a-16,615,a-16,605,a-10,600,a-5,600,a,605,a+5,600,a+10,600,a+16,605,a+16,615};
            poly(g,true,heart);if(inv>0){g.setColor(GOLD);poly(g,false,heart);}
            box(g,a-19,648,38,38,DARK,done[i]?GOLD:DIM);rune(g,a,667,11,i,done[i]?ICE:new Color(0x435862));
        }
        int t=target(),c=sites[t];
        Graphics2D a=(Graphics2D)g.create();a.translate(640,49);a.rotate(atan2(cy(c)-y,cx(c)-x)-yaw);
        a.setColor(DARK);a.fillOval(-26,-26,52,52);a.setColor(GOLD);a.drawOval(-26,-26,52,52);
        a.setColor(ICE);poly(a,true,0,-20,11,13,0,7,-11,13);a.dispose();
        label(g,NAME[t],640,100,16,WHITE);
        int i=facing();
        String msg=i<0?"":i==3?(count==3?"[F] 进入传送门":"还需 "+(3-count)+" 枚符文"):done[i]?"已解封":"[F] 启动符文机关";
        if(notice>0)msg=message;
        if(!msg.isEmpty()){box(g,465,612,350,54,DARK,GOLD);label(g,msg,640,647,21,ICE);}
        if(tip>0){
            box(g,358,450,564,110,DARK,GOLD);
            label(g,"WASD 移动    鼠标环视    Shift 冲刺    F 交互",640,483,18,WHITE);
            label(g,"左键脉冲命中两次可驱散守卫    M 地图    Esc 暂停",640,516,17,ICE);
            label(g,"按任意键关闭提示",640,544,14,DIM);
        }
        if(mapMode!=2)map(g);
    }
    protected void paintComponent(Graphics raw){
        Graphics2D g=(Graphics2D)raw.create();g.scale(getWidth()/1280.,getHeight()/720.);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        buttons.clear();
        if(mode==Mode.MENU)title(g);
        else{render();g.drawImage(screen,0,0,1280,720,null);if(mode==Mode.PLAY)hud(g);else overlay(g);}
        g.dispose();
    }
    // Audio work runs off the Swing event thread.
    ExecutorService audio=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r);t.setDaemon(true);return t;});
    Set<SourceDataLine> lines=ConcurrentHashMap.newKeySet();
    void sound(int id){
        if(test||audio.isShutdown())return;
        audio.execute(()->{
            try(SourceDataLine line=AudioSystem.getSourceDataLine(new AudioFormat(22050,16,1,true,false))){
                lines.add(line);
                try{
                    double[] freq={270,160,110,90,440,523,330,415,494,659};
                    int len=id==5?26000:id==4?14000:id==0?2300:6500;
                    byte[] data=new byte[len*2];double phase=0;
                    for(int j=0;j<len;j++){
                        double p=j/(double)len,f=freq[id];
                        if(id==4||id==5)f*=new double[]{1,1.25,1.5,2}[(int)(p*4)];
                        if(id>0&&id<4)f*=2.1-1.65*p;
                        phase+=2*PI*f/22050;
                        int v=(int)(4800*min(1,j/160.)*pow(1-p,1.5)*(sin(phase)+.28*sin(phase*2.01)+(id==3?.6*sin(phase*.74):0)));
                        data[2*j]=(byte)v;data[2*j+1]=(byte)(v>>8);
                    }
                    line.open(new AudioFormat(22050,16,1,true,false));line.start();line.write(data,0,data.length);line.drain();
                }finally{lines.remove(line);}
            }catch(Exception ignored){}
        });
    }
    void change(Mode next){
        mode=next;keys.clear();buttons.clear();
        if(test)return;
        boolean play=mode==Mode.PLAY;
        setCursor(play&&robot!=null?hidden:Cursor.getDefaultCursor());
        if(play){requestFocusInWindow();center();}
        repaint();
    }
    int lastX,lastY;
    void center(){
        lastX=getWidth()/2;lastY=getHeight()/2;
        try{if(robot!=null&&isShowing()){
            Point p=getLocationOnScreen();robot.mouseMove(p.x+lastX,p.y+lastY);
        }}catch(Exception ignored){robot=null;setCursor(Cursor.getDefaultCursor());}
    }
    void moveMouse(MouseEvent e){
        mx=e.getX()*1280/max(1,getWidth());my=e.getY()*720/max(1,getHeight());
        if(mode!=Mode.PLAY)return;
        int dx=e.getX()-lastX,dy=e.getY()-lastY;
        if(dx==0&&dy==0)return;
        if(abs(dx)<=1&&abs(dy)<=1&&robot!=null&&abs(e.getX()-getWidth()/2)<=1&&abs(e.getY()-getHeight()/2)<=1)return;
        yaw+=dx*.0022;pitch=max(-145,min(145,pitch-dy*1.08));
        lastX=e.getX();lastY=e.getY();
        if(robot!=null)center();
    }
    void press(int k){
        if(!keys.add(k))return;
        tip=0;
        if(k==VK_ESCAPE){
            if(mode==Mode.PLAY)change(Mode.PAUSE);
            else if(mode==Mode.PAUSE||mode==Mode.PUZZLE)change(Mode.PLAY);
            keys.add(k);
        }else if(mode==Mode.PLAY){
            if(k==VK_M)mapMode=(mapMode+1)%3;
            if(k==VK_F)interact();
        }
    }
    MazeGame(boolean testing){
        test=testing;setPreferredSize(new Dimension(1280,720));setFocusable(true);art();
        if(test)return;
        try{
            hidden=Toolkit.getDefaultToolkit().createCustomCursor(image(16,16),new Point(),"hidden");
            robot=new Robot();
        }catch(Exception ignored){robot=null;}
        addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){press(e.getKeyCode());}
            public void keyReleased(KeyEvent e){keys.remove(e.getKeyCode());}
        });
        MouseAdapter mouse=new MouseAdapter(){
            public void mouseMoved(MouseEvent e){moveMouse(e);}
            public void mouseDragged(MouseEvent e){moveMouse(e);}
            public void mousePressed(MouseEvent e){
                requestFocusInWindow();if(!SwingUtilities.isLeftMouseButton(e))return;
                if(mode==Mode.PLAY){tip=0;fire();return;}
                moveMouse(e);
                for(Button b:buttons)if(b.area.contains(mx,my)){b.action.run();break;}
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter(){
            public void focusLost(FocusEvent e){keys.clear();if(mode==Mode.PLAY)change(Mode.PAUSE);}
        });
        previous=System.nanoTime();
        timer=new javax.swing.Timer(16,e->{
            long now=System.nanoTime();tick(min(.05,(now-previous)*1e-9));previous=now;repaint();
        });
    }
    public static void main(String[] args){
        SwingUtilities.invokeLater(()->{
            JFrame frame=new JFrame("深廊：符文回响");
            MazeGame game=new MazeGame(false);
            frame.setContentPane(game);frame.setResizable(false);frame.pack();
            frame.setLocationRelativeTo(null);frame.setIconImage(game.sprites[7]);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter(){
                public void windowClosing(WindowEvent e){
                    game.timer.stop();game.audio.shutdownNow();
                    for(SourceDataLine l:game.lines)try{l.close();}catch(Exception ignored){}
                }
            });
            frame.setVisible(true);game.requestFocusInWindow();game.timer.start();
        });
    }
}

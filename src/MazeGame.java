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
    enum Mode { MENU, PLAY, PAUSE, PUZZLE, WIN, GUIDE }
    Mode mode=Mode.MENU;
    int level,n,start,mapMode,active,mx,my,hp,count,echoIndex,lastNote,flashKey;
    long seed;
    boolean demo,first=true,test;
    Random rng;
    int[] wall,dir,sites,tiles,pipes,sequence,initialTiles,initialPipes,route;
    boolean[] seen,done;
    Guard[] guards;
    double x,y,yaw,pitch,elapsed,inv,hurt,pulse,notice,echo,flash;
    String message="";
    Set<Integer> keys=new HashSet<>();
    Robot robot;
    Cursor hidden;
    javax.swing.Timer timer;
    long previous,lastMenuFrame;
    int cell(){return (int)y*n+(int)x;}
    double cx(int c){return c%n+.5;}
    double cy(int c){return c/n+.5;}
    double dist(int c){return hypot(cx(c)-x,cy(c)-y);}
    int degree(int c){int k=0;for(int d:dir)if(wall[c+d]==0)k++;return k;}
    boolean safe(int c){
        if(weave!=null)return weave.safe(c);
        if(maze!=null)return maze.safe(c);
        if(c==start||room(c)>=0)return true;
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
    boolean generate(){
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
        int[] a=bfs(start,false);
        for(int i=0;i<a.length;i++)if(a[i]>a[sites[3]])sites[3]=i;
        int last=a[sites[3]],path[]=new int[last+1];path[last]=sites[3];
        for(int j=last;j>0;j--)for(int d:dir)if(a[path[j]+d]==j-1){path[j-1]=path[j]+d;break;}
        // Choose room centres in travel order, then carve their interiors.
        int prev=0;
        for(int r=0;r<3;r++){
            int best=-1;double score=1e9;
            outer:for(int j=prev+3;j<=last-3;j++){
                int c=path[j],u=c%n,v=c/n;
                if(u<2||v<2||u>=n-2||v>=n-2||span(c,start)<3||span(c,sites[3])<3)continue;
                for(int k=0;k<r;k++)if(span(c,sites[k])<4)continue outer;
                double cost=r==2?abs(j-last+4):abs(j-last*(.23+.335*r));
                if(cost<score){score=cost;best=j;}
            }
            if(best<0||r==2&&last-best>9)return false;
            sites[r]=path[best];prev=best;
        }
        for(int r=0;r<3;r++)for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)wall[sites[r]+i+j*n]=0;
        a=bfs(start,false);
        ArrayList<Integer> pool=new ArrayList<>();
        for(int i=0;i<a.length;i++)if(a[i]>=5&&!safe(i))pool.add(i);
        if(pool.size()<CAP[level])return false;
        Collections.shuffle(pool,rng);
        guards=new Guard[CAP[level]];
        for(int i=0;i<guards.length;i++){
            guards[i]=new Guard(pool.get(i));
            if(i>=INITIAL[level])guards[i].hits=2;
        }
        spawnClock=delay();
        return true;
    }
    static final int[] CAP={5,10,16},INITIAL={3,6,10};
    double spawnClock;
    double delay(){return switch(level){case 0->14+rng.nextDouble()*6;case 1->8+rng.nextDouble()*5;default->4+rng.nextDouble()*4;};}
    int span(int a,int b){return max(abs(a%n-b%n),abs(a/n-b/n));}
    int room(int c){for(int i=0;i<3;i++)if(span(sites[i],c)<=1)return i;return -1;}
    void reinforce(){
        int[] range=bfs(cell(),false);
        Guard slot=null;
        for(Guard g:guards)if(g.hits>=2){slot=g;break;}
        if(slot==null)for(Guard g:guards)if(range[g.at]>16&&(slot==null||range[g.at]>range[slot.at]))slot=g;
        if(slot==null)return;
        int pick=-1,num=0;
        next:for(int i=0;i<n*n;i++){
            if(range[i]<4||range[i]>12||safe(i)||dist(i)<3||clear(x,y,cx(i),cy(i)))continue;
            for(Guard g:guards)if(g.hits<2&&span(i,g.at)<2)continue next;
            if(rng.nextInt(++num)==0)pick=i;
        }
        if(pick>0){slot.spawn=pick;slot.hits=0;slot.reset();}
    }
    static final String[] HALL={"星序庭","天秤庭","蚀月庭"};
    int[] order=new int[4],masks=new int[3],weights={1,2,4,8};
    int sum,starting;
    boolean[] open;
    void seals(){
        open=new boolean[3];Arrays.fill(masks,0);
        for(int i=0;i<4;i++)order[i]=i;
        weights=new int[]{1+rng.nextInt(3),4+rng.nextInt(2),6+rng.nextInt(2),8+rng.nextInt(3)};
        for(int i=3;i>0;i--){
            int j=rng.nextInt(i+1),v=order[i];order[i]=order[j];order[j]=v;
            j=rng.nextInt(i+1);v=weights[i];weights[i]=weights[j];weights[j]=v;
        }
        sum=weights[order[0]]+weights[order[1]]+weights[order[2]];
        starting=masks[2]=1+rng.nextInt(14);
    }
    int pad(int r,int i){return sites[r]+(i==0||i==3?-1:1)+(i<2?-n:n);}
    int closePad(int r){
        if(r<0||open[r])return -1;
        for(int i=0;i<4;i++)if(dist(pad(r,i))<.49)return i;
        return -1;
    }
    int total(){int t=0;for(int i=0;i<4;i++)if((masks[1]>>i&1)>0)t+=weights[i];return t;}
    void activate(int r,int i){
        if(open[r])return;
        if(r==0){
            if(i!=order[Integer.bitCount(masks[0])]){masks[0]=0;say("星序中断");return;}
            masks[0]|=1<<i;
        }else if(r==1)masks[1]^=1<<i;
        else masks[2]^=15^(1<<((i+2)%4));
        sound(6+i);
        if(r==1?total()==sum:masks[r]==15){open[r]=true;sound(4);say("祭坛已开启");}
    }
    void hallHud(Graphics2D g,int r){
        int near=closePad(r);
        String task=switch(r){
            case 0->"按顺序点亮   "+(order[0]+1)+" → "+(order[1]+1)+" → "+(order[2]+1)+" → "+(order[3]+1);
            case 1->"重量   "+total()+" / "+sum;
            default->"全亮   ·   同时翻转相邻石台";
        };
        g.setPaint(new GradientPaint(640,150,DARK,985,150,new Color(0,true),true));g.fillRect(295,115,690,88);
        label(g,HALL[r]+"    ·    "+task,640,146,18,WHITE);
        for(int j=0;j<4;j++){
            boolean on=(masks[r]>>j&1)>0;
            int a=408+j*118;
            star(g,a+8,178,7,on?ICE:DIM);
            label(g,new String[]{"西北","东北","东南","西南"}[j]+"  "+(r==1?weights[j]:j+1),a+54,183,16,j==near?GOLD:WHITE);
        }
        
    }
    int guideCell=-1,guideGoal=-1,waypoint;
    int nextStep(int goal){
        if(dist(goal)<1.55&&clear(x,y,cx(goal),cy(goal)))return goal;
        if(guideCell!=cell()||guideGoal!=goal){
            guideCell=cell();guideGoal=goal;waypoint=goal;
            int[] d=bfs(goal,false);
            for(int k:dir)if(d[cell()+k]==d[cell()]-1){waypoint=cell()+k;break;}
        }
        return waypoint;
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
    Well well;
    Labyrinth maze;
    Weave weave;
    boolean archive;
    void startWell(){
        weave=null;
        maze=null;
        lesson=-1;mapMode=0;elapsed=notice=hurt=pulse=bounce=0;
        dirty=false;well=new Well(this);change(Mode.PLAY);
    }
    boolean legacy;
    void begin(int difficulty,long value){
        weave=null;
        maze=null;
        if(!legacy){
            well=null;level=difficulty;seed=value;rng=new Random(seed);
            lesson=-1;dirty=true;mapMode=count=0;elapsed=notice=hurt=pulse=bounce=spark=0;
            if(archive)maze=new Labyrinth(this);else weave=new Weave(this);respawn();change(Mode.PLAY);return;
        }
        well=null;
        seed=value;level=difficulty;rng=new Random(seed);
        dirty=true;guideCell=-1;while(!generate()){}seals();puzzles();alternatives();done=new boolean[3];count=mapMode=0;
        elapsed=notice=hurt=pulse=0;respawn();inv=0;
        lesson=first&&!test?0:-1;first=false;change(Mode.PLAY);
    }
    void respawn(){
        x=y=1.5;hp=3;inv=1;locked=false;held=bounce=spark=0;pitch=.213;yaw=wall[start+1]==0?0:PI/2;seen[start]=true;
        if(weave!=null)weave.resetPosition();if(maze!=null)maze.resetPosition();for(Guard g:guards)g.reset();
    }
    boolean clear(double ax,double ay,double bx,double by){
        int steps=(int)(hypot(bx-ax,by-ay)*40)+1;
        for(int i=1;i<steps;i++)if(wall[(int)(ay+(by-ay)*i/steps)*n+(int)(ax+(bx-ax)*i/steps)]!=0)return false;
        return true;
    }
    boolean free(double a,double b){
        if(weave!=null)return weave.free(a,b);
        if(maze!=null)return maze.free(a,b);
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)
            if(wall[(int)(b+j*.119)*n+(int)(a+i*.119)]!=0)return false;
        int hall=room((int)b*n+(int)a);
        if(hall>=0)for(int k=0;k<4;k++){
            int c=pad(hall,k);
            if(hypot(cx(c)-a,cy(c)-b)<.198||hypot(cx(c)+(k==0||k==3?-.254:.254)-a,cy(c)+(k<2?-.254:.254)-b)<.16)return false;
        }
        for(int i=0;i<4;i++)if((i<3||count<3)&&hypot(a-cx(sites[i]),b-cy(sites[i]))<.254)return false;
        return true;
    }
    int target(){
        for(int i=0;i<3;i++)if(!done[i])return i;return 3;
    }
    int facing(){
        for(int i=0;i<4;i++){
            int c=sites[i];double r=dist(c);
            if(r<1.5&&(r<.32||(cx(c)-x)*cos(yaw)+(cy(c)-y)*sin(yaw)>.58*r)&&clear(x,y,cx(c),cy(c)))return i;
        }
        return -1;
    }
    void interact(){
        if(weave!=null){weave.interact();return;}
        if(maze!=null){maze.interact();return;}
        int r=room(cell()),p=closePad(r);if(p>=0){lesson=-1;activate(r,p);return;}
        int i=facing();if(i<0)return;
        if(i==3){if(count==3){change(Mode.WIN);sound(5);}return;}
        seen[sites[i]]=true;
        if(done[i])return;
        if(!open[i]){lesson=-1;say("四角未解封");return;}
        lesson=-1;active=i;if(i==1)replay(.35,false);
        change(Mode.PUZZLE);
    }
    void replay(double delay,boolean reset){
        echoError=delay>.6;echo=-delay;lastNote=-1;flash=0;if(reset)echoIndex=0;
    }
    void say(String s){message=s;notice=2.6;}
    void solve(){
        if(done[active])return;
        done[active]=true;count++;sound(4);say("获得符文");change(Mode.PLAY);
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
                if(hp==0){respawn();say(weave!=null?"回到印记":maze==null?"回到入口":"回到上座门廊");return;}
            }
            double dx=cx(to)-a,dy=cy(to)-b,len=hypot(dx,dy),v=dt*(chase>0?.91:.53);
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
            spark=.32;sx=a;sy=b;hits++;stun=1.5;sound(2);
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
        if(pulse>0||weave!=null&&mapMode==1)return;
        if(well!=null){pulse=.5;sound(1);well.strike();return;}
        if(weave!=null)weave.strike();if(maze!=null)maze.strike();advance(3);pulse=.5;sound(1);
        for(Guard g:guards)if(g.hits<2&&g.range()<=2.2&&(g.a-x)*cos(yaw)+(g.b-y)*sin(yaw)>=.819*g.range()&&clear(x,y,g.a,g.b))g.push();
    }
    int key(int k){return keys.contains(k)?1:0;}
    void tick(double dt){
        if(mode==Mode.PLAY&&weave!=null&&mapMode==1){weave.tip-=dt;return;}
        if(mode==Mode.PUZZLE&&active==1&&!alternate[1]){
            echo+=dt;flash-=dt;
            int i=(int)(echo/.67);
            if(echo>=0&&i<4&&i!=lastNote){sound(6+sequence[i]);lastNote=i;}
        }
        if(mode!=Mode.PLAY)return;
        elapsed+=dt;inv-=dt;hurt-=dt;pulse-=dt;notice-=dt;
        yaw+=(key(VK_RIGHT)-key(VK_LEFT))*dt*2;
        double u=key(VK_W)-key(VK_S),v=key(VK_D)-key(VK_A);
        spark-=dt;
        if(key(VK_SHIFT)>0)held+=dt;else held=0;
        boolean moving=u!=0||v!=0;
        if(!moving)locked=false;else if(held>=.35)locked=true;
        boolean run=locked||key(VK_SHIFT)>0||burst>0;burst-=dt;
        double speed=(run?1.76:1.02)*dt/max(1,hypot(u,v));
        double ox=x,oy=y;
        double ax=x+(cos(yaw)*u-sin(yaw)*v)*speed,by=y+(sin(yaw)*u+cos(yaw)*v)*speed;
        if(well!=null){well.step(ax,y);well.step(x,by);}
        else {if(free(ax,y))x=ax;if(free(x,by))y=by;}
        if(ox==x&&oy==y){locked=false;bounce=max(0,bounce-dt*8);}else{bounce=min(1,bounce+dt*7);phase+=dt*(run?16:11);}
        if(well!=null){well.tick(dt);return;}
        seen[cell()]=true;
        if(weave!=null){weave.tick(dt);return;}
        if(maze!=null){maze.tick(dt);return;}
        if(room(cell())>=0)lesson=-1;
        if(cell()==start||cell()==sites[0]||cell()==sites[1]||cell()==sites[2])hp=3;
        if(lesson==0&&(u!=0||v!=0))advance(0);
        if(lesson<0||lesson>=4){if((spawnClock-=dt)<=0){reinforce();spawnClock=delay();}for(Guard g:guards)g.step(dt);}
    }
    // Image resources and software projection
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
    static BufferedImage asset(String name){
        try(var stream=MazeGame.class.getResourceAsStream("/art/"+name+".png")){
            return javax.imageio.ImageIO.read(stream);
        }catch(Exception e){throw new IllegalStateException("无法加载材质 "+name,e);}
    }
    static BufferedImage scale(BufferedImage src,int w,int h){
        BufferedImage dst=image(w,h);
        Graphics2D g=dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src,0,0,w,h,null);g.dispose();return dst;
    }
    static int shade(int p,int s){
        return (((p&0xff00ff)*s>>>8)&0xff00ff)|(((p&65280)*s>>>8)&65280);
    }
    static int mix(int a,int b,int t){return shade(a,256-t)+shade(b,t);}
    static class Art {
        BufferedImage menu=scale(asset("Tide"),2560,1440);
        BufferedImage[] gems=new BufferedImage[4];
        Art(){
            BufferedImage atlas=asset("icons");
            int w=atlas.getWidth()/2,h=atlas.getHeight()/2;
            for(int i=0;i<4;i++)gems[i]=scale(atlas.getSubimage(i%2*w,i/2*h,w,h),256,256);

        }
    }
    static Art art;
    static native boolean initGL();
    static native String renderer();
    volatile String gpu="";
    boolean metrics;
    long fpsStart;
    int fpsCount,fps;
    static native void layout3D(int n,int[] walls,int[] sites);
    static native void texture(int id,int w,int h,byte[] data);
    static native void draw3D(int[] pixels,int w,int h,double[] state);
    static native void ime();
    static {
        try{
            java.io.File origin=new java.io.File(MazeGame.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            System.load(new java.io.File(origin.isDirectory()?origin:origin.getParentFile(),"Ruins.dll").getAbsolutePath());
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
    boolean ready,dirty=true,bob=true,locked,wasMax;
    double burst,held,phase,bounce,spark,sx,sy;
    int width,height;
    BufferedImage screen;
    final ExecutorService graphics=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Ruins-GL");t.setDaemon(true);return t;});
    boolean pending;
    BufferedImage spare;
    void prepare(){
        if(ready)return;
        if(!initGL())throw new IllegalStateException("无法建立 OpenGL 上下文");
        gpu=renderer();
        for(int id=1;id<=10;id++){
            int w=2048,h=id==3||id==7||id==10?1024:2048;
            try(var stream=MazeGame.class.getResourceAsStream("/art/"+id+".bin")){
                byte[] b=stream.readNBytes(w*h*3);
                if(b.length!=w*h*3)throw new IllegalStateException("材质不完整");
                texture(id,w,h,b);
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
        }
        ready=true;
    }
    void render(){
        if(!test&&pending)return;
        boolean fresh=dirty;dirty=false;
        int side=n;int[] grid=fresh&&weave!=null?wall.clone():wall,goals=fresh&&weave!=null?weave.layout():fresh&&maze!=null?maze.layout():sites;
        double ratio=min(1,min(2560./max(1,getWidth()),1440./max(1,getHeight())));
        int w=max(1,(int)round(getWidth()*ratio)),h=max(1,(int)round(getHeight()*ratio));
        double[] a=new double[weave==null?215:157+n*n];
        a[0]=x;a[1]=y;a[2]=yaw;a[3]=pitch;a[4]=elapsed;
        a[5]=bob?.0026*bounce*sin(phase):0;a[6]=pulse;
        if(well!=null)well.state(a);
        else {
        if(maze==null&&weave==null)for(int i=0;i<3;i++)a[7+i]=done[i]?1:0;
        a[10]=count==3?1:0;a[11]=guards.length;
        for(int i=0;i<guards.length;i++){
            Guard g=guards[i];int j=12+4*i;
            a[j]=g.a;a[j+1]=g.b;a[j+2]=g.hits;a[j+3]=g.stun;
        }
        a[76]=sx;a[77]=sy;a[78]=spark;
        if(weave!=null)weave.state(a);
        else if(maze!=null)maze.state(a);
        else {for(int i=0;i<3;i++){a[79+i]=open[i]?15:masks[i];a[82+i]=open[i]?1:0;a[85+i]=weights[i];}a[88]=weights[3];}
        }
        if(test){
            prepare();if(fresh)layout3D(side,grid,goals);
            if(width!=w||height!=h){width=w;height=h;screen=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);}
            draw3D(pixels(screen),w,h,a);return;
        }
        pending=true;
        graphics.execute(()->{
            try{
                prepare();if(fresh)layout3D(side,grid,goals);
                BufferedImage target=spare==null||spare.getWidth()!=w||spare.getHeight()!=h?
                    new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB):spare;
                draw3D(pixels(target),w,h,a);
                SwingUtilities.invokeLater(()->{
                    spare=screen;screen=target;width=w;height=h;pending=false;
                    if(mode==Mode.PLAY){
                        long now=System.nanoTime();fpsCount++;
                        if(now-fpsStart>=1000000000L){
                            fps=(int)round(fpsCount*1.e9/(now-fpsStart));fpsStart=now;fpsCount=0;
                        }
                    }
                    repaint();
                });
            }catch(Throwable e){SwingUtilities.invokeLater(()->{
                pending=false;change(Mode.MENU);JOptionPane.showMessageDialog(this,e.getMessage());
            });}
        });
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
        if(hot)thread(g,x+w/2,y+48,w/2);
        if(hot)star(g,x+16,y+27,7,GOLD);
        label(g,title,x+w/2,y+34,19,hot?ICE:WHITE);
        buttons.add(new Button(new Rectangle(x,y,w,54),action));
    }
    double uiScale(){return min(getWidth()/1280.,getHeight()/720.);}
    boolean full,switching;
    Rectangle previousBounds;
    void fullscreen(){
        if(switching||test)return;
        JFrame window=(JFrame)SwingUtilities.getWindowAncestor(this);
        if(window==null)return;
        switching=true;settling=System.nanoTime()+275000000L;keys.clear();
        Rectangle display=window.getGraphicsConfiguration().getBounds();
        if(!full){wasMax=(window.getExtendedState()&Frame.MAXIMIZED_BOTH)!=0;previousBounds=window.getBounds();}
        window.setExtendedState(Frame.NORMAL);
        full=!full;
        window.dispose();window.setUndecorated(full);
        window.setBounds(full?display:previousBounds);
        window.setVisible(true);if(!full&&wasMax)window.setExtendedState(Frame.MAXIMIZED_BOTH);
        SwingUtilities.invokeLater(()->{
            requestFocusInWindow();if(mode==Mode.PLAY)center();switching=false;
            previous=System.nanoTime();
        });
    }
    void gem(Graphics2D g,int id,int x,int y,int size,boolean on){
        if(!on)g.setComposite(AlphaComposite.SrcOver.derive(.29f));
        g.drawImage(art.gems[id],x-size/2,y-size/2,size,size,null);
        g.setComposite(AlphaComposite.SrcOver);
    }
    static final String DISPLAY=new Font("SimSun",0,26).canDisplay('廊')?"SimSun":FONT;
    static final Color PEARL=new Color(0xf7eed8),MIST=new Color(0xc5d1d6);
    int submenu,focus;
    double time(){return System.nanoTime()*1e-9;}
    void print(Graphics2D g,String s,int x,int y,int size,Paint c){
        g.setFont(new Font(DISPLAY,Font.PLAIN,size));
        g.setPaint(c);g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);
    }
    void star(Graphics2D g,int x,int y,int r,Color c){
        g.setColor(c);int d=max(1,r/5);
        poly(g,true,x,y-r,x+d,y-d,x+r*2/3,y,x+d,y+d,x,y+r,x-d,y+d,x-r*2/3,y,x-d,y-d);
    }
    void thread(Graphics2D g,int x,int y,int w){
        g.setPaint(new GradientPaint(x,y,GOLD,x+w,y,new Color(225,191,141,0),true));
        g.fillRect(x-w,y,w*2,1);
    }
    void crest(Graphics2D p,int x,int y,double size){
        Graphics2D g=(Graphics2D)p.create();g.translate(x,y);g.scale(size,size);
        g.setColor(new Color(222,196,148,150));g.drawOval(-22,-22,44,44);
        g.drawArc(-28,-28,56,56,195,150);g.drawArc(-28,-28,56,56,15,150);
        g.drawLine(0,-38,0,38);g.drawLine(-41,0,41,0);
        star(g,0,-29,5,GOLD);star(g,0,29,5,GOLD);star(g,0,0,17,PEARL);
        g.rotate(time()*.12);star(g,22,0,6,ICE);star(g,-22,0,4,GOLD);g.dispose();
    }
    void flashText(Graphics2D p,String s,int y,float alpha){
        if(s.isEmpty()||alpha<=0)return;
        Graphics2D g=(Graphics2D)p.create();
        g.setComposite(AlphaComposite.SrcOver.derive(min(1,alpha)));
        int w=max(130,s.length()*11+48);
        g.setPaint(new GradientPaint(640,y,new Color(0,9,16,199),640+w,y,new Color(0,9,16,0),true));
        g.fillRect(640-w,y-28,2*w,41);
        label(g,s,641,y+1,18,Color.BLACK);label(g,s,640,y,18,PEARL);g.dispose();
    }
    void row(Graphics2D g,int x,int y,String text,Runnable action){
        int i=buttons.size();
        if(i==focus){
            g.setPaint(new GradientPaint(x,y,new Color(104,179,191,47),x+140,y,new Color(63,112,121,0),true));
            g.fillRect(x-140,y-22,280,44);
            thread(g,x,y+21,135);star(g,x-104,y,8,GOLD);star(g,x+104,y,8,GOLD);
        }
        print(g,text,x,y+8,23,i==focus?PEARL:MIST);
        buttons.add(new Button(new Rectangle(x-138,y-23,276,46),action));
    }
    void sub(int i){submenu=i;focus=0;buttons.clear();repaint();}
    void title(Graphics2D g){
        double t=time();
        for(int j=0;j<54;j++){
            int x=(int)(670+590*abs(sin(j*891.17)) + 9*sin(t*.35+j));
            int y=620-(int)((t*(3+j%7)+j*123.66)%520);
            star(g,x,y,j%8==0?4:2,new Color(255,230,173,(int)(85+78*sin(t+j*23))));
        }
        int x=284;
        crest(g,x,117,1);
        Paint ink=new GradientPaint(0,166,new Color(0xfff9e7),0,247,new Color(0xd5b57b));
        print(g,"深",x-59,246,94,ink);print(g,"廊",x+59,246,94,ink);
        thread(g,x,288,155);
        g.setColor(new Color(3,14,25));g.fillRect(x-74,269,148,38);
        print(g,"符 文 回 响",x,296,23,PEARL);
        if(submenu==1){
            for(int i=0;i<3;i++){int j=i;row(g,x,369+i*51,LEVEL[i],()->begin(j,demo?DEMO:System.currentTimeMillis()));}
            row(g,x,522,demo?"固定种子":"随机种子",()->demo=!demo);
            row(g,x,573,"返回",()->sub(0));
        }else if(submenu==2){
            row(g,x,374,full?"切换窗口":"切换全屏",this::fullscreen);
            row(g,x,430,bob?"步伐起伏  开":"步伐起伏  关",()->bob=!bob);
            row(g,x,486,"操作",this::help);
            row(g,x,542,"返回",()->sub(0));
        }else{
            row(g,x,362,"深廊迷宫",()->{legacy=false;archive=false;sub(1);});
            row(g,x,412,"沉 钟 井",this::startWell);
            row(g,x,462,"七庭回廊",()->{legacy=false;archive=true;sub(1);});
            row(g,x,512,"旧三庭",()->{legacy=true;sub(1);});
            row(g,x,562,"设置",()->sub(2));
            row(g,x,612,"退出",()->{
                Window w=SwingUtilities.getWindowAncestor(this);
                if(w!=null)w.dispatchEvent(new WindowEvent(w,WindowEvent.WINDOW_CLOSING));
            });
        }
    }
    Mode back;
    void help(){back=mode;change(Mode.GUIDE);}
    void guide(Graphics2D g){
        g.setColor(new Color(0,8,16,215));g.fillRect(0,0,1280,720);
        crest(g,640,100,.77);print(g,"操 作",640,181,36,PEARL);
        String[] k={"W A S D","Shift","鼠标左键","F","M","H","R","B","F11","Esc"};
        String[] v={"移动","冲刺","挥剑 · 回响","交互","地图","提示","机关复位","步伐起伏","全屏","暂停"};
        for(int i=0;i<k.length;i++){
            int a=i<5?478:794,b=264+i%5*60;
            label(g,k[i],a-64,b,17,GOLD);label(g,v[i],a+56,b,17,WHITE);
        }
        thread(g,640,551,323);row(g,640,605,"返回",()->change(back));
    }
    int lesson=-1;
    void lesson(Graphics2D g){
        if(lesson==4&&elapsed>14)return;
        if(notice<=0&&facing()<0)flashText(g,new String[]{"WASD   移动","向上看","M   地图","左键   挥剑","跟随罗盘"}[lesson],657,1);
    }
    void advance(int step){
        if(lesson==step){
            lesson++;if(lesson==3)mapMode=1;
            if(lesson==4)mapMode=0;
            if(lesson==5)lesson=-1;
        }
    }
    void overlay(Graphics2D g){
        if(mode==Mode.PUZZLE){
            g.setColor(new Color(0,9,18,225));g.fillRect(0,0,1280,720);panel(g);return;
        }
        g.setPaint(new GradientPaint(0,0,new Color(0,7,15,244),1160,0,new Color(0,9,17,64)));
        g.fillRect(0,0,1280,720);
        int x=282;
        boolean win=mode==Mode.WIN;
        crest(g,x,125,.9);print(g,win?"星门彼岸":"暂 停",x,229,45,PEARL);
        label(g,(weave!=null?"深廊迷宫":maze!=null?"七庭回廊":well==null?"三庭遗迹":"沉钟井")+"     "+String.format("%02d:%02d",(int)elapsed/60,(int)elapsed%60),x,275,16,GOLD);
        int y=355;
        if(!win){
            if(weave!=null||well!=null||maze!=null)label(g,"H   提示",x,652,16,MIST);
            row(g,x,y,"继续",()->change(Mode.PLAY));
            row(g,x,y+=52,"操作",this::help);
            row(g,x,y+=52,full?"窗口":"全屏",this::fullscreen);
            y+=52;
        }
        row(g,x,y,"重新开始",()->{if(well!=null)startWell();else begin(level,seed);});
        if(well==null)row(g,x,y+=52,"新迷宫",()->begin(level,System.currentTimeMillis()));
        row(g,x,y+52,"主菜单",()->{submenu=0;change(Mode.MENU);});
    }
    void resetPuzzle(){
        if(active==0)tiles=initialTiles.clone();
        else if(active==1)replay(.35,true);
        else pipes=initialPipes.clone();
    }
    // Each court offers a second, independent way to release its rune.
    boolean[] alternate;
    int ink,pattern,trailMask,icePos,iceMap,iceGoal;
    ArrayList<Integer> trail=new ArrayList<>();
    static final int[] DELTA={-5,1,5,-1};
    boolean adjacent(int a,int b){return b>=0&&b<25&&abs(a/5-b/5)+abs(a%5-b%5)==1;}
    int slide(int pos,int d){
        while(adjacent(pos,pos+d)&&(iceMap&(1<<(pos+d)))==0)pos+=d;
        return pos;
    }
    int[] iceDistances(){
        int[] dist=new int[25];Arrays.fill(dist,-1);dist[0]=0;
        ArrayDeque<Integer> q=new ArrayDeque<>();q.add(0);
        while(!q.isEmpty()){
            int c=q.remove();
            for(int d:DELTA){int dest=slide(c,d);if(dist[dest]<0){dist[dest]=dist[c]+1;q.add(dest);}}
        }
        return dist;
    }
    void alternatives(){
        alternate=new boolean[3];ink=0;
        pattern=new int[]{0x477dc4,0xe8c62e,0x11d7111,0x1f27c9f,0x1f8ae2e}[rng.nextInt(5)];
        trail.clear();trail.add(0);trailMask=1;icePos=0;
        do{
            iceMap=rng.nextInt(1<<25)&rng.nextInt(1<<25)&~1;
            int[] d=iceDistances();iceGoal=0;
            for(int j=1;j<25;j++)if(d[j]>d[iceGoal])iceGoal=j;
            if(d[iceGoal]>=5+level)break;
        }while(true);
    }
    String runs(int bits,int i,boolean horizontal){
        StringJoiner result=new StringJoiner(" ");int k=0;
        for(int j=0;j<=5;j++){
            if(j<5&&(bits>>(horizontal?i*5+j:j*5+i)&1)!=0)k++;
            else if(k>0){result.add(""+k);k=0;}
        }
        return result.length()==0?"0":result.toString();
    }
    boolean matches(int axis,boolean row){return runs(ink,axis,row).equals(runs(pattern,axis,row));}
    void choose(int i){
        if(active==0){
            ink^=1<<i;sound(0);
            for(int j=0;j<5;j++)if(!matches(j,true)||!matches(j,false))return;
            solve();
        }else if(active==1){
            int prev=trail.get(trail.size()-1);
            if((trailMask>>i&1)!=0){
                while(trail.get(trail.size()-1)!=i)trailMask^=1<<trail.remove(trail.size()-1);
            }else if(adjacent(prev,i)){
                trail.add(i);trailMask|=1<<i;sound(6+trail.size()%4);
                if(i==24&&trail.size()==25)solve();
                else if(i==24)sound(0);
            }
        }else{
            int d=i/5==icePos/5?Integer.signum(i-icePos):i%5==icePos%5?Integer.signum(i-icePos)*5:0;
            if(d==0)return;
            icePos=slide(icePos,d);sound(0);if(icePos==iceGoal)solve();
        }
    }
    void otherPanel(Graphics2D g){
        label(g,new String[]{"数字织纹","一笔星河","冰湖滑石"}[active],640,125,32,GOLD);
        label(g,new String[]{"按数字点亮连续格，段间留空","一笔走遍，止于右下","滑至金环，遇墙停下"}[active],640,170,18,WHITE);
        int x0=490,y0=234,w=60;
        if(active==0)for(int i=0;i<5;i++){
            label(g,runs(pattern,i,true),449,y0+37+i*w,17,matches(i,true)?ICE:GOLD);
            label(g,runs(pattern,i,false),x0+30+i*w,219,16,matches(i,false)?ICE:GOLD);
        }
        for(int j=0;j<25;j++){
            int i=j,a=x0+i%5*w,b=y0+i/5*w;
            boolean on=active==0?(ink>>i&1)!=0:active==1?(trailMask>>i&1)!=0:i==icePos;
            boolean rock=active==2&&(iceMap>>i&1)!=0;
            box(g,a+2,b+2,56,56,rock?new Color(0x596575):on?new Color(0x136066):new Color(0x112233),over(a,b,w,w)?GOLD:DIM);
            if(active==1&&i==24||active==2&&i==iceGoal){g.setColor(GOLD);g.setStroke(new BasicStroke(3));g.drawOval(a+9,b+9,42,42);g.setStroke(new BasicStroke(1));}
            if(on&&active!=1)gem(g,1,a+30,b+30,46,true);
            if(rock)label(g,"石",a+30,b+37,18,DARK);
            buttons.add(new Button(new Rectangle(a,b,w,w),()->choose(i)));
        }
        if(active==1){
            g.setColor(ICE);g.setStroke(new BasicStroke(5));
            int p=0;for(int i:trail){
                g.drawLine(x0+30+p%5*w,y0+30+p/5*w,x0+30+i%5*w,y0+30+i/5*w);p=i;
            }
            g.setStroke(new BasicStroke(1));gem(g,1,x0+30+p%5*w,y0+30+p/5*w,42,true);
            label(g,trail.size()+" / 25",640,560,16,ICE);
        }
        button(g,337,576,170,"重置",()->{if(active==0)ink=0;else if(active==1){trail.clear();trail.add(0);trailMask=1;}else icePos=0;});
        button(g,773,576,170,"返回",()->change(Mode.PLAY));
    }
    void panel(Graphics2D g){
        button(g,786,93,164,"换题",()->{
            alternate[active]=!alternate[active];if(active==1&&!alternate[active])replay(.35,false);
        });
        if(alternate[active]){otherPanel(g);return;}
        label(g,NAME[active],640,125,34,GOLD);
        label(g,new String[]{"十字翻转，点亮全部","复现闪光顺序","旋转导管，连通两端"}[active],640,167,19,WHITE);
        int flow=flow();
        for(int i=0;i<(active==1?4:active==0?9:16);i++){
            int k=i,w=active==0?112:active==1?144:88,cols=active==0?3:4;
            int a=640-cols*w/2+i%cols*w,b=(active==1?232:200)+i/cols*w,h=active==1?192:w;
            boolean on=active==0?tiles[i]!=0:active==2?(flow>>i&1)!=0:
                (echo>=0&&echo<2.68&&echo%.67<.45&&sequence[min(3,(int)(echo/.67))]==i)||(flash>0&&flashKey==i);
            int u=a+w/2,v=b+h/2;
            box(g,a+3,b+3,w-6,h-6,on?new Color(0x11616b):new Color(0x142634),over(a,b,w,h)?GOLD:on?ICE:new Color(0x405364));
            if(on)glow(g,u,v,w/2,new Color(0,247,236,100));
            if(active!=2)gem(g,active==1?(i+1)%4:1+i%3,u,v,active==1?104:82,on);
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
            label(g,echo<0&&echoError?"重试":echo<2.68?"观察":"重现",640,524,21,ICE);
            button(g,550,576,180,"重播序列",()->replay(.35,true));
        }
        button(g,337,576,170,"重置",this::resetPuzzle);
        button(g,773,576,170,"返回",()->change(Mode.PLAY));
    }
    boolean echoError;
    void map(Graphics2D g){
        int size=mapMode==0?(maze!=null?150:122):530,u=mapMode==0?1188:640,v=mapMode==0?90:360;
        int s=(int)(size*.71/n),left=u-n*s/2,top=v-n*s/2;
        g.setColor(new Color(1,11,19,166));g.fillOval(u-size/2,v-size/2,size,size);
        g.setColor(GOLD);g.drawOval(u-size/2,v-size/2,size,size);
        g.setColor(DIM);
        for(int i=0;i<n*n;i++)if(seen[i])g.fillRect(left+i%n*s,top+i/n*s,s,s);
        if(maze!=null){
            maze.survey(g,s,left,top);
            for(var chamber:maze.rooms)if(chamber.passed){
                g.setColor(chamber.passed?GOLD:ICE);diamond(g,left+(int)(cx(chamber.c)*s),top+(int)(cy(chamber.c)*s),max(3,s/2),chamber.passed);
            }
        }else for(int i=0;i<4;i++){
            int c=sites[i];if(i==3?count<3:!seen[c])continue;
            g.setColor(i==3||done[i]?GOLD:ICE);diamond(g,left+(int)(cx(c)*s),top+(int)(cy(c)*s),max(4,s/2),true);
        }
        int r=maze==null?room(cell()):-1;if(r>=0&&!open[r])for(int i=0;i<4;i++){
            int c=pad(r,i);g.setColor((masks[r]>>i&1)>0?ICE:GOLD);
            diamond(g,left+(int)(cx(c)*s),top+(int)(cy(c)*s),max(2,s/3),true);
        }
        Graphics2D a=(Graphics2D)g.create();a.translate(left+x*s,top+y*s);a.rotate(yaw);
        a.setColor(ICE);poly(a,true,9,0,-6,-6,-3,0,-6,6);a.setColor(Color.BLACK);poly(a,false,9,0,-6,-6,-3,0,-6,6);a.dispose();
    }
    void hud(Graphics2D g){
        g.setColor(WHITE);g.fillOval(638,358,4,4);
        for(int i=0;i<3;i++){
            int x=52+i*34;
            star(g,x,664,13,i<hp?new Color(0xffb6a3):new Color(110,111,121));
            g.setColor(done[i]?ICE:GOLD);diamond(g,x,631,6,done[i]);
        }
        int t=target(),c=nextStep(sites[t]);
        Graphics2D a=(Graphics2D)g.create();a.translate(640,49);a.rotate(atan2(cy(c)-y,cx(c)-x)-yaw);
        a.setColor(new Color(0,7,15,110));a.fillOval(-19,-19,38,38);
        a.setColor(PEARL);poly(a,true,0,-14,7,9,0,5,-7,9);a.dispose();
        int i=facing();
        String msg=i<0?"":i==3?(count==3?"F   离开":"还需 "+(3-count)+" 枚符文"):done[i]?"已解封":"F   解封";
        int r=room(cell());if(r>=0&&!open[r]){
            hallHud(g,r);int p=closePad(r);
            msg=p<0?"":"F   石台  "+(p+1);
        }
        if(notice>0)msg=message;
        if(mapMode!=1)flashText(g,msg,657,notice>0?(float)notice*3:1);if(mapMode!=2)map(g);
    }
    protected void paintComponent(Graphics raw){
        Graphics2D g=(Graphics2D)raw.create();
        int w=getWidth(),h=getHeight();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        buttons.clear();
        boolean menu=mode==Mode.MENU||mode==Mode.GUIDE&&back==Mode.MENU;
        if(menu){
            double cover=max(w/1280.,h/720.);
            int a=(int)ceil(1280*cover),b=(int)ceil(720*cover);
            g.drawImage(art.menu,(w-a)/2,(h-b)/2,a,b,null);
        }else{
            if(!test&&mode==Mode.PLAY&&!pending){
                long now=System.nanoTime();tick(min(.05,(now-previous)*1e-9));previous=now;
            }
            if(mode==Mode.PLAY||screen==null||dirty)render();
            if(screen!=null)g.drawImage(screen,0,0,w,h,null);
            else {g.setColor(DARK);g.fillRect(0,0,w,h);label(g,"正在进入遗迹…",w/2,h/2,26,GOLD);g.dispose();return;}
            if(hurt>0){
                g.setPaint(new RadialGradientPaint(w*.5f,h*.5f,max(1,w*.59f),new float[]{0,.5f,1},new Color[]{new Color(0,true),new Color(0,true),new Color(184,12,1,(int)(hurt*315))}));
                g.fillRect(0,0,w,h);
            }

        }
        double s=uiScale();g.translate((w-1280*s)/2,(h-720*s)/2);g.scale(s,s);
        if(mode==Mode.MENU)title(g);
        else if(mode==Mode.GUIDE)guide(g);
        else if(mode==Mode.PLAY){if(well!=null)well.hud(g);else if(weave!=null)weave.hud(g);else if(maze!=null)maze.hud(g);else hud(g);if(lesson>=0)lesson(g);}
        else overlay(g);
        if(metrics&&mode==Mode.PLAY){
            g.setFont(new Font(FONT,Font.PLAIN,15));
            String text=(fps==0?"…":fps)+" FPS    "+width+" × "+height+"    "+gpu;
            g.setColor(DARK);g.fillRect(12,14,g.getFontMetrics().stringWidth(text)+24,30);
            g.setColor(WHITE);g.drawString(text,24,35);
        }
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
                    double[] freq={270,160,110,90,440,523,330,415,494,659,146.83};
                    int len=id==10?52920:id==5?26000:id==4?14000:id==0?2300:6500;
                    byte[] data=new byte[len*2];double phase=0;
                    for(int j=0;j<len;j++){
                        double p=j/(double)len,f=freq[id];
                        if(id==4||id==5)f*=new double[]{1,1.25,1.5,2}[(int)(p*4)];
                        if(id>0&&id<4)f*=2.1-1.65*p;
                        phase+=2*PI*f/22050;
                        int v=(int)(4800*min(1,j/160.)*pow(1-p,1.5)*(sin(phase)+.28*sin(phase*2.01)+(id==3?.6*sin(phase*.74):0)));
                        if(id==10)v=(int)(5700*min(1,j/60.)*exp(-4*p)*(sin(phase)+.62*sin(phase*2.71)+.34*sin(phase*4.18)+.38*sin(phase*1.009)));
                        data[2*j]=(byte)v;data[2*j+1]=(byte)(v>>8);
                    }
                    line.open(new AudioFormat(22050,16,1,true,false));line.start();line.write(data,0,data.length);line.drain();
                }finally{lines.remove(line);}
            }catch(Exception ignored){}
        });
    }
    void change(Mode next){
        fpsStart=previous=System.nanoTime();fpsCount=fps=0;focus=0;mode=next;locked=false;held=burst=0;keys.clear();buttons.clear();
        if(test)return;
        boolean play=mode==Mode.PLAY;
        setCursor(play&&robot!=null?hidden:Cursor.getDefaultCursor());
        if(play){settling=System.nanoTime()+140000000L;requestFocusInWindow();ime();center();}
        repaint();
    }
    int lastX,lastY;long settling;
    void center(){
        lastX=getWidth()/2;lastY=getHeight()/2;
        try{if(robot!=null&&isShowing()){
            Point p=getLocationOnScreen();robot.mouseMove(p.x+lastX,p.y+lastY);
        }}catch(Exception ignored){robot=null;setCursor(Cursor.getDefaultCursor());}
    }
    void moveMouse(MouseEvent e){
        double scale=uiScale();mx=(int)((e.getX()-getWidth()*.5)/scale+640);my=(int)((e.getY()-getHeight()*.5)/scale+360);
        if(mode!=Mode.PUZZLE)for(int j=0;j<buttons.size();j++)if(buttons.get(j).area.contains(mx,my))focus=j;
        if(mode!=Mode.PLAY){repaint();return;}
        if(switching||System.nanoTime()<settling){if(e.getX()!=getWidth()/2||e.getY()!=getHeight()/2)center();return;}
        int dx=e.getX()-lastX,dy=e.getY()-lastY;
        if(dx==0&&dy==0)return;
        if(abs(dx)<=1&&abs(dy)<=1&&robot!=null&&abs(e.getX()-getWidth()/2)<=1&&abs(e.getY()-getHeight()/2)<=1)return;
        if(weave!=null&&mapMode==1){center();return;}
        yaw+=dx*.0022;pitch=max(-1.32,min(1.48,pitch-dy*.0022));if(pitch>.49)advance(1);
        lastX=e.getX();lastY=e.getY();
        if(robot!=null)center();
    }
    void press(int k){
        if(!keys.add(k))return;

        if(k==VK_F3){metrics=!metrics;return;}
        if(k==VK_F11){fullscreen();keys.add(k);return;}
        if(mode!=Mode.PLAY&&mode!=Mode.PUZZLE&&!buttons.isEmpty()){
            if(k==VK_UP||k==VK_DOWN){focus=Math.floorMod(focus+(k==VK_UP?-1:1),buttons.size());repaint();return;}
            if(k==VK_ENTER){buttons.get(focus%buttons.size()).action.run();repaint();return;}
        }
        if(mode==Mode.PAUSE&&weave!=null&&k==VK_H){change(Mode.PLAY);weave.ask();return;}
        if(mode==Mode.PLAY&&weave!=null&&mapMode==1&&k==VK_ESCAPE){mapMode=0;return;}
        if(mode==Mode.PAUSE&&maze!=null&&k==VK_H){change(Mode.PLAY);maze.hint++;maze.hintTime=7;return;}
        if(mode==Mode.PAUSE&&well!=null&&k==VK_H){change(Mode.PLAY);well.hint++;well.hintTime=7;return;}
        if(k==VK_ESCAPE){

            if(mode==Mode.MENU&&submenu!=0){sub(0);return;}
            if(mode==Mode.GUIDE){change(back);keys.add(k);return;}
            if(mode==Mode.PLAY)change(Mode.PAUSE);
            else if(mode==Mode.PAUSE||mode==Mode.PUZZLE)change(Mode.PLAY);
            keys.add(k);
        }else if(mode==Mode.PLAY){
            if(k==VK_B){bob=!bob;say(bob?"步伐起伏已开启":"步伐起伏已关闭");}
            if(k==VK_SHIFT)burst=.105;
            if(well!=null){
                if(k==VK_F)well.use();
                if(k==VK_M)mapMode=1-mapMode;
                if(k==VK_H){well.hint++;well.hintTime=7;}
                return;
            }
            if(weave!=null){
                if(k==VK_M){mapMode=1-mapMode;if(mapMode==1)weave.focus=weave.current();return;}
                if(k==VK_H){weave.ask();return;}
                if(mapMode==1){
                    if(k==VK_LEFT||k==VK_RIGHT){weave.focus=(weave.focus+(k==VK_LEFT?3:1))%4;weave.tip=0;}
                    return;
                }
                if(k==VK_R)weave.reset();
                if(k==VK_F)interact();
                return;
            }
            if(maze!=null&&k==VK_H){maze.hint++;maze.hintTime=7;mapMode=0;return;}
            if(maze!=null&&k==VK_R){maze.reset();return;}
            if(k==VK_R){int r=room(cell());if(r>=0&&!open[r]){masks[r]=r==2?starting:0;say("石台已重置");}}
            if(k==VK_M){mapMode=(mapMode+1)%3;if(mapMode==1)advance(2);}
            if(k==VK_TAB){lesson=-1;mapMode=0;}
            if(k==VK_F)interact();
        }
    }
    MazeGame(boolean testing){
        enableInputMethods(false);test=testing;setPreferredSize(new Dimension(1280,720));setFocusable(true);setFocusTraversalKeysEnabled(false);if(art==null)art=new Art();
        if(test)return;
        graphics.execute(this::prepare);
        addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){if(mode==Mode.PLAY){settling=System.nanoTime()+120000000L;center();}}});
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
                if(mode==Mode.PLAY){fire();return;}
                moveMouse(e);
                for(Button b:buttons)if(b.area.contains(mx,my)){b.action.run();repaint();break;}
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){ime();}
            public void focusLost(FocusEvent e){keys.clear();if(!switching&&mode==Mode.PLAY)change(Mode.PAUSE);}
        });
        previous=System.nanoTime();
        timer=new javax.swing.Timer(16,e->{
            if(mode==Mode.PLAY)return;
            long now=System.nanoTime();tick(min(.05,(now-previous)*1e-9));if((mode==Mode.MENU||mode==Mode.PAUSE||mode==Mode.WIN||mode==Mode.GUIDE)&&now-lastMenuFrame>33000000){lastMenuFrame=now;repaint();}previous=now;if(mode==Mode.PUZZLE&&active==1&&!alternate[1])repaint();
        });
    }
    public static void main(String[] args){
        art=new Art();
        SwingUtilities.invokeLater(()->{
            JFrame frame=new JFrame("深廊：符文回响");
            MazeGame game=new MazeGame(false);
            frame.setContentPane(game);frame.enableInputMethods(false);frame.setResizable(true);frame.setMinimumSize(new Dimension(920,560));frame.pack();
            frame.setLocationRelativeTo(null);frame.setIconImage(art.gems[1]);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter(){
                public void windowClosing(WindowEvent e){
                    game.timer.stop();game.graphics.shutdownNow();game.audio.shutdownNow();
                    for(SourceDataLine l:game.lines)try{l.close();}catch(Exception ignored){}
                }
            });
            frame.setVisible(true);game.requestFocusInWindow();game.timer.start();
        });
    }
}





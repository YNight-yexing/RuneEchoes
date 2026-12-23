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
        lesson=first&&!test?0:-1;first=false;change(Mode.PLAY);
    }
    void respawn(){
        x=y=1.5;hp=3;inv=1;pitch=.205;yaw=wall[start+1]==0?0:PI/2;seen[start]=true;
        for(Guard g:guards)g.reset();
    }
    boolean clear(double ax,double ay,double bx,double by){
        int steps=(int)(hypot(bx-ax,by-ay)*40)+1;
        for(int i=1;i<steps;i++)if(wall[(int)(ay+(by-ay)*i/steps)*n+(int)(ax+(bx-ax)*i/steps)]!=0)return false;
        return true;
    }
    boolean free(double a,double b){
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)
            if(wall[(int)(b+j*.135)*n+(int)(a+i*.135)]!=0)return false;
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
        lesson=-1;active=i;if(i==1)replay(.35,false);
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
        advance(3);pulse=.5;sound(1);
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
        elapsed+=dt;inv-=dt;hurt-=dt;pulse-=dt;notice-=dt;
        yaw+=(key(VK_RIGHT)-key(VK_LEFT))*dt*2;
        double u=key(VK_W)-key(VK_S),v=key(VK_D)-key(VK_A);
        double speed=(key(VK_SHIFT)>0?2.65:1.65)*dt/max(1,hypot(u,v));
        double ax=x+(cos(yaw)*u-sin(yaw)*v)*speed,by=y+(sin(yaw)*u+cos(yaw)*v)*speed;
        if(free(ax,y))x=ax;if(free(x,by))y=by;
        seen[cell()]=true;
        if(cell()==start||cell()==sites[0]||cell()==sites[1]||cell()==sites[2])hp=3;
        if(lesson==0&&(u!=0||v!=0))advance(0);
        if(pitch>.49)advance(1);
        if(lesson<0||lesson>=4)for(Guard g:guards)g.step(dt);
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
    // A cell spans five metres. Rays hit a vertical interval, with open sky above.
    static final float EYE=.316f, HEIGHT=1.06f;
    static final int TEX=2048, RAYS=16384, HALF=RAYS/2, Q=RAYS/4;
    static final double TAU=2*PI;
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
        BufferedImage menu=scale(asset("title"),2560,1440),frame=asset("panel");
        BufferedImage[] gems=new BufferedImage[4],preview=new BufferedImage[3];
        // Mip levels reduce glitter on a receding wall or flagstone.
        static int[][] pyramid(BufferedImage src){
            int[][] p=new int[5][];
            p[0]=pixels(scale(src,TEX,TEX));
            for(int i=1;i<p.length;i++){
                int w=TEX>>i;
                int[] a=p[i-1],b=p[i]=new int[w*w];
                for(int y=0;y<w;y++)for(int x=0;x<w;x++){
                    int k=(y*w*4+x*2);
                    b[y*w+x]=mix(mix(a[k],a[k+1],128),mix(a[k+w*2],a[k+w*2+1],128),128);
                }
            }
            return p;
        }
        int[][][] walls={pyramid(asset("wall")),pyramid(asset("ivy")),pyramid(asset("sanctum"))};
        int[][] floor=pyramid(asset("floor"));
        int[]
              zenith=pixels(scale(asset("zenith"),TEX,TEX)),sky=pixels(scale(asset("sky"),4096,2048));
        int[][] figures=new int[6][];
        Art(){
            BufferedImage atlas=asset("icons");
            int w=atlas.getWidth()/2,h=atlas.getHeight()/2;
            for(int i=0;i<4;i++)gems[i]=scale(atlas.getSubimage(i%2*w,i/2*h,w,h),256,256);
            for(int i=0;i<3;i++){
                BufferedImage raw=asset(new String[]{"altar","portal","guard"}[i]);
                preview[i]=scale(raw,384,384);
                figures[i*2]=pixels(scale(raw,TEX,TEX));
                int[] alt=figures[i*2+1]=figures[i*2].clone();
                for(int k=0;k<alt.length;k++){
                    int p=alt[k],l=((p>>16&255)+(p>>8&255)*2+(p&255))/4;
                    alt[k]=(p&0xff000000)|(0xffffff&switch(i){
                        case 0 -> rgb(l*17/10,l*11/10,l/2);
                        case 1 -> rgb(l/2,l/2,l*2/3);
                        default -> rgb(l,95+l,134+l);
                    });
                }
            }
        }
    }
    static Art art;
    BufferedImage screen;
    float[] distance=new float[RAYS],objectD=new float[RAYS],objectH=new float[RAYS];
    int[] surface=new int[RAYS],bearing=new int[RAYS],column=new int[RAYS],shade=new int[RAYS],skyCol=new int[RAYS],objectU=new int[RAYS],objectId=new int[RAYS];
    static float[] sine=new float[RAYS],cosine=new float[RAYS];
    static int[] angleTable=new int[32769];
    static {
        for(int i=0;i<RAYS;i++){sine[i]=(float)sin(TAU*i/RAYS);cosine[i]=(float)cos(TAU*i/RAYS);}
        for(int i=0;i<=32768;i++)angleTable[i]=(int)round(atan(i/32768.)*RAYS/TAU);
    }
    static int angle(float x,float y){
        return x>y?angleTable[(int)(32768*y/x)]:Q-angleTable[(int)(32768*x/y)];
    }
    void object(double a,double b,double h,double w,int id){
        double r=hypot(a-x,b-y);
        if(r<.07)return;
        double dir=atan2(b-y,a-x)-yaw;
        int center=(int)round(dir*RAYS/TAU),extent=(int)(atan(w*.5/r)*RAYS/TAU);
        for(int j=-extent;j<=extent;j++){
            int ray=(center+j)&(RAYS-1),off=j&(RAYS-1);
            float d=(float)(r/cosine[off]);
            if(d>=distance[ray]||d>=objectD[ray])continue;
            objectD[ray]=d;objectH[ray]=(float)h;objectId[ray]=id;
            objectU[ray]=min(2047,max(0,(int)(1024+2048*d*sine[off]/w)));
        }
    }
    // DDA depths are indexed by horizontal bearing. Every scanline reprojects
    // those bearings using real camera pitch, including views past the zenith.
    void cast(){
        int head=(int)round(yaw*RAYS/TAU),east=wall[start+1]==0?0:Q;
        for(int i=0;i<RAYS;i++){
            int j=(i+head)&(RAYS-1);
            float rx=cosine[j],ry=sine[j];
            int sx=rx<0?-1:1,sy=ry<0?-1:1,c=cell();
            double ux=1/max(1e-10,abs(rx)),uy=1/max(1e-10,abs(ry));
            double tx=ux*(sx<0?x-(int)x:1-x+(int)x),ty=uy*(sy<0?y-(int)y:1-y+(int)y),d;
            boolean side;
            do{
                side=tx>ty;
                if(side){d=ty;ty+=uy;c+=sy*n;}else{d=tx;tx+=ux;c+=sx;}
            }while(wall[c]==0);
            distance[i]=(float)d;
            double u=side?x+d*rx:y+d*ry;
            column[i]=(int)(u*TEX)&2047;
            if(((int)u&1)!=0)column[i]^=2047;
            shade[i]=(int)((side?215:252)/(1+.066*d+.017*d*d));
            int face=c-(side?sy*n:sx);
            int style=((c*17+face*23)%7==2||c==start-1&&east==Q||c==start-n&&east==0)?1:0;
            for(int site:sites)if(face==site){style=2;break;}
            surface[i]=style;
            int az=(j-east+HALF-516)&(RAYS-1);
            bearing[i]=(az-HALF)&(RAYS-1);
            int a=az-HALF;
            int offset=abs(a)<3500?a*2047/3500:(int)copySign(2047-(abs(a)-3500)*.33,a);
            skyCol[i]=2048+offset;
        }
        Arrays.fill(objectD,Float.MAX_VALUE);
        for(int i=0;i<4;i++){
            int c=sites[i];
            if(i==3)object(cx(c),cy(c),.88,.88,count==3?2:3);
            else object(cx(c),cy(c),.54,.54,done[i]?1:0);
        }
        for(Guard g:guards)if(g.hits<2)object(g.a,g.b,.52,.35,g.stun>0&&(int)(g.stun*9)%2==0?5:4);
    }
    int[] frameBuf;
    byte[] vignette;
    int tintColor,opacity;
    int width,height;
    float focal,cp,sp,forwardX,forwardY;
    static int mirror(int a){return (a&2048)==0?a&2047:2047-(a&2047);}
    void scan(int row){
        float b=(height*.5f-row)/focal,forward=cp-sp*b,up=sp+cp*b;
        float groundD=up<0?-EYE/up:0;
        float sx=(float)(x+groundD*forward*forwardX),sy=(float)(y+groundD*forward*forwardY);
        int idx=row*width;
        for(int i=0;i<width;i++){
            float right=(i-width*.5f)/focal;
            int ray=angle(abs(forward),abs(right));
            if(forward<0)ray=HALF-ray;
            if(right<0)ray=-ray;
            ray&=RAYS-1;
            float len=(float)sqrt(forward*forward+right*right),slope=up/max(.000001f,len);
            float d=distance[ray],z=EYE+slope*d;
            int p;
            if(z>=HEIGHT){
                int el=Q-angle(up,len);
                int v=max(0,2047-el*73/100);
                int col=skyCol[ray],a=bearing[ray];
                p=art.sky[(v<<12)+col];
                int seam=abs(a-HALF);
                if(seam<380)p=mix(p,art.sky[(v<<12)+4095-col],128-seam/3);
                // Switch to a polar cap sampled from the Milky Way near the zenith.
                if(el>1850){
                    float rad=(4096-el)*.45f;
                    int u=(int)(1024+sine[a]*rad),t=(int)(1024+cosine[a]*rad);
                    p=mix(p,art.zenith[(t<<11)+u],min(256,(el-1850)*256/850));
                }
            }else if(z<0){
                int u=mirror((int)((sx-groundD*right*forwardY)*TEX));
                int v=mirror((int)((sy+groundD*right*forwardX)*TEX));
                float r=groundD*len;
                int l=(int)(235/(1+.095f*r)*(.67f+.33f*min(1,(d-r)*4)));
                int m=min(4,(int)(r*1130/focal));
                p=shade(art.floor[m][((v>>m)<<(11-m))+(u>>m)],l)+0x03070c;
                if(objectD[ray]<10){
                    float delta=objectD[ray]-r,off=(objectU[ray]-1024)*.00028f;
                    float factor=max(0,1-9*(delta*delta+off*off));
                    p=mix(p,0x040917,(int)(factor*135));
                }
            }else{
                int v=2047-min(2047,(int)(2048*z/HEIGHT));
                int l=(int)(shade[ray]*(.66f+.34f*min(1,z*4)));
                int m=min(4,(int)(d*710/focal));
                p=shade(art.walls[surface[ray]][m][((v>>m)<<(11-m))+(column[ray]>>m)],l);
                p=mix(p,0x2d5067,min(176,(int)(d*13)));
            }
            if(objectD[ray]<d){
                float h=(EYE+slope*objectD[ray])/objectH[ray];
                if(h>=0&&h<1){
                    int q=art.figures[objectId[ray]][((2047-(int)(2048*h))<<11)+objectU[ray]];
                    if((q>>>24)>0)p=mix(p,q,q>>>24);
                }
            }
            int e=(vignette[idx+i]&255)*opacity>>8;
            frameBuf[idx+i]=e==0?p:mix(p,tintColor,e);
        }
    }
    static final ForkJoinPool workers=new ForkJoinPool(max(1,min(12,Runtime.getRuntime().availableProcessors()-1)));
    void render(){
        int w=min(2560,max(960,getWidth())),h=min(1440,max(540,getHeight()));
        if(w!=width||h!=height){
            width=w;height=h;screen=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);frameBuf=pixels(screen);
            vignette=new byte[w*h];
            for(int i=0;i<h;i++)for(int j=0;j<w;j++){
                double radius=hypot(j-w*.5,i-h*.5)/hypot(w*.5,h*.5);
                vignette[i*w+j]=(byte)min(255,max(0,(radius-.43)*447));
            }
        }
        tintColor=hurt>0?0xe20e08:pulse>.22?0x00faf8:0x000410;
        opacity=hurt>0?(int)(hurt*410):pulse>.22?(int)((pulse-.22)*495):105;
        cp=(float)cos(pitch);sp=(float)sin(pitch);forwardX=(float)cos(yaw);forwardY=(float)sin(yaw);
        focal=height*.80f;
        cast();
        workers.submit(()->java.util.stream.IntStream.range(0,height).parallel().forEach(this::scan)).join();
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
    double uiScale(){return min(getWidth()/1280.,getHeight()/720.);}
    boolean full,switching;
    Rectangle previousBounds;
    void fullscreen(){
        if(switching||test)return;
        JFrame window=(JFrame)SwingUtilities.getWindowAncestor(this);
        if(window==null)return;
        switching=true;keys.clear();
        Rectangle display=window.getGraphicsConfiguration().getBounds();
        if(!full)previousBounds=window.getBounds();
        full=!full;
        window.dispose();window.setUndecorated(full);
        window.setBounds(full?display:previousBounds);
        window.setVisible(true);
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
    void title(Graphics2D g){
        g.setPaint(new GradientPaint(580,0,new Color(0,6,19,0),970,0,new Color(0,7,17,216)));
        g.fillRect(0,0,1280,720);
        label(g,"深廊：符文回响",976,126,52,WHITE);
        label(g,"R U N E    E C H O E S",976,170,20,GOLD);
        label(g,"解开三座祭坛，寻回失落的符文",976,225,18,ICE);
        for(int i=0;i<3;i++){
            int j=i;
            button(g,772,260+i*68,408,LEVEL[i]+"      "+SIZE[i]+" × "+SIZE[i]+"      "+(1+i*2)+" 名守卫",()->begin(j,demo?DEMO:System.currentTimeMillis()));
        }
        box(g,850,478,18,18,demo?ICE:DARK,GOLD);
        label(g,"固定演示种子   20261222",993,494,17,over(832,465,292,48)?ICE:DIM);
        buttons.add(new Button(new Rectangle(832,465,292,48),()->demo=!demo));
        button(g,772,544,195,"新手教程",this::help);
        button(g,985,544,195,full?"窗口化  F11":"全屏  F11",this::fullscreen);
        label(g,"F 交互   ·   左键脉冲   ·   M 地图   ·   Esc 暂停",976,655,17,WHITE);
    }
    int page,lesson=-1;
    Mode back;
    void help(){page=0;back=mode;change(Mode.GUIDE);}
    void guide(Graphics2D g){
        g.setColor(new Color(0,5,14,160));g.fillRect(0,0,1280,720);
        g.drawImage(art.frame,200,63,880,594,null);
        String[] headings={"走进星空下的迷宫","跟着罗盘找祭坛","三种机关","面对守卫","穿过传送门"};
        String[][] lines={
            {"按 W 前进，S 后退，A 和 D 左右移动。","按住 Shift 可以加速。","移动鼠标环视，上移鼠标仰望银河。","F11 切换全屏，Esc 暂停或继续。"},
            {"罗盘朝上时，目标就在前方。","箭头指的是直线方向，遇到墙要绕行。","按 M 查看走过的路，再按可隐藏或恢复。","靠近发光的祭坛，面向它按 F 解谜。"},
            {"石板  ·  点击翻转十字范围，点亮全部九块。","回响  ·  等闪光结束，按记忆依次点击。","导管  ·  旋转管道，把左上接到右下。","返回会保留进度，重置可从头尝试。"},
            {"对准近处的守卫，按鼠标左键释放脉冲。","首次命中使其眩晕，半秒后再击中可驱散。","起点和祭坛格能回满生命。","失去三颗心会回到起点，符文仍在。"},
            {"三枚符文集齐后，罗盘会指向出口。","按 M 放大地图，寻找金色标记。","靠近开启的星门，面向它按 F 离开。","没有时间限制，别忘了偶尔抬头看星空。"}
        };
        label(g,"新手教程     /     0"+(page+1)+"     ·     05",640,139,18,GOLD);
        label(g,headings[page],640,201,35,WHITE);
        if(page==0)g.drawImage(art.menu,284,260,548,498,90,120,1460,1355,null);
        else if(page==2)for(int i=1;i<=3;i++)gem(g,i,412,235+70*i,77,true);
        else g.drawImage(art.preview[page==1?0:page==3?2:1],284,247,264,264,null);
        for(int i=0;i<4;i++)label(g,lines[page][i],779,295+58*i,18,i==3?ICE:WHITE);
        button(g,294,552,188,"返回",()->change(back));
        if(page>0)button(g,546,552,188,"上一页",()->page--);
        button(g,798,552,188,page==4?"完成":"下一页",()->{if(page==4)change(back);else page++;});
    }
    void lesson(Graphics2D g){
        String[] tasks={"按 W 向前走，或用 A、S、D 移动","向上移动鼠标，抬头寻找月亮和银河","按 M 打开大地图，查看走过的通道","点击左键释放脉冲，收起地图","跟随罗盘找到祭坛，靠近后按 F"};
        int y=mapMode==1?617:509;
        if(facing()>=0||notice>0)return;
        box(g,382,y,516,80,new Color(1,12,24,210),GOLD);
        label(g,"新手引导   "+(lesson+1)+" / 5       ·       Tab 跳过",640,y+26,15,GOLD);
        label(g,tasks[lesson],640,y+59,20,WHITE);
    }
    void advance(int step){
        if(lesson==step){
            lesson++;if(lesson==3)mapMode=1;
            if(lesson==4)mapMode=0;
            if(lesson==5)lesson=-1;
        }
    }
    void overlay(Graphics2D g){
        g.setColor(new Color(0,5,12,153));g.fillRect(0,0,1280,720);
        g.drawImage(art.frame,260,60,760,600,null);
        if(mode==Mode.PUZZLE){panel(g);return;}
        boolean win=mode==Mode.WIN;
        gem(g,1,640,137,72,true);
        label(g,win?"你已带着三枚符文离开深廊":"游戏暂停",640,223,36,WHITE);
        label(g,LEVEL[level]+"    ·    用时 "+(int)elapsed/60+" 分 "+(int)elapsed%60+" 秒    ·    种子 "+seed,640,271,18,GOLD);
        if(!win){
            button(g,470,307,340,"继续游戏",()->change(Mode.PLAY));
            button(g,286,307,163,"新手教程",this::help);
            button(g,831,307,163,full?"窗口  F11":"全屏  F11",this::fullscreen);
        }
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
            if(inv>0)glow(g,a,616,30,GOLD);
            gem(g,0,a,616,51,i<hp);
            gem(g,i+1,a,669,49,done[i]);
        }
        int t=target(),c=sites[t];
        Graphics2D a=(Graphics2D)g.create();a.translate(640,49);a.rotate(atan2(cy(c)-y,cx(c)-x)-yaw);
        a.setColor(DARK);a.fillOval(-26,-26,52,52);a.setColor(GOLD);a.drawOval(-26,-26,52,52);
        a.setColor(ICE);poly(a,true,0,-20,11,13,0,7,-11,13);a.dispose();
        label(g,NAME[t],641,101,16,Color.BLACK);label(g,NAME[t],640,100,16,WHITE);
        int i=facing();
        String msg=i<0?"":i==3?(count==3?"[F] 进入传送门":"还需 "+(3-count)+" 枚符文"):done[i]?"已解封":"[F] 启动符文机关";
        if(notice>0)msg=message;
        if(!msg.isEmpty()){box(g,465,612,350,54,DARK,GOLD);label(g,msg,640,647,21,ICE);}
        if(mapMode!=2)map(g);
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
            if(mode==Mode.PLAY||screen==null||width!=min(w,2560)||height!=min(h,1440))render();
            g.drawImage(screen,0,0,w,h,null);

        }
        double s=uiScale();g.translate((w-1280*s)/2,(h-720*s)/2);g.scale(s,s);
        if(mode==Mode.MENU)title(g);
        else if(mode==Mode.GUIDE)guide(g);
        else if(mode==Mode.PLAY){hud(g);if(lesson>=0)lesson(g);}
        else overlay(g);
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
        double scale=uiScale();mx=(int)((e.getX()-getWidth()*.5)/scale+640);my=(int)((e.getY()-getHeight()*.5)/scale+360);
        if(mode!=Mode.PLAY){repaint();return;}
        int dx=e.getX()-lastX,dy=e.getY()-lastY;
        if(dx==0&&dy==0)return;
        if(abs(dx)<=1&&abs(dy)<=1&&robot!=null&&abs(e.getX()-getWidth()/2)<=1&&abs(e.getY()-getHeight()/2)<=1)return;
        yaw+=dx*.0022;pitch=max(-1.32,min(1.48,pitch-dy*.0022));if(pitch>.49)advance(1);
        lastX=e.getX();lastY=e.getY();
        if(robot!=null)center();
    }
    void press(int k){
        if(!keys.add(k))return;

        if(k==VK_F11){fullscreen();keys.add(k);return;}
        if(k==VK_ESCAPE){
            if(mode==Mode.GUIDE){change(back);keys.add(k);return;}
            if(mode==Mode.PLAY)change(Mode.PAUSE);
            else if(mode==Mode.PAUSE||mode==Mode.PUZZLE)change(Mode.PLAY);
            keys.add(k);
        }else if(mode==Mode.PLAY){
            if(k==VK_M){mapMode=(mapMode+1)%3;if(mapMode==1)advance(2);}
            if(k==VK_TAB){lesson=-1;mapMode=0;}
            if(k==VK_F)interact();
        }
    }
    MazeGame(boolean testing){
        test=testing;setPreferredSize(new Dimension(1280,720));setFocusable(true);setFocusTraversalKeysEnabled(false);if(art==null)art=new Art();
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
                if(mode==Mode.PLAY){fire();return;}
                moveMouse(e);
                for(Button b:buttons)if(b.area.contains(mx,my)){b.action.run();repaint();break;}
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter(){
            public void focusLost(FocusEvent e){keys.clear();if(!switching&&mode==Mode.PLAY)change(Mode.PAUSE);}
        });
        previous=System.nanoTime();
        timer=new javax.swing.Timer(16,e->{
            long now=System.nanoTime();tick(min(.05,(now-previous)*1e-9));previous=now;if(mode==Mode.PLAY||mode==Mode.PUZZLE&&active==1)repaint();
        });
    }
    public static void main(String[] args){
        art=new Art();
        SwingUtilities.invokeLater(()->{
            JFrame frame=new JFrame("深廊：符文回响");
            MazeGame game=new MazeGame(false);
            frame.setContentPane(game);frame.setResizable(false);frame.pack();
            frame.setLocationRelativeTo(null);frame.setIconImage(art.gems[1]);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter(){
                public void windowClosing(WindowEvent e){
                    game.timer.stop();workers.shutdown();game.audio.shutdownNow();
                    for(SourceDataLine l:game.lines)try{l.close();}catch(Exception ignored){}
                }
            });
            frame.setVisible(true);game.requestFocusInWindow();game.timer.start();
        });
    }
}

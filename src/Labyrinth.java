import java.awt.*;
import java.util.*;
import static java.lang.Math.*;

// A seeded walk on a 3x3 district graph. Every vault has a south entrance
// and one north outlet in its local frame. Only used graph edges are carved.
final class Labyrinth {
    static final int N=37;
    static final int ECHO=0,TIDE=1,ORBIT=2,LIGHT=3,SHADE=4,MOON=5,CONFLUENCE=6;
    static final String[] names={"听石滩","双潮渠","回转庭","折光殿","留影廊","观月台","沉星渡"};
    final MazeGame g;
    final int[] side={1,N,-1,-N},forward={-N,1,N,-1};
    final int[] owners=new int[N*N], gaps=new int[N*N];
    final Chamber[] rooms;
    final int[] route;
    int checkpoint,near=-1,hint;
    void survey(Graphics2D p,int size,int x,int y){
        for(int i=0;i<rooms.length;i++){
            Chamber r=rooms[i];if(id()!=i&&!r.passed)continue;
            for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++){
                int j=r.cell(u,v);
                p.setColor(!r.floating(u,v)?new Color(0x0b2738):g.seen[j]?MazeGame.DIM:new Color(0x425569));
                p.fillRect(x+j%N*size,y+j/N*size,size,size);
            }
            int door=r.cell(r.type==ORBIT?-2:0,-2);
            p.setColor(MazeGame.GOLD);MazeGame.diamond(p,x+door%N*size+size/2,y+door/N*size+size/2,max(2,size/3),true);
        }
    }
    double z,hintTime,titleTime;
    Labyrinth(MazeGame game){
        g=game;g.n=N;g.dir=forward;
        g.seen=new boolean[N*N];g.wall=new int[N*N];Arrays.fill(g.wall,1);
        Arrays.fill(owners,-1);
        route=new int[5+g.level];rooms=new Chamber[route.length];
        if(!walk(0,g.rng.nextInt(9),0))throw new IllegalStateException();
        ArrayList<Integer> types=new ArrayList<>(Arrays.asList(TIDE,ORBIT,LIGHT,MOON));
        if(g.level>0)types.add(SHADE);
        Collections.shuffle(types,g.rng);types.add(0,ECHO);
        if(g.level==2)types.add(CONFLUENCE);
        for(int i=0;i<route.length;i++){
            int a=route[i],out=i+1<route.length?direction(route[i+1]-a):direction(a-route[i-1]);
            int c=6+12*(a%3)+N*(6+12*(a/3));
            Chamber r=rooms[i]=new Chamber(c,out,types.get(i));
            for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++){
                int j=r.cell(x,y);carve(j);owners[j]=i;
                if(!r.solid(x,y))gaps[j]=1;
            }
            if(r.type==ORBIT){
                r.line(-2,-3,-2,-4);r.line(-2,-4,0,-4);
            }else r.line(0,-3,0,-4);
            carve(r.cell(0,-5));
            if(i+1<route.length)carve(r.cell(0,-6));
            else g.sites=new int[]{rooms[0].c,rooms[1].c,rooms[2].c,r.cell(0,-5)};
            int inlet=i==0?2:(direction(route[i-1]-a)-out+4)%4;
            if(i==0){r.line(0,3,0,5);continue;}
            // The inner lintel responds to the sword. The longer outer gallery
            // remains traversable without discovering the hidden connection.
            if(inlet!=2){
                int k=inlet==1?1:-1;
                r.line(5*k,0,4*k,0);r.line(4*k,0,4*k,5);r.line(4*k,5,0,5);
                if(g.rng.nextBoolean()){
                    r.line(4*k,2,5*k,2);r.line(5*k,2,5*k,5);r.line(5*k,5,4*k,5);
                    g.wall[r.cell(4*k,3)]=1;
                }
            }
            int k=inlet==2?r.mirror*2:inlet==1?-2:2;
            r.line(0,5,k,5);r.line(k,5,k,3);r.line(k,3,0,3);
            gaps[r.cell(0,4)]=-1;
            if(g.rng.nextBoolean()){
                r.line(0,5,-k,5);r.line(-k,5,-k,3);r.line(-k,3,0,3);
            }
        }
        g.start=checkpoint=rooms[0].cell(0,4);
        g.guards=new MazeGame.Guard[MazeGame.CAP[g.level]];
        ArrayList<Integer> patrol=new ArrayList<>();
        int[] distances=g.bfs(g.start,false);
        for(int i=0;i<g.wall.length;i++)if(distances[i]>=5&&!safe(i))patrol.add(i);
        Collections.shuffle(patrol,g.rng);
        for(int j=0;j<g.guards.length;j++){
            g.guards[j]=g.new Guard(patrol.get(j%patrol.size()));
            if(j>=MazeGame.INITIAL[g.level])g.guards[j].hits=2;
        }
        g.spawnClock=g.delay();
    }
    void carve(int c){g.wall[c]=0;}
    int direction(int d){return d==-3?0:d==1?1:d==3?2:3;}
    boolean walk(int i,int a,int mask){
        if(a<0||a>=9||(mask&(1<<a))!=0)return false;
        route[i]=a;if(i==route.length-1)return true;
        var ds=new ArrayList<>(Arrays.asList(-3,1,3,-1));Collections.shuffle(ds,g.rng);
        for(int d:ds)if(!(d==1&&a%3==2||d==-1&&a%3==0)&&walk(i+1,a+d,mask|1<<a))return true;
        return false;
    }
    boolean safe(int i){return owners[i]>=0||i==checkpoint||i==g.start||g.span(i,g.sites[3])<=1;}
    final class Chamber{
        final int c,rot,type,a,b,mirror;
        int left,right,phase,echoes;
        boolean unlocked,passed,resonating;
        double secret;
        boolean atSeal(){return this!=rooms[0]&&abs(u())<.78&&abs(v()-4)<1.85;}
        double turn,ping=-10,lit;
        Chamber(int center,int orientation,int kind){
            c=center;rot=orientation;type=kind;
            a=g.rng.nextBoolean()?1:-1;b=-a;mirror=g.rng.nextBoolean()?1:-1;
            left=1+g.rng.nextInt(3);right=1+g.rng.nextInt(3);
        }
        int cell(int u,int v){return c+u*side[rot]-v*forward[rot];}
        void line(int x,int y,int endX,int endY){
            for(;;){carve(cell(x,y));if(x==endX&&y==endY)return;x+=Integer.compare(endX,x);y+=Integer.compare(endY,y);}
        }
        double u(double x,double y){return switch(rot){case 0->x-g.cx(c);case 1->y-g.cy(c);case 2->g.cx(c)-x;default->g.cy(c)-y;};}
        double v(double x,double y){return switch(rot){case 0->y-g.cy(c);case 1->g.cx(c)-x;case 2->g.cy(c)-y;default->x-g.cx(c);};}
        double u(){return u(g.x,g.y);}
        double v(){return v(g.x,g.y);}
        boolean solid(int x,int y){
            return switch(type){
                case ECHO,TIDE,CONFLUENCE -> abs(y)!=1;
                case ORBIT -> y==2&&x==0 || y==-2&&x>=0 || x==2&&y<=0 || x==-2&&y<=0;
                case LIGHT,SHADE -> y>=0||y==-2;
                default -> true;
            };
        }
        boolean floating(int x,int y){
            if(solid(x,y))return true;
            return switch(type){
                case ECHO -> x==(y==1?a:b)&&(echoes&(y==1?1:2))!=0;
                case TIDE,CONFLUENCE -> x==(y==1?a:b)&&(y==1?turn==1:turn==0)&&(type==TIDE||(echoes&(y==1?1:2))!=0);
                case ORBIT -> turn==0&&x==0&&abs(y)<=1||turn==1&&y==0&&abs(x)<=1;
                case LIGHT,SHADE -> x==0&&lit==1;
                default -> false;
            };
        }
        double height(double x,double y){
            if(type!=MOON)return 0;
            if(abs(x-2*a)<.5&&y>=-.5&&y<1.5)return .36*(1.5-y);
            if(z>.5&&y<-.5&&y>=-1.5)return .72;
            return 0;
        }
        boolean aligned(){
            double du=-u(),dv=-2.36-v(),angle=atan2(dv,du)+rot*PI/2;
            return z>.68&&abs(u())<.39&&abs(v()+1)<.46&&cos(g.yaw-angle)*cos(g.pitch)>.95;
        }
        boolean near(double x,double y){return hypot(u()-x,v()-y)<.67;}
        int control(){
            return switch(type){
                case TIDE,CONFLUENCE -> v()>1.61&&near(-1.7*a,2)?1:abs(v())<.39&&near(1.72*a,0)?2:0;
                case ORBIT -> v()< -1.61&&near(.77,-2)?1:0;
                case LIGHT -> near(-1.5,.42)?1:near(1.5,.42)?2:0;
                case SHADE -> near(-1.66,1)?1:near(1.66,1)?2:0;
                case MOON -> aligned()?1:0;
                default -> 0;
            };
        }
        boolean obstacle(double x,double y){
            return switch(type){
                case TIDE,CONFLUENCE -> hypot(x+1.7*a,y-2)<.24||hypot(x-1.72*a,y)<.24;
                case ORBIT -> hypot(x-.77,y+2)<.23;
                case LIGHT -> hypot(abs(x)-1.5,y-.42)<.225;
                case MOON -> !unlocked&&y< -2.28;
                default -> false;
            };
        }
        void strike(){
            ping=g.elapsed;
            if(type==ECHO||type==CONFLUENCE){
                int before=echoes;
                if(v()>1.45)echoes|=1;
                if(abs(v())<.55)echoes|=2;
                if(before!=echoes)g.sound(10);
            }
            if(type==MOON&&aligned())unlock();
        }
        void unlock(){
            if(!unlocked){unlocked=true;g.sound(4);hint=0;hintTime=0;}
        }
        void use(){
            int k=control();if(k==0||passed||unlocked)return;
            hint=0;hintTime=0;
            switch(type){
                case ORBIT,TIDE,CONFLUENCE -> {if(turn==phase){phase=1-phase;g.sound(3);}}
                case LIGHT -> {
                    if(k==1)left=(left+1)%4;else right=(right+1)%4;
                    g.sound(6+(k==1?left:right));if(left==0&&right==0)unlock();
                }
                case SHADE -> {phase=k;g.sound(7);}
                case MOON -> unlock();
            }
        }
        void update(double dt){
            if(resonating&&secret<1){secret=min(1,secret+dt*1.3);if(secret==1)g.wall[cell(0,4)]=0;}
            if(turn!=phase&&type!=SHADE)turn=phase==1?min(1,turn+dt*.82):max(0,turn-dt*.82);
            if(unlocked)lit=min(1,lit+dt*1.45);
            if(type==SHADE&&!unlocked&&phase>0&&near(phase==1?1.66:-1.66,1))unlock();
        }
    }
    int id(){return owners[g.cell()];}
    void resetPosition(){
        g.x=g.cx(checkpoint);g.y=g.cy(checkpoint);z=0;g.pitch=.04;
        Chamber r=rooms[0];for(Chamber s:rooms)if(s.cell(0,-4)==checkpoint)r=s;
        g.yaw=(r.rot-1)*PI/2;g.seen[checkpoint]=true;
        if(checkpoint!=g.start){int next=g.cell()+forward[r.rot];for(MazeGame.Guard h:g.guards)if(h.spawn==next||h.spawn==checkpoint)h.hits=2;}
    }
    boolean free(double x,double y){
        for(double dx:new double[]{-.08,.08})for(double dy:new double[]{-.08,.08}){
            double xx=x+dx,yy=y+dy;int j=(int)xx+N*(int)yy;
            if(g.wall[j]!=0)return false;
            if(owners[j]>=0){
                Chamber r=rooms[owners[j]];double u=r.u(xx,yy),v=r.v(xx,yy);
                if(!r.floating((int)floor(u+.5),(int)floor(v+.5))||r.obstacle(u,v))return false;
                if(r.type==MOON&&(abs(r.height(u,v)-z)>.12||z<.45&&hypot(abs(u)-2.27,v+1)<.12))return false;
            }else if(z>.08)return false;
        }
        return true;
    }
    void tick(double dt){
        int here=id();
        hintTime-=dt;titleTime-=dt;
        for(int i=0;i<rooms.length;i++){
            Chamber r=rooms[i];r.update(dt);
            if(here==i){
                z=r.height(r.u(),r.v());
                if(near!=i){near=i;titleTime=2.4;hint=0;hintTime=0;}
            }
            if(!r.passed&&g.cell()==r.cell(0,-4)){
                r.passed=true;checkpoint=g.cell();g.hp=3;g.sound(4);g.count++;hintTime=titleTime=0;
            }
        }
        if(here<0)z=0;
        if(g.cell()==g.sites[3]&&g.count==rooms.length&&g.dist(g.sites[3])<.39){g.change(MazeGame.Mode.WIN);g.sound(5);return;}
        if((g.spawnClock-=dt)<=0){g.reinforce();g.spawnClock=g.delay();}
        for(MazeGame.Guard guard:g.guards)guard.step(dt);
    }
    void interact(){if(id()>=0)rooms[id()].use();}
    void strike(){
        if(id()>=0)rooms[id()].strike();
        for(Chamber r:rooms)if(r.atSeal()&&!r.resonating){
            r.resonating=true;g.sound(10);
        }
    }
    void reset(){
        if(id()<0||rooms[id()].passed)return;
        Chamber r=rooms[id()];r.turn=r.phase=r.echoes=0;r.left=r.right=1;
        r.unlocked=false;r.lit=0;z=0;hintTime=0;hint=0;
        g.x=g.cx(r.cell(0,2));g.y=g.cy(r.cell(0,2));g.yaw=(r.rot-1)*PI/2;g.pitch=0;g.say("复位");
    }
    int[] layout(){
        int[] out=Arrays.copyOf(g.sites,4+N*N);
        System.arraycopy(gaps,0,out,4,N*N);return out;
    }
    void state(double[] f){
        f[90]=z;f[91]=rooms.length;f[10]=g.count==rooms.length?1:0;
        int j=92,index=0;
        for(Chamber r:rooms){
            f[j++]=r.c;f[j++]=r.rot;f[j++]=r.type;f[j++]=r.a;f[j++]=r.turn;f[j++]=r.echoes;
            f[j++]=r.left;f[j++]=r.right;f[j++]=r.phase;f[j++]=r.lit;f[j++]=g.elapsed-r.ping;f[j++]=r.passed?1:0;
            f[180+index++]=r==rooms[0]?-1:r.secret;
        }
    }
    String help(Chamber r){
        if(r.passed)return "沿金色门楣前行";
        int k=min(2,max(0,hint-1));
        return switch(r.type){
            case ECHO -> new String[]{"水下有空心石","两道水沟各有一块响石","在岸上和中洲分别挥剑，走过发光石板"}[k];
            case ORBIT -> new String[]{"转桥只连两岸","先过桥，观察对岸的侧廊","在对岸转桥，绕到侧面，再横穿水池"}[k];
            case TIDE -> new String[]{"两条水渠此消彼长","岸边和中洲各有一只轮盘","先调水过第一条渠，到中洲再调回去"}[k];
            case CONFLUENCE -> new String[]{"沉石既要浮力，也要共鸣","在每个轮盘旁试试挥剑","两岸分别调水并挥剑，再走亮起的石板"}[k];
            case LIGHT -> new String[]{"追随金色光束","让两块镜面依次接住光","先让光穿过两面镜，再照向远岸星环"}[k];
            case SHADE -> new String[]{"一人如何同时踏上两块石板？","站在石板上按 F 留下残影","留影后，自己走到另一块石板上"}[k];
            default -> new String[]{"试着走到头顶的桥上","让两轮月环在视野中重合","沿侧坡上桥，到中央面朝双环，按 F 再原路下桥"}[k];
        };
    }
    void hud(Graphics2D p){
        if(g.mapMode==1){
            p.setColor(new Color(0,8,16,217));p.fillRect(0,0,1280,720);
            g.map(p);g.label(p,"深廊    "+g.count+" / "+rooms.length,640,62,21,MazeGame.PEARL);
            g.label(p,"种子    "+g.seed,640,671,15,MazeGame.DIM);return;
        }
        p.setColor(MazeGame.PEARL);p.fillOval(638,358,4,4);
        for(int j=0;j<3;j++)g.star(p,49+j*28,666,11,j<g.hp?new Color(0xffb6a3):MazeGame.DIM);
        for(int i=0;i<rooms.length;i++){p.setColor(rooms[i].passed?MazeGame.GOLD:MazeGame.DIM);MazeGame.diamond(p,44+18*i,635,5,rooms[i].passed);}
        if(g.mapMode==0)g.map(p);
        int i=id();String msg="";
        if(i>=0){
            Chamber r=rooms[i];
            if(titleTime>0){g.print(p,names[r.type],640,96,30,MazeGame.PEARL);g.thread(p,640,110,91);}
            if(hintTime>0)msg=help(r);
            else if(!r.passed&&!r.unlocked){
                if(r.control()!=0)msg=switch(r.type){
                    case ORBIT->"F   转桥";case SHADE->"F   留影";case LIGHT->"F   转镜";case MOON->"F   合月";default->"F   分水";};
                else if((r.type==ECHO||r.type==CONFLUENCE)&&((r.v()>1.5&&(r.echoes&1)==0)||(abs(r.v())<.5&&(r.echoes&2)==0)))msg="左键   回响";
                else if(r.type==MOON&&z>.6)msg="双环合一";
            }
        }else if(hintTime>0)msg="循金色门楣前行，挥剑叩响铜门";
        else if(g.elapsed<5)msg="WASD   移动      H   提示";
        for(Chamber r:rooms)if(!r.resonating&&r.atSeal())msg="左键   叩响";
        g.flashText(p,g.notice>0?g.message:msg,650,1);
    }
}

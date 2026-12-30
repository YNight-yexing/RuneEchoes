package runeechoes;

import static java.awt.event.KeyEvent.*;
import static java.lang.Math.*;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.util.*;
import java.util.concurrent.*;

import javax.swing.*;

public class MazeGame extends JPanel {
    static final String[] LEVEL = {"轻松", "标准", "困难"};
    static final long DEMO = 20261222L;
    static final Color GOLD = new Color(0xeac282),
            ICE = new Color(0x74fff4),
            WHITE = new Color(0xe0eeef),
            DIM = new Color(0x94aebb),
            DARK = new Color(5, 15, 24, 239);

    enum Mode {
        MENU,
        PLAY,
        PAUSE,
        WIN,
        GUIDE
    }

    Mode mode = Mode.MENU;
    int level, n, start, mapMode, mx, my, hp, count;
    long seed;
    boolean demo, test, remote;
    Random rng;
    int[] wall, dir, sites;
    boolean[] seen;
    Guard[] guards;
    double x, y, yaw, pitch, elapsed, inv, hurt, pulse, notice;
    double gameSeconds;

    String clockText() {
        int s = (int) gameSeconds;
        return String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }

    String message = "";
    Set<Integer> keys = new HashSet<>();
    Robot robot;
    Cursor hidden;
    javax.swing.Timer timer;
    long previous, lastMenuFrame;

    int cell() {
        return (int) y * n + (int) x;
    }

    double cx(int c) {
        return c % n + .5;
    }

    double cy(int c) {
        return c / n + .5;
    }

    double dist(int c) {
        return hypot(cx(c) - x, cy(c) - y);
    }

    int degree(int c) {
        int k = 0;
        for (int d : dir) if (wall[c + d] == 0) k++;
        return k;
    }

    boolean safe(int c) {
        return weave.safe(c);
    }

    // One-dimensional cell ids. BFS also supplies a distance field for guards.
    int[] bfs(int origin, boolean avoidSafeZones) {
        return DistanceField.compute(wall, dir, origin, cell -> !avoidSafeZones || !safe(cell));
    }

    static final int[] CAP = {5, 10, 12}, INITIAL = {3, 6, 8};
    double spawnClock;

    double delay() {
        return switch (level) {
            case 0 -> 14 + rng.nextDouble() * 6;
            case 1 -> 8 + rng.nextDouble() * 5;
            default -> 8 + rng.nextDouble() * 3;
        };
    }

    int span(int a, int b) {
        return max(abs(a % n - b % n), abs(a / n - b / n));
    }

    void reinforce() {
        if (level == 2) {
            int near = 0;
            for (Guard g : guards) if (g.hits < 2 && span(g.at, cell()) <= 5 && ++near >= 3) return;
        }
        int[] range = bfs(cell(), false);
        Guard slot = null;
        for (Guard g : guards)
            if (g.hits >= 2) {
                slot = g;
                break;
            }
        if (slot == null)
            for (Guard g : guards)
                if (range[g.at] > 16 && (slot == null || range[g.at] > range[slot.at])) slot = g;
        if (slot == null) return;
        int pick = -1, num = 0;
        next:
        for (int i = 0; i < n * n; i++) {
            if (range[i] < (level == 2 ? 6 : 4)
                    || range[i] > 12
                    || safe(i)
                    || dist(i) < 3
                    || clear(x, y, cx(i), cy(i))) continue;
            for (Guard g : guards) if (g.hits < 2 && span(i, g.at) < 2) continue next;
            if (rng.nextInt(++num) == 0) pick = i;
        }
        if (pick > 0) {
            slot.spawn = pick;
            slot.hits = 0;
            slot.reset();
        }
    }

    Weave weave;

    void begin(int difficulty, long value) {
        weave = null;
        level = difficulty;
        seed = value;
        rng = new Random(seed);
        dirty = true;
        mapMode = count = 0;
        gameSeconds = elapsed = notice = hurt = pulse = bounce = spark = 0;
        weave = new Weave(this);
        respawn();
        change(Mode.PLAY);
    }

    void respawn() {
        x = y = 1.5;
        hp = 3;
        inv = 1;
        locked = false;
        held = bounce = spark = 0;
        pitch = .213;
        yaw = wall[start + 1] == 0 ? 0 : PI / 2;
        seen[start] = true;
        weave.resetPosition();
        for (Guard g : guards) g.reset();
    }

    boolean clear(double ax, double ay, double bx, double by) {
        int steps = (int) (hypot(bx - ax, by - ay) * 40) + 1;
        for (int i = 1; i < steps; i++)
            if (wall[(int) (ay + (by - ay) * i / steps) * n + (int) (ax + (bx - ax) * i / steps)]
                    != 0) return false;
        return true;
    }

    boolean free(double a, double b) {
        return weave.free(a, b);
    }

    void say(String s) {
        message = s;
        notice = 2.6;
    }

    class Guard {
        int spawn, at, to, back, hits;
        double a, b, stun, chase, cool, windup;

        Guard(int c) {
            spawn = c;
            reset();
        }

        void reset() {
            at = to = spawn;
            back = -1;
            a = cx(at);
            b = cy(at);
            stun = chase = cool = windup = 0;
        }

        double range() {
            return hypot(a - x, b - y);
        }

        void step(double dt) {
            if (hits >= 2) return;
            stun -= dt;
            cool -= dt;
            chase -= dt;
            if (stun > 0) return;
            double r = range();
            if (safe(cell())) chase = 0;
            else if (r < 1.8
                    || (r <= 6 && ((int) a == (int) x || (int) b == (int) y) && clear(a, b, x, y)))
                chase = 4;
            if (r < .7 && inv <= 0 && cool <= 0 && !safe(cell()) && clear(a, b, x, y)) {
                if (windup == 0) {
                    windup = .38;
                    return;
                }
                windup -= dt;
                if (windup > 0) return;
                windup = 0;
                sound(3);
                hp--;
                inv = 1;
                cool = 1.2;
                hurt = .4;
                if (hp == 0) {
                    respawn();
                    say("回到印记");
                    return;
                }
            }
            windup = 0;
            double dx = cx(to) - a,
                    dy = cy(to) - b,
                    len = hypot(dx, dy),
                    v = dt * (chase > 0 ? .91 : .53);
            if (len > v) {
                a += dx * v / len;
                b += dy * v / len;
                return;
            }
            a = cx(to);
            b = cy(to);
            if (to != at) back = at;
            at = to;
            int[] path = chase > 0 ? bfs(cell(), true) : null;
            if (path != null && path[at] == 0) return;
            int k = 0;
            for (int d : dir) {
                int j = at + d;
                if (wall[j] != 0 || safe(j)) continue;
                if (path != null && path[at] > 0) {
                    if (path[j] == path[at] - 1) {
                        to = j;
                        return;
                    }
                } else if (j != back && rng.nextInt(++k) == 0) to = j;
            }
            if (to == at && back >= 0) to = back;
        }

        void push() {
            spark = .32;
            sx = a;
            sy = b;
            hits++;
            windup = 0;
            stun = 1.5;
            sound(2);
            // Knock back along the current corridor, preserving the next waypoint.
            int dest = hypot(cx(at) - x, cy(at) - y) > hypot(cx(to) - x, cy(to) - y) ? at : to;
            if (at == to) {
                double best = range();
                for (int d : dir)
                    if (wall[at + d] == 0 && !safe(at + d) && dist(at + d) > best) {
                        best = dist(at + d);
                        dest = at + d;
                    }
                to = dest;
            }
            double dx = cx(dest) - a, dy = cy(dest) - b, f = min(1, .43 / max(.001, hypot(dx, dy)));
            a += dx * f;
            b += dy * f;
        }
    }

    void fire() {
        if (pulse > 0 || weave != null && mapMode == 1) return;
        if (weave.inSky()) return;
        weave.strike();
        pulse = .5;
        sound(1);
        for (Guard g : guards)
            if (g.hits < 2
                    && g.range() <= 2.2
                    && (g.a - x) * cos(yaw) + (g.b - y) * sin(yaw) >= .819 * g.range()
                    && clear(x, y, g.a, g.b)) g.push();
    }

    int key(int k) {
        return keys.contains(k) ? 1 : 0;
    }

    void tick(double dt) {
        if (mode != Mode.PLAY) return;
        gameSeconds += dt;
        if (weave != null && mapMode == 1) {
            weave.tip -= dt;
            return;
        }
        dt = min(.05, dt);
        elapsed += dt;
        inv -= dt;
        hurt -= dt;
        pulse -= dt;
        notice -= dt;
        yaw += (key(VK_RIGHT) - key(VK_LEFT)) * dt * 2;
        double u = key(VK_W) - key(VK_S), v = key(VK_D) - key(VK_A);
        spark -= dt;
        if (key(VK_SHIFT) > 0) held += dt;
        else held = 0;
        boolean moving = u != 0 || v != 0;
        if (!moving) locked = false;
        else if (held >= .35) locked = true;
        boolean run = locked || key(VK_SHIFT) > 0 || burst > 0;
        burst -= dt;
        double speed = (run ? 1.76 : 1.02) * dt / max(1, hypot(u, v));
        double ox = x, oy = y;
        double ax = x + (cos(yaw) * u - sin(yaw) * v) * speed,
                by = y + (sin(yaw) * u + cos(yaw) * v) * speed;
        {
            if (free(ax, y)) x = ax;
            if (free(x, by)) y = by;
        }
        if (ox == x && oy == y) {
            locked = false;
            bounce = max(0, bounce - dt * 8);
        } else {
            bounce = min(1, bounce + dt * 7);
            phase += dt * (run ? 16 : 11);
        }
        seen[cell()] = true;
        if (weave != null) {
            weave.tick(dt);
            return;
        }
    }

    // Image resources and software projection
    static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static int[] pixels(BufferedImage b) {
        return ((DataBufferInt) b.getRaster().getDataBuffer()).getData();
    }

    static int rgb(int r, int g, int b) {
        return 0xff000000
                | min(255, max(0, r)) << 16
                | min(255, max(0, g)) << 8
                | min(255, max(0, b));
    }

    static void poly(Graphics2D g, boolean fill, int... p) {
        Polygon q = new Polygon();
        for (int i = 0; i < p.length; i += 2) q.addPoint(p[i], p[i + 1]);
        if (fill) g.fill(q);
        else g.draw(q);
    }

    static void diamond(Graphics2D g, int x, int y, int r, boolean fill) {
        poly(g, fill, x, y - r, x + r, y, x, y + r, x - r, y);
    }

    static void glow(Graphics2D g, int x, int y, int r, Color c) {
        g.setPaint(
                new RadialGradientPaint(
                        x,
                        y,
                        r,
                        new float[] {0, 1},
                        new Color[] {c, new Color(c.getRGB() & 0xffffff, true)}));
        g.fillOval(x - r, y - r, 2 * r, 2 * r);
    }

    static BufferedImage asset(String name) {
        try (var stream = MazeGame.class.getResourceAsStream("/art/" + name + ".png")) {
            return javax.imageio.ImageIO.read(stream);
        } catch (Exception e) {
            throw new IllegalStateException("无法加载材质 " + name, e);
        }
    }

    static BufferedImage scale(BufferedImage src, int w, int h) {
        BufferedImage dst = image(w, h);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    static int shade(int p, int s) {
        return (((p & 0xff00ff) * s >>> 8) & 0xff00ff) | (((p & 65280) * s >>> 8) & 65280);
    }

    static int mix(int a, int b, int t) {
        return shade(a, 256 - t) + shade(b, t);
    }

    static class Art {
        BufferedImage menu = scale(asset("Tide"), 2560, 1440);
        BufferedImage[] gems = new BufferedImage[4];

        Art() {
            BufferedImage atlas = asset("icons");
            int w = atlas.getWidth() / 2, h = atlas.getHeight() / 2;
            for (int i = 0; i < 4; i++)
                gems[i] = scale(atlas.getSubimage(i % 2 * w, i / 2 * h, w, h), 256, 256);
        }
    }

    static Art art;

    static native boolean relics(byte[] bytes);

    static native boolean initGL();

    int library = -1, turn = 0;
    BufferedImage exhibit;
    static final double[][] entries = {
        {1, 0.98159, 0.2219, 1.0},
        {2, 1.0, 0.50141, 0.50424},
        {3, 1.0, 0.27954, 0.26332},
        {4, 1.0, 0.99872, 0.17092},
        {5, 1.0, 0.75294, 0.13575},
        {6, 0.99695, 1.0, 0.5747},
        {7, 1.0, 0.3327, 0.38513},
        {8, 0.40069, 0.12096, 1.0},
        {9, 0.83508, 0.20681, 1.0},
        {10, 0.37584, 0.5906, 1.0},
        {11, 1.0, 0.21538, 1.0},
        {12, 0.46847, 1.0, 0.7027},
        {13, 1.0, 1.0, 0.92308},
        {14, 0.97214, 0.97214, 1.0},
        {15, 1.0, 1.0, 0.89262},
        {16, 1.0, 1.0, 0.54737},
        {28, 0.63327, 0.369, 1.0},
        {29, 0.75133, 0.58714, 1.0},
        {30, 0.78428, 0.61747, 1.0},
        {31, 0.68246, 0.52014, 1.0},
        {32, 1.0, 0.33511, 0.85106},
        {33, 0.91058, 0.15946, 1.0},
        {34, 0.55856, 0.45495, 1.0},
        {35, 0.88244, 0.62465, 1.0},
        {36, 0.7686, 0.87273, 1.0},
        {37, 0.52768, 0.55363, 1.0},
        {38, 0.52212, 0.55752, 1.0},
        {39, 0.52125, 0.32578, 1.0},
        {40, 0.37688, 0.06301, 1.0},
        {41, 0.70393, 0.15983, 1.0},
        {42, 0.37467, 0.19657, 1.0},
        {43, 1.0, 0.22988, 0.57692},
        {44, 1.0, 0.10322, 0.58187},
        {45, 1.0, 0.12439, 1.0},
        {46, 1.0, 0.25425, 1.0},
        {47, 0.61606, 0.75688, 1.0},
        {48, 1.0, 0.16239, 0.99973},
        {49, 0.95147, 1.0, 0.74713},
        {50, 1.0, 0.20764, 1.0},
        {51, 1.0, 0.25304, 1.0},
        {52, 1.0, 0.23596, 1.0},
        {53, 1.0, 0.47013, 1.0},
        {54, 1.0, 1.0, 0.6875},
        {55, 1.0, 0.46629, 1.0},
        {56, 1.0, 1.0, 0.27287},
        {57, 0.17077, 0.17077, 1.0},
        {58, 1.0, 0.64235, 0.85668},
        {59, 1.0, 1.0, 0.21642},
        {60, 0.76296, 0.2363, 1.0},
        {61, 1.0, 0.37711, 0.21391},
        {62, 1.0, 0.21393, 0.52664},
        {63, 1.0, 1.0, 0.926},
        {64, 1.0, 0.87052, 0.2147},
        {65, 0.96018, 0.96018, 1.0},
        {66, 1.0, 0.98201, 0.39568},
        {67, 1.0, 0.1088, 1.0},
        {68, 0.94934, 0.54009, 1.0},
        {69, 1.0, 1.0, 0.97446},
        {70, 1.0, 0.15467, 0.73333},
        {71, 1.0, 0.09, 0.625},
        {72, 0.71721, 0.71721, 1.0},
        {73, 0.9108, 0.59906, 1.0},
        {74, 0.45075, 0.13606, 1.0},
        {75, 1.0, 1.0, 0.9575},
        {76, 1.0, 0.21053, 1.0},
        {77, 1.0, 0.16068, 1.0},
        {78, 1.0, 1.0, 1.0},
        {79, 1.0, 1.0, 1.0},
        {80, 1.0, 0.06229, 0.5},
        {90, 1.0, 0.07475, 1.0},
        {91, 1.0, 0.07475, 1.0},
        {81, 1.0, 0.025, 0.5},
        {82, 1.0, 0.17333, 0.91667},
        {83, 1, .01, 1},
        {84, 1.0, 1.0, 0.01083},
        {85, 1, .01, 1},
        {86, 1, .01, 1},
        {87, 1, .01, 1},
        {88, 1, .01, 1},
        {89, 1.0, 1.0, 1.0}
    };
    static final String[] captions = {
        "001   墙体模块",
        "002   墙砖",
        "003   墙顶压石",
        "004   地面石板",
        "005   地面碎石",
        "006   水渠槽体",
        "007   苔藓垫",
        "008   垂根藤条",
        "009   藤叶簇",
        "010   壁灯总成",
        "011   安装盘",
        "012   灯臂及斜撑",
        "013   灯罩顶盖",
        "014   灯笼骨架",
        "015   灯底座",
        "016   灯芯座",
        "028   守卫总成",
        "029   斗篷与裙摆",
        "030   尖顶兜帽",
        "031   骨面具",
        "032   发光眼芯",
        "033   分叉骨角",
        "034   躯干内甲",
        "035   胸肋板",
        "036   肩甲及肩刺",
        "037   上臂衣袖",
        "038   前臂铠甲",
        "039   骨爪",
        "040   守卫钩镰",
        "041   四印侧门总成",
        "042   侧门立柱",
        "043   侧门横梁",
        "044   封门栅栏",
        "045   印记纹章",
        "046   中心星门",
        "047   星门楔石",
        "048   星门嵌轨",
        "049   星门镶钉",
        "050   通用机关盘",
        "051   编号凸钉",
        "052   星点盘",
        "053   悬浮星晶",
        "054   水轮支座",
        "055   水轮轮盘",
        "056   潮桥桥板",
        "057   潮桥导桩",
        "058   升降台总成",
        "059   升降圆盘",
        "060   升台导轨",
        "061   直桥桥段",
        "062   桥栏",
        "063   转桥桥心",
        "064   转桥活动跨",
        "065   聚光台",
        "066   换潮台",
        "067   空中日环",
        "068   水闸瞄准架",
        "069   镜座",
        "070   转镜框",
        "071   反射镜片",
        "072   日端发射器",
        "073   月端接收器",
        "074   残影",
        "075   钟台",
        "076   合月近环",
        "077   合月远环",
        "078   天球与银河",
        "079   月球",
        "080a   山脉 · 近景",
        "080b   山脉 · 中景",
        "080c   山脉 · 远景",
        "081   云海与雾带",
        "082   极光",
        "083   星线与回声",
        "084   水面",
        "085   光束与落点",
        "086   火焰与辉光",
        "087   战斗特效",
        "088   门心涡流",
        "089   星场"
    };

    void exhibit(Graphics2D g, int w, int h) {
        if (exhibit == null && !pending) {
            pending = true;
            int id = library, angle = turn;
            graphics.submit(
                    () -> {
                        try {
                            prepare();
                            var im = image(860, 860);
                            double[] a = new double[1800], e = entries[id];
                            a[1799] = e[0];
                            a[1798] = angle;
                            System.arraycopy(e, 1, a, 1795, 3);
                            draw3D(pixels(im), 860, 860, a);
                            EventQueue.invokeLater(
                                    () -> {
                                        pending = false;
                                        if (id == library && turn == angle) exhibit = im;
                                        repaint();
                                    });
                        } catch (Throwable ex) {
                            EventQueue.invokeLater(
                                    () -> {
                                        pending = false;
                                        library = -1;
                                        JOptionPane.showMessageDialog(this, ex.toString());
                                    });
                        }
                    });
        }
        g.setColor(new Color(3, 4, 9));
        g.fillRect(0, 0, w, h);
        int d = Math.min(w, h);
        if (exhibit != null) g.drawImage(exhibit, (w - d) / 2, 0, d, d, null);
        g.setColor(new Color(241, 204, 134));
        g.setFont(new Font("Microsoft YaHei", 0, 23));
        g.drawString(captions[library], 34, 46);
        g.setFont(g.getFont().deriveFont(16f));
        g.drawString("← → 切换    ↑ ↓ 旋转    Esc 返回", 34, h - 31);
    }

    static native String renderer();

    volatile String gpu = "";
    boolean metrics;
    long fpsStart;
    int fpsCount, fps;

    static native void layout3D(int n, int[] walls, int[] sites);

    static native void texture(int id, int w, int h, byte[] data);

    static native void draw3D(int[] pixels, int w, int h, double[] state);

    static native void ime();

    boolean ready, dirty = true, bob = true, locked, wasMax;
    double burst, held, phase, bounce, spark, sx, sy;
    int width, height;
    BufferedImage screen;
    final ExecutorService graphics =
            Executors.newSingleThreadExecutor(
                    r -> {
                        Thread t = new Thread(r, "Ruins-GL");
                        t.setDaemon(true);
                        return t;
                    });
    boolean pending;
    BufferedImage spare;

    void prepare() {
        if (ready) return;
        if (!initGL()) throw new IllegalStateException("无法建立 OpenGL 上下文");
        gpu = renderer();
        for (int id = 1; id <= 10; id++) {
            int w = 2048, h = id == 3 || id == 7 || id == 10 ? 1024 : 2048;
            try (var stream = MazeGame.class.getResourceAsStream("/art/" + id + ".bin")) {
                byte[] b = stream.readNBytes(w * h * 3);
                if (b.length != w * h * 3) throw new IllegalStateException("材质不完整");
                texture(id, w, h, b);
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        }
        for (int id = 11; id <= 13; id++) {
            BufferedImage img = asset(id == 11 ? "Galaxy" : id == 12 ? "Luna" : "Alpine");
            int w = img.getWidth(), h = img.getHeight();
            int[] rgba = img.getRGB(0, 0, w, h, null, 0, w);
            byte[] rgb = new byte[w * h * 3];
            int k = 0;
            for (int p : rgba) {
                rgb[k++] = (byte) (p >>> 16);
                rgb[k++] = (byte) (p >>> 8);
                rgb[k++] = (byte) p;
            }
            texture(id, w, h, rgb);
        }
        try {
            var origin =
                    new java.io.File(
                            MazeGame.class
                                    .getProtectionDomain()
                                    .getCodeSource()
                                    .getLocation()
                                    .toURI());
            var pack =
                    new java.io.File(
                            origin.isDirectory() ? origin : origin.getParentFile(), "Relics.gz");
            try (var in =
                    new java.util.zip.GZIPInputStream(
                            new java.io.BufferedInputStream(new java.io.FileInputStream(pack)))) {
                if (!relics(in.readAllBytes())) throw new java.io.IOException("损坏的模型包");
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        ready = true;
    }

    void render() {
        if (!test && pending) return;
        boolean fresh = dirty;
        dirty = false;
        int side = n;
        int[] grid = fresh && weave != null ? wall.clone() : wall,
                goals = fresh && weave != null ? weave.layout() : sites;
        double ratio = min(1, min(2560. / max(1, getWidth()), 1440. / max(1, getHeight())));
        int w = max(1, (int) round(getWidth() * ratio)),
                h = max(1, (int) round(getHeight() * ratio));
        double[] a = new double[1410];
        a[0] = x;
        a[1] = y;
        a[2] = yaw;
        a[3] = pitch;
        a[4] = elapsed;
        a[5] = bob ? .0026 * bounce * sin(phase) : 0;
        a[6] = pulse;
        a[11] = guards.length;
        for (int i = 0; i < guards.length; i++) {
            Guard g = guards[i];
            int j = 12 + 4 * i;
            a[j] = g.a;
            a[j + 1] = g.b;
            a[j + 2] = g.hits;
            a[j + 3] = g.stun;
        }
        a[76] = sx;
        a[77] = sy;
        a[78] = spark;
        if (weave != null) weave.state(a);
        if (test) {
            prepare();
            if (fresh) layout3D(side, grid, goals);
            if (width != w || height != h) {
                width = w;
                height = h;
                screen = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            }
            draw3D(pixels(screen), w, h, a);
            return;
        }
        pending = true;
        graphics.execute(
                () -> {
                    try {
                        prepare();
                        if (fresh) layout3D(side, grid, goals);
                        BufferedImage target =
                                spare == null || spare.getWidth() != w || spare.getHeight() != h
                                        ? new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                                        : spare;
                        draw3D(pixels(target), w, h, a);
                        SwingUtilities.invokeLater(
                                () -> {
                                    spare = screen;
                                    screen = target;
                                    width = w;
                                    height = h;
                                    pending = false;
                                    if (mode == Mode.PLAY) {
                                        long now = System.nanoTime();
                                        fpsCount++;
                                        if (now - fpsStart >= 1000000000L) {
                                            fps = (int) round(fpsCount * 1.e9 / (now - fpsStart));
                                            fpsStart = now;
                                            fpsCount = 0;
                                        }
                                    }
                                    repaint();
                                });
                    } catch (Throwable e) {
                        SwingUtilities.invokeLater(
                                () -> {
                                    pending = false;
                                    change(Mode.MENU);
                                    JOptionPane.showMessageDialog(this, e.getMessage());
                                });
                    }
                });
    }

    static final String FONT =
            new Font("Microsoft YaHei", 0, 18).canDisplay('深') ? "Microsoft YaHei" : "SansSerif";

    void label(Graphics2D g, String s, int x, int y, int size, Color c) {
        g.setFont(new Font(FONT, size >= 30 ? 1 : 0, size));
        g.setColor(c);
        g.drawString(s, x - g.getFontMetrics().stringWidth(s) / 2, y);
    }

    boolean over(int a, int b, int w, int h) {
        return mx >= a && my >= b && mx < a + w && my < b + h;
    }

    void box(Graphics2D g, int a, int b, int w, int h, Color fill, Color line) {
        g.setColor(fill);
        g.fillRect(a, b, w, h);
        g.setColor(line);
        g.drawRect(a, b, w, h);
    }

    record Button(Rectangle area, Runnable action) {}

    ArrayList<Button> buttons = new ArrayList<>();

    void button(Graphics2D g, int x, int y, int w, String title, Runnable action) {
        boolean hot = over(x, y, w, 54);
        if (hot) thread(g, x + w / 2, y + 48, w / 2);
        if (hot) star(g, x + 16, y + 27, 7, GOLD);
        label(g, title, x + w / 2, y + 34, 19, hot ? ICE : WHITE);
        buttons.add(new Button(new Rectangle(x, y, w, 54), action));
    }

    double uiScale() {
        return min(getWidth() / 1280., getHeight() / 720.);
    }

    boolean full, switching;
    Rectangle previousBounds;

    void fullscreen() {
        if (switching || test) return;
        JFrame window = (JFrame) SwingUtilities.getWindowAncestor(this);
        if (window == null) return;
        switching = true;
        settling = System.nanoTime() + 275000000L;
        keys.clear();
        Rectangle display = window.getGraphicsConfiguration().getBounds();
        if (!full) {
            wasMax = (window.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0;
            previousBounds = window.getBounds();
        }
        window.setExtendedState(Frame.NORMAL);
        full = !full;
        window.dispose();
        window.setUndecorated(full);
        window.setBounds(full ? display : previousBounds);
        window.setVisible(true);
        if (!full && wasMax) window.setExtendedState(Frame.MAXIMIZED_BOTH);
        SwingUtilities.invokeLater(
                () -> {
                    requestFocusInWindow();
                    if (mode == Mode.PLAY) center();
                    switching = false;
                    previous = System.nanoTime();
                });
    }

    void gem(Graphics2D g, int id, int x, int y, int size, boolean on) {
        if (!on) g.setComposite(AlphaComposite.SrcOver.derive(.29f));
        g.drawImage(art.gems[id], x - size / 2, y - size / 2, size, size, null);
        g.setComposite(AlphaComposite.SrcOver);
    }

    static final String DISPLAY = new Font("SimSun", 0, 26).canDisplay('廊') ? "SimSun" : FONT;
    static final Color PEARL = new Color(0xf7eed8), MIST = new Color(0xc5d1d6);
    int submenu, focus;
    int sensitivity = 100, sliderIndex = -1;
    final java.nio.file.Path prefs =
            java.nio.file.Paths.get(System.getProperty("user.home"), ".RuneEchoes-sensitivity");

    void loadSensitivity() {
        try {
            sensitivity =
                    max(
                            10,
                            min(
                                    1500,
                                    Integer.parseInt(
                                            java.nio.file.Files.readString(prefs).trim())));
        } catch (Exception ignored) {
        }
    }

    void adjust(int value) {
        sensitivity = max(10, min(1500, value));
        try {
            java.nio.file.Files.writeString(prefs, Integer.toString(sensitivity));
        } catch (java.io.IOException ignored) {
        }
    }

    void slider(Graphics2D g, int x, int y) {
        sliderIndex = buttons.size();
        row(g, x, y, "", () -> adjust(100));
        print(g, "灵敏度   " + sensitivity + "%", x, y - 1, 18, PEARL);
        int pos = x - 90 + (sensitivity - 10) * 180 / 1490;
        g.setColor(MIST);
        g.fillRect(x - 90, y + 11, 180, 2);
        g.setColor(GOLD);
        g.fillRect(x - 90, y + 11, pos - x + 90, 2);
        star(g, pos, y + 12, 7, GOLD);
    }

    double time() {
        return System.nanoTime() * 1e-9;
    }

    void print(Graphics2D g, String s, int x, int y, int size, Paint c) {
        g.setFont(new Font(DISPLAY, Font.PLAIN, size));
        g.setPaint(c);
        g.drawString(s, x - g.getFontMetrics().stringWidth(s) / 2, y);
    }

    void star(Graphics2D g, int x, int y, int r, Color c) {
        g.setColor(c);
        int d = max(1, r / 5);
        poly(
                g,
                true,
                x,
                y - r,
                x + d,
                y - d,
                x + r * 2 / 3,
                y,
                x + d,
                y + d,
                x,
                y + r,
                x - d,
                y + d,
                x - r * 2 / 3,
                y,
                x - d,
                y - d);
    }

    void thread(Graphics2D g, int x, int y, int w) {
        g.setPaint(new GradientPaint(x, y, GOLD, x + w, y, new Color(225, 191, 141, 0), true));
        g.fillRect(x - w, y, w * 2, 1);
    }

    void crest(Graphics2D p, int x, int y, double size) {
        Graphics2D g = (Graphics2D) p.create();
        g.translate(x, y);
        g.scale(size, size);
        g.setColor(new Color(222, 196, 148, 150));
        g.drawOval(-22, -22, 44, 44);
        g.drawArc(-28, -28, 56, 56, 195, 150);
        g.drawArc(-28, -28, 56, 56, 15, 150);
        g.drawLine(0, -38, 0, 38);
        g.drawLine(-41, 0, 41, 0);
        star(g, 0, -29, 5, GOLD);
        star(g, 0, 29, 5, GOLD);
        star(g, 0, 0, 17, PEARL);
        g.rotate(time() * .12);
        star(g, 22, 0, 6, ICE);
        star(g, -22, 0, 4, GOLD);
        g.dispose();
    }

    void flashText(Graphics2D p, String s, int y, float alpha) {
        if (s.isEmpty() || alpha <= 0) return;
        Graphics2D g = (Graphics2D) p.create();
        g.setComposite(AlphaComposite.SrcOver.derive(min(1, alpha)));
        boolean key = s.length() > 2 && s.charAt(1) == ' ' && "FMRAD".indexOf(s.charAt(0)) >= 0;
        String text = key ? s.substring(1).stripLeading() : s;
        int size = 17, tw = g.getFontMetrics(new Font(FONT, Font.PLAIN, size)).stringWidth(text);
        int w = tw + (key ? 36 : 0) + 38, left = 640 - w / 2;
        g.setColor(new Color(2, 12, 23, 204));
        g.fillRoundRect(left, y - 25, w, 39, 10, 10);
        if (key) {
            g.setColor(GOLD);
            g.drawRoundRect(left + 13, y - 18, 25, 24, 6, 6);
            label(g, s.substring(0, 1), left + 26, y, 16, GOLD);
        }
        label(g, text, 640 + (key ? 18 : 0), y, size, PEARL);
        g.dispose();
    }

    void row(Graphics2D g, int x, int y, String text, Runnable action) {
        int i = buttons.size();
        if (i == focus) {
            g.setPaint(
                    new GradientPaint(
                            x,
                            y,
                            new Color(104, 179, 191, 47),
                            x + 140,
                            y,
                            new Color(63, 112, 121, 0),
                            true));
            g.fillRect(x - 140, y - 22, 280, 44);
            thread(g, x, y + 21, 135);
            star(g, x - 104, y, 8, GOLD);
            star(g, x + 104, y, 8, GOLD);
        }
        print(g, text, x, y + 8, 23, i == focus ? GOLD : MIST);
        buttons.add(new Button(new Rectangle(x - 138, y - 23, 276, 46), action));
    }

    void sub(int i) {
        submenu = i;
        focus = 0;
        buttons.clear();
        repaint();
    }

    void title(Graphics2D g) {
        double t = remote ? 0 : time();
        for (int j = 0; j < 54; j++) {
            int x = (int) (670 + 590 * abs(sin(j * 891.17)) + 9 * sin(t * .35 + j));
            int y = 620 - (int) ((t * (3 + j % 7) + j * 123.66) % 520);
            star(
                    g,
                    x,
                    y,
                    j % 8 == 0 ? 4 : 2,
                    new Color(255, 230, 173, (int) (85 + 78 * sin(t + j * 23))));
        }
        int x = 284;
        crest(g, x, 117, 1);
        Paint ink = new GradientPaint(0, 166, new Color(0xfff9e7), 0, 247, new Color(0xd5b57b));
        print(g, "深", x - 59, 246, 94, ink);
        print(g, "廊", x + 59, 246, 94, ink);
        thread(g, x, 288, 155);
        g.setColor(new Color(3, 14, 25));
        g.fillRect(x - 74, 269, 148, 38);
        print(g, "符 文 回 响", x, 296, 23, PEARL);
        if (submenu == 1) {
            for (int i = 0; i < 3; i++) {
                int j = i;
                row(
                        g,
                        x,
                        369 + i * 51,
                        LEVEL[i],
                        () -> begin(j, demo ? DEMO : System.currentTimeMillis()));
            }
            row(g, x, 522, demo ? "固定种子" : "随机种子", () -> demo = !demo);
            row(g, x, 573, "返回", () -> sub(0));
        } else if (submenu == 2) {
            row(g, x, 374, full ? "切换窗口" : "切换全屏", this::fullscreen);
            row(g, x, 430, bob ? "步伐起伏  开" : "步伐起伏  关", () -> bob = !bob);
            slider(g, x, 486);
            row(g, x, 542, "操作", this::help);
            row(g, x, 598, "返回", () -> sub(0));
        } else {
            row(g, x, 362, "深廊迷宫", () -> sub(1));
            row(g, x, 422, "设置", () -> sub(2));
            row(
                    g,
                    x,
                    482,
                    "退出",
                    () -> {
                        if (remote) System.exit(0);
                        Window w = SwingUtilities.getWindowAncestor(this);
                        if (w != null)
                            w.dispatchEvent(new WindowEvent(w, WindowEvent.WINDOW_CLOSING));
                    });
        }
    }

    Mode back;

    void help() {
        back = mode;
        change(Mode.GUIDE);
    }

    void guide(Graphics2D g) {
        g.setColor(new Color(0, 8, 16, 215));
        g.fillRect(0, 0, 1280, 720);
        crest(g, 640, 100, .77);
        print(g, "操 作", 640, 181, 36, PEARL);
        String[] k = {"W A S D", "Shift", "鼠标左键", "F", "M", "H", "R", "B", "F11", "Esc"};
        String[] v = {"移动", "冲刺", "挥剑 · 回响", "交互", "地图", "提示", "收线 · 降台", "步伐起伏", "全屏", "暂停"};
        for (int i = 0; i < k.length; i++) {
            int a = i < 5 ? 478 : 794, b = 264 + i % 5 * 60;
            label(g, k[i], a - 64, b, 17, GOLD);
            label(g, v[i], a + 56, b, 17, WHITE);
        }
        thread(g, 640, 551, 323);
        row(g, 640, 605, "返回", () -> change(back));
    }

    void overlay(Graphics2D g) {
        g.setPaint(
                new GradientPaint(
                        0, 0, new Color(0, 7, 15, 244), 1160, 0, new Color(0, 9, 17, 64)));
        g.fillRect(0, 0, 1280, 720);
        int x = 282;
        boolean win = mode == Mode.WIN;
        crest(g, x, 125, .9);
        print(g, win ? "星门彼岸" : "暂 停", x, 229, 45, PEARL);
        label(g, "深廊迷宫     " + clockText(), x, 275, 16, GOLD);
        int y = win ? 355 : 321;
        if (!win) {
            row(g, x, y, "继续", () -> change(Mode.PLAY));
            slider(g, x, y += 52);
            row(g, x, y += 52, "操作", this::help);
            row(g, x, y += 52, full ? "窗口" : "全屏", this::fullscreen);
            y += 52;
        }
        row(
                g,
                x,
                y,
                "重新开始",
                () -> {
                    begin(level, seed);
                });
        row(g, x, y += 52, "新迷宫", () -> begin(level, System.currentTimeMillis()));
        row(
                g,
                x,
                y + 52,
                "主菜单",
                () -> {
                    submenu = 0;
                    change(Mode.MENU);
                });
    }

    protected void paintComponent(Graphics raw) {
        Graphics2D g = (Graphics2D) raw.create();
        int w = getWidth(), h = getHeight();
        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        buttons.clear();
        sliderIndex = -1;
        if (library >= 0) {
            exhibit(g, w, h);
            g.dispose();
            return;
        }
        boolean menu = mode == Mode.MENU || mode == Mode.GUIDE && back == Mode.MENU;
        if (menu) {
            double cover = max(w / 1280., h / 720.);
            int a = (int) ceil(1280 * cover), b = (int) ceil(720 * cover);
            g.drawImage(art.menu, (w - a) / 2, (h - b) / 2, a, b, null);
        } else {
            if (!test && mode == Mode.PLAY && !pending) {
                long now = System.nanoTime();
                tick((now - previous) * 1e-9);
                previous = now;
            }
            if (!remote) {
                if (mode == Mode.PLAY || screen == null || dirty) render();
                if (screen != null) g.drawImage(screen, 0, 0, w, h, null);
                else {
                    g.setColor(DARK);
                    g.fillRect(0, 0, w, h);
                    label(g, "正在进入遗迹…", w / 2, h / 2, 26, GOLD);
                    g.dispose();
                    return;
                }
            }
            if (hurt > 0) {
                g.setPaint(
                        new RadialGradientPaint(
                                w * .5f,
                                h * .5f,
                                max(1, w * .59f),
                                new float[] {0, .5f, 1},
                                new Color[] {
                                    new Color(0, true),
                                    new Color(0, true),
                                    new Color(184, 12, 1, (int) (hurt * 315))
                                }));
                g.fillRect(0, 0, w, h);
            }
        }
        double s = uiScale();
        g.translate((w - 1280 * s) / 2, (h - 720 * s) / 2);
        g.scale(s, s);
        if (mode == Mode.MENU) title(g);
        else if (mode == Mode.GUIDE) guide(g);
        else if (mode == Mode.PLAY) weave.hud(g);
        else overlay(g);
        if (!remote && metrics && mode == Mode.PLAY) {
            g.setFont(new Font(FONT, Font.PLAIN, 15));
            String text =
                    (fps == 0 ? "…" : fps) + " FPS    " + width + " × " + height + "    " + gpu;
            g.setColor(DARK);
            g.fillRect(12, 14, g.getFontMetrics().stringWidth(text) + 24, 30);
            g.setColor(WHITE);
            g.drawString(text, 24, 35);
        }
        g.dispose();
    }

    // Audio work runs off the Swing event thread.
    private final SoundEffects effects = new SoundEffects();

    void sound(int id) {
        if (!test || remote) effects.play(id);
    }

    void change(Mode next) {
        fpsStart = previous = System.nanoTime();
        fpsCount = fps = 0;
        focus = 0;
        mode = next;
        locked = false;
        held = burst = 0;
        keys.clear();
        buttons.clear();
        if (test) return;
        boolean play = mode == Mode.PLAY;
        setCursor(play && robot != null ? hidden : Cursor.getDefaultCursor());
        if (play) {
            settling = System.nanoTime() + 140000000L;
            requestFocusInWindow();
            ime();
            center();
        }
        repaint();
    }

    int lastX, lastY;
    long settling;

    void center() {
        lastX = getWidth() / 2;
        lastY = getHeight() / 2;
        try {
            if (robot != null && isShowing()) {
                Point p = getLocationOnScreen();
                robot.mouseMove(p.x + lastX, p.y + lastY);
            }
        } catch (Exception ignored) {
            robot = null;
            setCursor(Cursor.getDefaultCursor());
        }
    }

    void moveMouse(MouseEvent e) {
        double scale = uiScale();
        mx = (int) ((e.getX() - getWidth() * .5) / scale + 640);
        my = (int) ((e.getY() - getHeight() * .5) / scale + 360);
        for (int j = 0; j < buttons.size(); j++)
            if (buttons.get(j).area.contains(mx, my)) focus = j;
        if (mode != Mode.PLAY) {
            repaint();
            return;
        }
        if (switching || System.nanoTime() < settling) {
            if (e.getX() != getWidth() / 2 || e.getY() != getHeight() / 2) center();
            return;
        }
        int dx = e.getX() - lastX, dy = e.getY() - lastY;
        if (dx == 0 && dy == 0) return;
        if (abs(dx) <= 1
                && abs(dy) <= 1
                && robot != null
                && abs(e.getX() - getWidth() / 2) <= 1
                && abs(e.getY() - getHeight() / 2) <= 1) return;
        if (weave != null && mapMode == 1) {
            center();
            return;
        }
        yaw += dx * .0022;
        pitch = max(-1.32, min(1.48, pitch - dy * .0022));
        lastX = e.getX();
        lastY = e.getY();
        if (robot != null) center();
    }

    void press(int k) {
        if (!keys.add(k)) return;

        if (k == VK_F3) {
            metrics = !metrics;
            return;
        }
        if (k == VK_F11) {
            fullscreen();
            keys.add(k);
            return;
        }
        if (mode != Mode.PLAY && !buttons.isEmpty()) {
            if (focus == sliderIndex && (k == VK_LEFT || k == VK_RIGHT)) {
                adjust(sensitivity + (k == VK_LEFT ? -5 : 5));
                return;
            }
            if (k == VK_UP || k == VK_DOWN) {
                focus = Math.floorMod(focus + (k == VK_UP ? -1 : 1), buttons.size());
                repaint();
                return;
            }
            if (k == VK_ENTER) {
                buttons.get(focus % buttons.size()).action.run();
                repaint();
                return;
            }
        }
        if (mode == Mode.PAUSE && weave != null && k == VK_H) {
            change(Mode.PLAY);
            weave.ask();
            return;
        }
        if (mode == Mode.PLAY && weave != null && mapMode == 1 && k == VK_ESCAPE) {
            mapMode = 0;
            return;
        }
        if (k == VK_ESCAPE) {
            if (mode == Mode.MENU && submenu != 0) {
                sub(0);
                return;
            }
            if (mode == Mode.GUIDE) {
                change(back);
                keys.add(k);
                return;
            }
            if (mode == Mode.PLAY) change(Mode.PAUSE);
            else if (mode == Mode.PAUSE) change(Mode.PLAY);
            keys.add(k);
        } else if (mode == Mode.PLAY) {
            if (k == VK_B) {
                bob = !bob;
                say(bob ? "步伐起伏已开启" : "步伐起伏已关闭");
            }
            if (k == VK_SHIFT) burst = .105;
            if (weave != null) {
                if (k == VK_M) {
                    mapMode = 1 - mapMode;
                    if (mapMode == 1) weave.focus = weave.current();
                    return;
                }
                if (k == VK_H) {
                    weave.ask();
                    return;
                }
                if (mapMode == 1) {
                    if (k == VK_UP
                            || k == VK_DOWN
                            || k == VK_NUMPAD8
                            || k == VK_NUMPAD2
                            || k == VK_KP_UP
                            || k == VK_KP_DOWN) {
                        boolean prev = k == VK_UP || k == VK_NUMPAD8 || k == VK_KP_UP;
                        weave.focus = (weave.focus + (prev ? 3 : 1)) % 4;
                        weave.tip = 0;
                        weave.hint = 0;
                    }
                    return;
                }
                if (k == VK_R) weave.reset();
                if (k == VK_F) weave.interact();
                return;
            }
        }
    }

    MazeGame(boolean testing) {
        enableInputMethods(false);
        test = testing;
        setPreferredSize(new Dimension(1280, 720));
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        if (art == null) art = new Art();
        if (test) return;
        graphics.execute(this::prepare);
        addComponentListener(
                new ComponentAdapter() {
                    public void componentResized(ComponentEvent e) {
                        if (mode == Mode.PLAY) {
                            settling = System.nanoTime() + 120000000L;
                            center();
                        }
                    }
                });
        try {
            hidden =
                    Toolkit.getDefaultToolkit()
                            .createCustomCursor(image(16, 16), new Point(), "hidden");
            robot = new Robot();
        } catch (Exception ignored) {
            robot = null;
        }
        addKeyListener(
                new KeyAdapter() {
                    public void keyPressed(KeyEvent e) {
                        press(e.getKeyCode());
                    }

                    public void keyReleased(KeyEvent e) {
                        keys.remove(e.getKeyCode());
                    }
                });
        MouseAdapter mouse =
                new MouseAdapter() {
                    public void mouseMoved(MouseEvent e) {
                        moveMouse(e);
                    }

                    public void mouseDragged(MouseEvent e) {
                        moveMouse(e);
                    }

                    public void mousePressed(MouseEvent e) {
                        requestFocusInWindow();
                        if (!SwingUtilities.isLeftMouseButton(e)) return;
                        if (mode == Mode.PLAY) {
                            fire();
                            return;
                        }
                        moveMouse(e);
                        for (Button b : buttons)
                            if (b.area.contains(mx, my)) {
                                b.action.run();
                                repaint();
                                break;
                            }
                    }
                };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(
                new FocusAdapter() {
                    public void focusGained(FocusEvent e) {
                        ime();
                    }

                    public void focusLost(FocusEvent e) {
                        keys.clear();
                        if (!switching && mode == Mode.PLAY) change(Mode.PAUSE);
                    }
                });
        previous = System.nanoTime();
        timer =
                new javax.swing.Timer(
                        16,
                        e -> {
                            if (mode == Mode.PLAY) return;
                            long now = System.nanoTime();
                            tick((now - previous) * 1e-9);
                            if ((mode == Mode.MENU
                                            || mode == Mode.PAUSE
                                            || mode == Mode.WIN
                                            || mode == Mode.GUIDE)
                                    && now - lastMenuFrame > 33000000) {
                                lastMenuFrame = now;
                                repaint();
                            }
                            previous = now;
                        });
    }

    public static void main(String[] args) {
        art = new Art();
        SwingUtilities.invokeLater(
                () -> {
                    JFrame frame = new JFrame("深廊：符文回响");
                    MazeGame game = new MazeGame(false);
                    frame.setContentPane(game);
                    frame.enableInputMethods(false);
                    frame.setResizable(true);
                    frame.setMinimumSize(new Dimension(920, 560));
                    frame.pack();
                    frame.setLocationRelativeTo(null);
                    frame.setIconImage(art.gems[1]);
                    frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                    frame.addWindowListener(
                            new WindowAdapter() {
                                public void windowClosing(WindowEvent e) {
                                    game.timer.stop();
                                    game.graphics.shutdownNow();
                                    game.effects.close();
                                }
                            });
                    frame.setVisible(true);
                    game.requestFocusInWindow();
                    game.timer.start();
                });
    }
}

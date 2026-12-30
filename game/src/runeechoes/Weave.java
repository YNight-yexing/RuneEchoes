package runeechoes;

import static java.lang.Math.*;

import java.awt.*;
import java.util.*;

// The corridor graph is generated before any puzzle is placed.
// The four schools share the graph. A closed sluice can only remove a bonus edge.
final class Weave {
    static final int STAR = 0, TIDE = 1, LIGHT = 2, BELL = 3;
    static final String[] name = {"织星", "潮汐", "折光", "寻钟"};
    static final Color[] ink = {
        new Color(0xffd890), new Color(0x72e1f7), new Color(0xf4a6e4), new Color(0x97efbc)
    };
    final MazeGame g;
    static final Color SUBMERGED = new Color(0x58adff);

    static Color bridgeColor(int mask, int index) {
        return bit(mask, index) ? Color.WHITE : SUBMERGED;
    }

    final int n, mid, need, len, tides, tideMask;
    final boolean hard;
    int targetWater;
    final Random rng;
    final int[] d, gate = new int[4], valve, bridge, mirror, star, links, coupling;
    final boolean[] fixed;
    int[] circuit, rayPath;
    int source, receiver, heading, goalMask, glass, water, all, origin, previous, checkpoint;
    int tower, spin, selected = -1, hint, echoDistance = -1, probeCell, echoDir, focus;
    private final PuzzleProgress progress = new PuzzleProgress();

    int completedMask() {
        return progress.mask();
    }

    double lift, signal, tip, age, offset;
    boolean found, up;
    int firstCrossedBridge = -1;
    int crossed, bank = -1, shade = -1;
    boolean linked;
    // The gallery overlaps the maze. Its coordinates never change the ground graph.
    static final double HEIGHT = 1.56;
    int hub, axis, side, west, east, sun, sluice, bellows, ride = -1, stop = -1, stopDir;
    boolean upstairs, rising, across, focused, diverted;
    double height, turn;
    final double[] wheelFrom = new double[7], wheelStart = new double[7];
    final int[] teeth = new int[7];

    double angle(int i) {
        double t = min(1, max(0, (g.elapsed - wheelStart[i]) / .32));
        return wheelFrom[i] + (teeth[i] * PI / 8 - wheelFrom[i]) * t * t * (3 - 2 * t);
    }

    void rotateValve(int j) {
        wheelFrom[j] = angle(j);
        wheelStart[j] = g.elapsed;
        teeth[j]++;
    }

    boolean inSky() {
        return upstairs || ride >= 0;
    }

    boolean landing(int c) {
        return c == west || c == east;
    }

    boolean vacant(int c) {
        return g.wall[c] == 0 && !fixed[c] && g.span(mid, c) > 3;
    }

    boolean gallery() {
        int score = -1;
        for (int y = 5; y < n - 5; y++)
            for (int x = 5; x < n - 5; x++) {
                int h = y * n + x;
                if (g.wall[h] == 0 || g.span(h, mid) < 4 || at(bridge, h) >= 0) continue;
                for (int a : new int[] {1, n}) {
                    int u = 0, v = 0;
                    for (int j = 3; j <= 5; j++) {
                        if (vacant(h - j * a)) u = h - j * a;
                        if (vacant(h + j * a)) v = h + j * a;
                    }
                    if (u == 0 || v == 0) continue;
                    for (int s : new int[] {n / a, -n / a}) {
                        int p = h + 3 * s, q = h - 3 * s, t = q - s;
                        if (!vacant(t) || g.span(p, source) < 2 || g.span(p, source) > 9) continue;
                        boolean clear = true;
                        for (int j = -5; j <= 5; j++) {
                            int c = h + j * a;
                            if (c == tower || c == source || c == mid) clear = false;
                            if (abs(j) <= 3
                                    && (h + j * s == tower
                                            || h + j * s == source
                                            || h + j * s == mid)) clear = false;
                        }
                        if (!clear) continue;
                        int value =
                                3 * g.span(u, v)
                                        - abs(g.span(p, source) - 4) * 2
                                        - g.span(h, mid) / 3;
                        if (value <= score) continue;
                        score = value;
                        hub = h;
                        axis = a;
                        side = s;
                        west = u;
                        east = v;
                        sun = p;
                        sluice = q;
                        bellows = t;
                    }
                }
            }
        if (score < 0) return false;
        fixed[west] = fixed[east] = fixed[bellows] = true;
        return true;
    }

    double targetZ(int c) {
        return c == sun ? 2.52 : 1.08;
    }

    boolean aimed(int c) {
        if (c == sluice && g.dist(c) > .215) return false;
        int t = c == sun ? source : bellows;
        double dx = g.cx(t) - g.x, dy = g.cy(t) - g.y, dz = targetZ(c) - height - .205;
        double dot = (dx * cos(g.yaw) + dy * sin(g.yaw)) * cos(g.pitch) + dz * sin(g.pitch);
        return dot > 0 && dx * dx + dy * dy + dz * dz - dot * dot < (c == sun ? .085 : .038);
    }

    boolean deck(double x, double y) {
        double dx = x - g.cx(hub), dy = y - g.cy(hub);
        double a = axis == 1 ? dx : dy, b = (axis == 1 ? dy : dx) * signum(side);
        return abs(b) < .30
                        && a > (west - hub) / axis - .3
                        && a < (east - hub) / axis + .3
                        && (!across || abs(a) < .29 || abs(a) > 1.59)
                || abs(a) < .30
                        && b < 3.30
                        && b > -3.01
                        && (across || abs(b) < .29 || abs(b) > 1.59);
    }

    void skyUse(int c) {
        if (ride >= 0 || turn > 0) return;
        tip = 0;
        hint = 0;
        g.notice = 0;
        if (landing(c)) {
            if (!upstairs && !starPath.isEmpty() && !bit(completedMask(), STAR)) {
                g.say("R 收线后登梯");
                return;
            }
            ride = c;
            rising = !upstairs;
            g.x = g.cx(c);
            g.y = g.cy(c);
            g.sound(3);
            g.notice = 0;
            if (rising) {
                g.yaw = atan2(g.cy(hub) - g.y, g.cx(hub) - g.x);
                g.pitch = -.09;
            }
        } else if (c == hub) {
            g.x = g.cx(c);
            g.y = g.cy(c);
            across = !across;
            turn = .72;
            g.sound(3);
        } else if (c == sun || c == sluice) {
            if (hard && c == sluice) {
                if (bit(completedMask(), TIDE)) return;
                rotateValve(tides);
                water ^= tideMask;
                bank = -1;
                updateWater();
                refreshBeam();
                g.sound(3);
                checkTide();
                return;
            }
            if (c == sluice && (!needSluice() || !aimed(c))) return;
            if (!aimed(c)) {
                g.say("瞄准高处的紫环");
                return;
            }
            if (c == sun) {
                focused = true;
                refreshBeam();
                g.say("日轮已亮   ·   调镜");
            } else {
                diverted = true;
                water = phaseMask(1 - firstCrossedBridge);
                bank = -1;
                updateWater();
                refreshBeam();
                if (crossed == 3) {
                    completeTide();
                    return;
                }
                g.say("换潮成功   ·   " + (nextBridge() + 1) + " 号桥升起");
            }
            g.sound(4);
        }
    }

    final LinkedHashMap<Integer, Integer> probes = new LinkedHashMap<>();
    final ArrayList<Integer> starPath = new ArrayList<>(), beam = new ArrayList<>();
    int branches, loops;

    Weave(MazeGame game) {
        g = game;
        rng = g.rng;
        n = g.n = 27 + g.level * 4;
        mid = (n / 2) * (n + 1);
        need = g.level == 2 ? 4 : 2;
        len = 3 + g.level;
        d = g.dir = new int[] {-n, 1, n, -1};
        fixed = new boolean[n * n];
        g.seen = new boolean[n * n];
        g.wall = new int[n * n];
        hard = g.level == 2;
        tides = hard ? 4 + rng.nextInt(3) : len;
        tideMask = (1 << tides) - 1;
        valve = new int[tides];
        bridge = new int[tides];
        mirror = new int[len];
        star = new int[len];
        links = new int[tides];
        coupling = new int[len];
        all = (1 << len) - 1;
        for (int tries = 0; ; tries++) {
            if (tries == 150) throw new IllegalStateException("无法构建回廊");
            if (carve() && place() && (!hard || validBanks())) break;
        }
        g.sites = new int[] {star[0], valve[0], source, mid};
        for (int i = 0; i < 4; i++) {
            gate[i] = mid + 2 * d[i];
            for (int j = 0; j <= 4; j++) fixed[mid + d[i] * j] = true;
            g.wall[mid + d[i]] = g.wall[mid + 3 * d[i]] = 0;
        }
        g.wall[mid] = 0;
        for (int i = 0; i < tides; i++) {
            fixed[bridge[i]] = true;
            for (int delta : d) if (g.wall[bridge[i] + delta] == 0) fixed[bridge[i] + delta] = true;
        }
        // Columns generated by triangular elimination then shuffled: always reversible.
        for (int i = 0; i < len; i++) {
            if (!hard) {
                links[i] = 1 << i;
                if (i + 1 < len) links[i] |= 1 << (i + 1);
                if (i + 2 < len && g.level > 0 && rng.nextBoolean()) links[i] |= 1 << (i + 2);
            }
            coupling[i] = 1 << i;
            if (g.level > 0 && i + 1 < len) coupling[i] |= 1 << (i + 1);
        }
        int moves;
        if (hard) generateTide();
        else {
            for (int j = 0; j < len; j++) {
                int a = rng.nextInt(len), b = (a + 1 + rng.nextInt(len - 1)) % len;
                if (Integer.bitCount(links[a] ^ links[b]) >= 2) links[a] ^= links[b];
            }
            do {
                moves = 1 + rng.nextInt(all);
            } while (Integer.bitCount(moves) < len - 1);
            water = all ^ effect(links, moves);
            // Reserve both crossings for play. Keep the same geometry and RNG stream as 8.0.
            // If the two solutions are complements, the nearer one is at most floor(len/2) away.
            int separation = Integer.bitCount(advice(links, phaseMask(0) ^ phaseMask(1)));
            int minimum = min((len + 1) / 2, len - (separation + 1) / 2);
            for (int attempt = 0; attempt <= all; attempt++) {
                int a = Integer.bitCount(advice(links, water ^ phaseMask(0)));
                int b = Integer.bitCount(advice(links, water ^ phaseMask(1)));
                if (min(a, b) >= minimum) break;
                water = (water + 1) & all;
            }
        }
        do {
            moves = 1 + rng.nextInt(all);
        } while (Integer.bitCount(moves) < len - 1);
        glass = goalMask ^ effect(coupling, moves);
        if (glass == goalMask) throw new AssertionError();
        updateWater();
        trace();
        checkpoint = previous = g.start;
        spin =
                tower / n <= mid / n
                        ? (tower % n <= mid % n ? 0 : 1)
                        : (tower % n <= mid % n ? 3 : 2);
        offset = (rng.nextBoolean() ? 1 : -1) * (.21 + g.level * .035);
        ArrayList<Integer> spawns = new ArrayList<>();
        int[] dist = g.bfs(g.start, false);
        for (int c = 0; c < n * n; c++) if (dist[c] > 5 && !safe(c)) spawns.add(c);
        Collections.shuffle(spawns, rng);
        g.guards = new MazeGame.Guard[MazeGame.CAP[g.level]];
        for (int i = 0; i < g.guards.length; i++) {
            g.guards[i] = g.new Guard(spawns.get(i));
            if (i >= MazeGame.INITIAL[g.level]) g.guards[i].hits = 2;
        }
        g.spawnClock = g.delay();
    }

    int effect(int[] matrix, int mask) {
        return SwitchNetwork.effect(matrix, mask);
    }

    static boolean bit(int mask, int i) {
        return (mask & (1 << i)) != 0;
    }

    int at(int[] set, int c) {
        for (int i = 0; i < set.length; i++) if (set[i] == c) return i;
        return -1;
    }

    int direction(int a, int b) {
        int v = b - a;
        return v == 1 ? 1 : v == -1 ? 3 : v < 0 ? 0 : 2;
    }

    boolean outside(int c) {
        return c > n && c < n * (n - 1) && c % n > 0 && c % n < n - 1 && g.span(mid, c) > 3;
    }

    int[] path(int a, int b) {
        int[] dist = g.bfs(b, false);
        if (dist[a] < 0) return new int[0];
        int[] p = new int[dist[a] + 1];
        p[0] = a;
        for (int i = 1; i < p.length; i++)
            for (int v : d)
                if (dist[p[i - 1] + v] == dist[p[i - 1]] - 1) {
                    p[i] = p[i - 1] + v;
                    break;
                }
        return p;
    }

    boolean carve() {
        Arrays.fill(g.wall, 1);
        Arrays.fill(fixed, false);
        g.start = (rng.nextBoolean() ? 1 : n - 2) + (rng.nextBoolean() ? 1 : n - 2) * n;
        int[] stack = new int[n * n], opts = new int[4];
        stack[0] = g.start;
        g.wall[g.start] = 0;
        for (int top = 0; top >= 0; ) {
            int c = stack[top], k = 0;
            for (int v : d)
                if (outside(c + 2 * v)
                        && abs((c + 2 * v) % n - c % n) <= 2
                        && g.wall[c + 2 * v] > 0) opts[k++] = v;
            if (k == 0) {
                top--;
                continue;
            }
            int v = opts[rng.nextInt(k)];
            g.wall[c + v] = g.wall[c + 2 * v] = 0;
            stack[++top] = c + 2 * v;
        }
        ArrayList<Integer> cuts = new ArrayList<>();
        for (int y = 1; y < n - 1; y++)
            for (int x = 1; x < n - 1; x++) {
                int c = y * n + x;
                if (!outside(c) || g.wall[c] == 0 || (x + y) % 2 == 0) continue;
                int v = x % 2 == 0 ? 1 : n;
                if (g.wall[c - v] == 0 && g.wall[c + v] == 0) cuts.add(c);
            }
        Collections.shuffle(cuts, rng);
        circuit = null;
        loops = 0;
        branches = 0;
        // Reserve a constructive, non-self-intersecting solution for the constellation.
        for (int c : cuts) {
            int v = (c % n) % 2 == 0 ? 1 : n;
            int[] p = path(c - v, c + v);
            if (p.length < 14 + g.level * 5 || p.length > 28 + g.level * 9) continue;
            circuit = Arrays.copyOf(p, p.length + 1);
            circuit[p.length] = c;
            g.wall[c] = 0;
            loops++;
            break;
        }
        if (circuit == null) return false;
        // Open loops with meaningful detours. Keep a few real cul-de-sacs.
        int target = 12 + g.level * 4;
        for (int c : cuts) {
            if (g.wall[c] == 0) continue;
            int v = (c % n) % 2 == 0 ? 1 : n;
            if (path(c - v, c + v).length < 9) continue;
            g.wall[c] = 0;
            if (++loops >= target) break;
        }
        for (int i = 0; i < n * n; i++) if (g.wall[i] == 0 && g.degree(i) >= 3) branches++;
        if (loops < target - 2 || branches < 18) return false;
        Collections.shuffle(cuts, rng);
        int k = 0;
        for (int c : cuts) {
            if (g.wall[c] == 0) continue;
            int v = (c % n) % 2 == 0 ? 1 : n;
            if (path(c - v, c + v).length < 9) continue;
            bridge[k++] = c;
            if (k == tides) break;
        }
        return k == tides;
    }

    boolean place() {
        fixed[g.start] = true;
        for (int v : d) fixed[mid + 4 * v] = true;
        ArrayList<Integer> nodes = new ArrayList<>();
        for (int c = 0; c < n * n; c++)
            if (g.wall[c] == 0 && g.degree(c) >= 2 && !fixed[c]) nodes.add(c);
        int offset = rng.nextInt(circuit.length);
        for (int i = 0; i < len; i++) {
            int c = circuit[(offset + i * circuit.length / len) % circuit.length];
            if (fixed[c]) return false;
            star[i] = c;
            fixed[c] = true;
        }
        // Choose an actual bent route, not mirrors in an isolated puzzle box.
        rayPath = null;
        outer:
        for (int j = 0; j < 500; j++) {
            int a = nodes.get(rng.nextInt(nodes.size())), b = nodes.get(rng.nextInt(nodes.size()));
            if (fixed[a] || fixed[b]) continue;
            int[] p = path(a, b);
            if (p.length < 2 * len + 2 || p.length > 7 * len) continue;
            int turns = 0;
            goalMask = 0;
            for (int i = 1; i < p.length - 1; i++) {
                int in = direction(p[i - 1], p[i]), out = direction(p[i], p[i + 1]);
                if (in == out) continue;
                if (turns == len || fixed[p[i]]) continue outer;
                if ((in ^ out) == 3) goalMask |= 1 << turns;
                mirror[turns++] = p[i];
            }
            if (turns != len) continue;
            rayPath = p;
            source = a;
            receiver = b;
            heading = direction(a, p[1]);
            break;
        }
        if (rayPath == null) return false;
        fixed[source] = fixed[receiver] = true;
        for (int m : mirror) fixed[m] = true;
        Collections.shuffle(nodes, rng);
        int k = 0;
        for (int c : nodes) {
            if (fixed[c] || g.span(c, g.start) < 4) continue;
            if (k == 0) {
                tower = c;
                fixed[c] = true;
                k++;
                continue;
            }
            if (g.degree(c) < 3 || g.span(tower, c) < 3) continue;
            boolean ok = true;
            for (int j = 0; j < k - 1; j++) if (g.span(c, valve[j]) < 5) ok = false;
            if (!ok) continue;
            valve[k - 1] = c;
            fixed[c] = true;
            if (++k > tides) break;
        }
        return k > tides && gallery();
    }

    boolean safe(int c) {
        return fixed[c] || c == checkpoint || c == g.start || g.span(c, mid) <= 3;
    }

    boolean free(double x, double y) {
        if (ride >= 0 || turn > 0) return false;
        if (upstairs) return deck(x, y);
        if (lift >= 1.54 && up) return hypot(x - g.cx(tower), y - g.cy(tower)) < .381;
        if (up || lift > 0) return false;
        for (int i : new int[] {-1, 1})
            for (int j : new int[] {-1, 1}) {
                int c = (int) (y + .107 * j) * n + (int) (x + .107 * i);
                if (g.wall[c] == 0) continue;
                int k = at(gate, c);
                if (k < 0 || abs((k % 2 == 0 ? y - g.cy(c) : x - g.cx(c))) < .143) return false;
            }
        return true;
    }

    void resetPosition() {
        ride = -1;
        upstairs = rising = across = false;
        height = turn = 0;
        g.x = g.cx(checkpoint);
        g.y = g.cy(checkpoint);
        g.pitch = .01;
        for (int i = 0; i < 4; i++)
            if (g.wall[checkpoint + d[i]] == 0) {
                g.yaw = (i - 1) * PI / 2;
                break;
            }
        previous = checkpoint;
        bank = -1;
        if (!bit(completedMask(), STAR)) starPath.clear();
        up = false;
        lift = 0;
        g.seen[checkpoint] = true;
    }

    void updateWater() {
        probes.clear();
        echoDistance = -1;
        signal = 0;
        for (int i = 0; i < tides; i++) g.wall[bridge[i]] = bit(water, i) ? 0 : 1;
    }

    void finish(int k) {
        if (!progress.complete(k)) return;
        probes.clear();
        echoDistance = -1;
        signal = 0;
        g.count = progress.count();
        g.wall[gate[k]] = 0;
        checkpoint = inSky() ? east : g.cell();
        g.hp = 3;
        g.sound(4);
        tip = 0;
        refreshBeam();
        g.say(name[k] + "已完成   解谜进度：" + g.count + "/4");
    }

    boolean trace() {
        stop = -1;
        beam.clear();
        int c = source, dir = heading;
        beam.add(c);
        if (!focused) return false;
        boolean[][] visited = new boolean[4][n * n];
        for (int k = 0; k < 4 * n * n; k++) {
            if (visited[dir][c]) break;
            visited[dir][c] = true;
            int nxt = c + d[dir];
            if (g.wall[nxt] != 0 && at(bridge, nxt) < 0) {
                stop = c;
                stopDir = dir;
                break;
            }
            c = nxt;
            if (c == receiver) {
                beam.add(c);
                return true;
            }
            int m = at(mirror, c);
            if (m != -1) {
                beam.add(c);
                dir ^= bit(glass, m) ? 3 : 1;
            }
        }
        if (beam.get(beam.size() - 1) != c) beam.add(c);
        return false;
    }

    // The first two pontoons share a counterweight. Either bank can be visited first.
    // Before updateWater all bridges are closed. No valve or bank may depend on a bridge.
    boolean validBanks() {
        int[] dist = g.bfs(g.start, false);
        if (dist[west] < 0 || dist[east] < 0) return false;
        for (int i = 0; i < tides; i++) {
            int c = bridge[i], step = c % n % 2 == 0 ? 1 : n;
            if (dist[valve[i]] < 0 || dist[c - step] < 0 || dist[c + step] < 0) return false;
        }
        return true;
    }

    void generateTide() {
        TideLayout layout = TideLayout.generate(tides, rng);
        System.arraycopy(layout.links(), 0, links, 0, tides);
        water = layout.initial();
        targetWater = layout.target();
    }

    String bits(int mask) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < tides; i++) s.append(bit(mask, i) ? '1' : '0');
        return s.toString();
    }

    int phaseMask(int index) {
        return all ^ (1 << (1 - index));
    }

    int activeBridge() {
        return water == phaseMask(0) ? 0 : water == phaseMask(1) ? 1 : -1;
    }

    int nextBridge() {
        if (firstCrossedBridge >= 0) return 1 - firstCrossedBridge;
        if (crossed == 1 || crossed == 2) return crossed - 1;
        int active = activeBridge();
        if (active >= 0) return active;
        return Integer.bitCount(advice(links, water ^ phaseMask(1)))
                        < Integer.bitCount(advice(links, water ^ phaseMask(0)))
                ? 1
                : 0;
    }

    String bridgeChanges(int j, int after) {
        int raised = links[j] & after, lowered = links[j] & ~after;
        return (raised == 0 ? "" : numbers(raised) + " 号桥" + (after == water ? "已升" : "升起"))
                + (raised != 0 && lowered != 0 ? "   " : "")
                + (lowered == 0 ? "" : numbers(lowered) + " 号桥" + (after == water ? "已降" : "降下"));
    }

    String numbers(int mask) {
        return list(mask).replace(" ", "、");
    }

    boolean needSluice() {
        return firstCrossedBridge >= 0 && !diverted && !bit(completedMask(), TIDE);
    }

    String tideGoal() {
        if (bit(completedMask(), TIDE)) return "潮汐已完成";
        if (hard) {
            int next = Integer.bitCount(crossed);
            if (next == tides) return "已全部渡过   ·   调整桥位至目标";
            return "依次过桥   "
                    + next
                    + "/"
                    + tides
                    + "   ·   "
                    + (bit(water, next) ? "通过 " : "升起 ")
                    + (next + 1)
                    + " 号桥";
        }
        if (needSluice()) return inSky() ? "前往蓝色水闸" : "乘电梯去水闸";
        int i = nextBridge();
        if (activeBridge() == i) return "通过 " + (i + 1) + " 号桥";
        int diff = water ^ phaseMask(i);
        return ((diff & ~water) == 0 ? "" : "升起 " + numbers(diff & ~water) + " 号桥")
                + ((diff & water) == 0 ? "" : "   降下 " + (2 - i) + " 号桥");
    }

    String tideHint() {
        if (bit(completedMask(), TIDE)) return "穿过蓝门返回中心";
        if (hard) {
            if (inSky()) return g.cell() == sluice ? "F 换潮   ·   全部升降反转" : "上层水轮反转全部桥位";
            if (hint == 1) return tideGoal();
            if (hint == 2) return "依次过桥后匹配目标   ·   换潮反转全部桥位";
            int goal = crossed == tideMask ? targetWater : tideMask;
            return water == goal ? tideGoal() : "转动水轮   " + numbers(advice(links, water ^ goal));
        }
        if (inSky()) return diverted && across ? "桥心转向 → 乘电梯下楼" : skyGuide(g.cell(), true);
        if (needSluice()) return "乘电梯 → 桥心转向 → 蓝台换潮";
        int i = nextBridge();
        if (activeBridge() == i) return tideGoal() + "，走到对岸";
        if (hint >= 3)
            return "水轮顺序   " + list(advice(links, water ^ phaseMask(i))).replace(" ", " → ");
        if (hint == 2) return "仅降下 " + (2 - i) + " 号桥，其余升起";
        return "1、2 号桥一升一降，其余升起";
    }

    String skyGuide(int c, boolean tide) {
        if (ride >= 0) return rising ? "上升中" : "下降中";
        if (turn > 0) return "转向中";
        if (hard && c == sluice) return bit(completedMask(), TIDE) ? "返回桥心" : "F 换潮";
        boolean back = tide && !needSluice() && !hard;
        if (landing(c)) return back ? "F 下楼" : "F 下楼   ·   前方桥心";
        if (c == hub) return !across ? "F 旋转桥面" : back ? "F 转向电梯" : "F 转向   ·   蓝闸 / 紫环";
        if (c == sun) return tide ? "前往对面蓝台" : focused ? "返回桥心" : aimed(c) ? "F 聚光" : "瞄准紫环";
        if (c == sluice) {
            if (back) return diverted ? "返回桥心" : crossed == 0 ? "先在地面过桥" : "下楼调整桥位";
            if (g.dist(c) > .215) return "站到蓝台中央";
            return aimed(c) ? "F 换潮" : "低头瞄准蓝环";
        }
        if (hard && across && !bit(completedMask(), TIDE) && !focused) return "蓝台换潮   ·   紫台聚光";
        if (!across) return back ? "乘电梯下楼" : "前往桥心";
        return back ? "返回桥心" : tide ? "前往蓝台" : "前往紫台";
    }

    void completeTide() {
        water = all;
        updateWater();
        finish(TIDE);
    }

    void checkTide() {
        if (hard) {
            if (crossed == tideMask && water == targetWater) finish(TIDE);
            return;
        }
        int i = activeBridge();
        if (i < 0 || !bit(crossed, i) || bit(completedMask(), TIDE)) return;
        if (firstCrossedBridge < 0) {
            firstCrossedBridge = i;
            g.sound(6);
        }
        if (diverted && crossed == 3 && i != firstCrossedBridge) completeTide();
    }

    void refreshBeam() {
        boolean on = trace();
        if (on && !linked && !bit(completedMask(), LIGHT))
            g.say(shade < 0 ? "光路已通   ·   日月留影" : shade == source ? "前往月端合光" : "前往日端合光");
        linked = on;
    }

    int nextStar() {
        return (at(star, origin) + starsTouched()) % len;
    }

    String starGuide() {
        if (starPath.isEmpty() || bit(completedMask(), STAR)) return "";
        int n = starsTouched(), visited = 0;
        for (int c : star) if (starPath.contains(c)) visited++;
        if (visited > n) return "退过错星   ·   应接 " + (nextStar() + 1) + " 号";
        return (n == len ? "回到起点 " : "下一星 ") + (nextStar() + 1) + " 号";
    }

    void enter(int c) {
        if (!bit(completedMask(), TIDE)) {
            int i = at(bridge, previous);
            if (i >= 0
                    && (hard ? i == Integer.bitCount(crossed) : i < 2)
                    && bank >= 0
                    && bit(water, i)
                    && !bit(crossed, i)
                    && bank + c == 2 * previous
                    && g.span(c, previous) == 1) {
                crossed |= 1 << i;
                checkTide();
                if (!bit(completedMask(), TIDE))
                    g.say(
                            hard
                                    ? tideGoal()
                                    : (i + 1) + " 号桥已渡   ·   " + (needSluice() ? "前往水闸" : "调整桥位"));
            }
            bank = at(bridge, c) >= 0 ? previous : -1;
        }
        if (!starPath.isEmpty() && !bit(completedMask(), STAR)) {
            int k = starPath.size();
            if (k >= 2 && c == starPath.get(k - 2)) {
                starPath.remove(k - 1);
                if (g.message.startsWith("星序")) g.notice = 0;
            } else if (c == origin && starsTouched() == len) {
                starPath.add(c);
                finish(STAR);
            } else if (starPath.contains(c)) {
                starPath.clear();
                g.say("星线相交   ·   重新起笔");
                g.sound(2);
            } else if (at(star, c) >= 0 && c != star[nextStar()]) {
                g.say("星序有误   ·   原路退回");
                starPath.add(c);
            } else starPath.add(c);
        }
        previous = c;
        hint = 0;
        tip = 0;
    }

    int starsTouched() {
        if (starPath.isEmpty()) return 0;
        int first = at(star, origin), count = 0;
        for (int c : starPath) {
            int k = at(star, c);
            if (k < 0) continue;
            if (k != (first + count) % len) break;
            if (++count == len) break;
        }
        return count;
    }

    int family(int c) {
        if (at(star, c) >= 0) return STAR;
        if (at(valve, c) >= 0 || at(bridge, c) >= 0) return TIDE;
        if (at(mirror, c) >= 0 || c == source || c == receiver) return LIGHT;
        if (c == tower && found) return BELL;
        for (int i = 0; i < 4; i++) if (g.span(c, gate[i]) <= 1) return i;
        return -1;
    }

    double azimuth() {
        return spin * PI / 2 + PI / 4;
    }

    double lateral() {
        return (g.y - g.cy(tower)) * cos(azimuth()) - (g.x - g.cx(tower)) * sin(azimuth());
    }

    boolean aligned() {
        return lift >= 1.54
                && abs(lateral() - offset) < .111
                && cos(g.yaw - azimuth()) * cos(g.pitch - .15) > .992;
    }

    void strike() {
        signal = 4;
        probeCell = g.cell();
        int[] dist = g.bfs(tower, false);
        echoDistance = dist[probeCell];
        echoDir = -1;
        if (!found) {
            probes.remove(probeCell);
            probes.put(probeCell, echoDistance);
            if (probes.size() > 6) probes.remove(probes.keySet().iterator().next());
        }
        for (int i = 0; i < 4; i++)
            if (dist[probeCell + d[i]] >= 0 && dist[probeCell + d[i]] < echoDistance) echoDir = i;
        if (echoDistance == 0) {
            found = true;
            g.sound(10);
            g.say("钟台浮现   ·   F 升起");
        } else if (!found) g.sound(6 + max(0, 3 - echoDistance / 5));
        for (int v : d) {
            for (int j = 1; j <= 5 && g.wall[probeCell + j * v] == 0; j++)
                g.seen[probeCell + j * v] = true;
        }
    }

    void interact() {
        if (inSky() || landing(g.cell())) {
            skyUse(g.cell());
            return;
        }
        int c = g.cell(), k = family(c);
        if (k < 0) return;
        hint = 0;
        tip = 0;
        if (k == BELL && c == tower) {
            if (!up && lift == 0) {
                up = true;
                g.notice = 0;
                g.x = g.cx(c);
                g.y = g.cy(c);
                g.sound(3);
            } else if (aligned() && !bit(completedMask(), BELL)) {
                finish(BELL);
                up = false;
            } else if (bit(completedMask(), BELL)) up = false;
            else g.say("微移至双环同心");
            return;
        }
        if (bit(completedMask(), k)) return;
        int j = at(valve, c), m = at(mirror, c);
        if (at(star, c) >= 0) {
            if (starPath.isEmpty()) {
                starPath.add(c);
                origin = c;
                g.notice = 0;
                g.sound(6);
            } else g.notice = 0;
        } else if (c == source || c == receiver) {
            if (shade == c) {
                shade = -1;
                g.say("残影已收回");
            } else if (shade < 0) {
                shade = c;
                g.sound(6);
                g.say("已留影   ·   去对端合光");
            } else if (linked) finish(LIGHT);
            else g.say(focused ? "先接通光路" : "前往紫台聚光");
        } else if (j >= 0) {
            rotateValve(j);
            water ^= links[j];
            updateWater();
            g.sound(3);
            bank = -1;
            refreshBeam();
            checkTide();
            if (!bit(completedMask(), TIDE)) g.say(bridgeChanges(j, water));
        } else if (m >= 0) {
            glass ^= coupling[m];
            g.sound(7);
            refreshBeam();
        }
    }

    void reset() {
        if (up) {
            up = false;
            return;
        }
        if (!starPath.isEmpty() && !bit(completedMask(), STAR)) {
            starPath.clear();
            g.say("星线已收回");
        }
    }

    void tick(double dt) {
        age += dt;
        tip -= dt;
        signal -= dt;
        if (inSky()) {
            turn = max(0, turn - dt);
            if (ride >= 0) {
                height = max(0, min(HEIGHT, height + (rising ? 1 : -1) * dt * 1.13));
                if (height == 0 || height == HEIGHT) {
                    upstairs = rising;
                    previous = ride;
                    ride = -1;
                    if (!upstairs) across = false;
                }
            }
            if (upstairs)
                for (int j = 0; j < n * n; j++)
                    if (g.wall[j] == 0 && g.span(g.cell(), j) <= 3) g.seen[j] = true;
            return;
        }
        int c = g.cell();
        if (c != previous) enter(c);
        lift = up ? min(1.55, lift + dt * .84) : max(0, lift - dt * .92);
        // Line of sight records junctions. The lookout surveys a larger patch of streets.
        g.seen[c] = true;
        for (int v : d)
            for (int j = 1; j <= 3 && g.wall[c + j * v] == 0; j++) g.seen[c + j * v] = true;
        if (lift > 1.35)
            for (int j = 0; j < n * n; j++)
                if (g.wall[j] == 0 && g.span(c, j) <= 6) g.seen[j] = true;
        if (c == mid && g.count >= need && g.dist(mid) < .37) {
            g.change(MazeGame.Mode.WIN);
            g.sound(5);
            return;
        }
        if ((g.spawnClock -= dt) <= 0) {
            g.reinforce();
            g.spawnClock = g.delay();
        }
        for (MazeGame.Guard guard : g.guards) guard.step(dt);
    }

    int[] layout() {
        int[] out = Arrays.copyOf(g.sites, 4 + n * n);
        for (int j : bridge) out[4 + j] = -2;
        for (int j : gate) out[4 + j] = -1;
        out[4 + west] = out[4 + east] = -3;
        return out;
    }

    void state(double[] f) {
        f[90] = max(height, lift);
        f[91] = -1;
        f[10] = g.count >= need ? 1 : 0;
        f[83] = stop;
        f[84] = stopDir;
        f[85] = focused ? 1 : 0;
        f[86] = diverted ? 1 : 0;
        f[87] = ride;
        f[88] = height;
        f[89] = inSky() ? 1 : 0;
        f[1400] = hub;
        f[1401] = west;
        f[1402] = east;
        f[1403] = sun;
        f[1404] = sluice;
        f[1405] = bellows;
        f[1406] = across ? 1 - turn / .72 : turn / .72;
        f[1407] = HEIGHT;
        f[79] = shade;
        f[80] = linked ? 1 : 0;
        f[81] = activeBridge();
        f[82] = crossed;
        f[92] = len;
        f[93] = mid;
        f[94] = completedMask();
        f[95] = water;
        f[96] = glass;
        f[97] = source;
        f[98] = receiver;
        f[99] = found ? tower : -1;
        f[100] = azimuth();
        f[101] = signal;
        f[102] = probeCell;
        f[103] = echoDir;
        for (int j = 0; j < len; j++) {
            f[104 + j] = star[j];
            f[119 + j] = mirror[j];
            f[124 + j] = starPath.contains(star[j]) ? 1 : 0;
        }
        f[129] = min(24, beam.size());
        for (int i = 0; i < f[129]; i++) f[130 + i] = beam.get(i);
        f[154] = offset;
        f[155] = starPath.size();
        for (int i = 0; i < starPath.size(); i++) f[156 + i] = starPath.get(i);
    }

    String list(int mask) {
        String s = "";
        for (int i = 0; i < max(len, tides); i++) if (bit(mask, i)) s += (i + 1) + " ";
        return s.trim();
    }

    int advice(int[] links, int mask) {
        return SwitchNetwork.solution(links, mask);
    }

    int current() {
        if (inSky()) {
            if (g.cell() == sun) return LIGHT;
            return g.cell() == sluice || needSluice() || diverted && !bit(completedMask(), TIDE)
                    ? TIDE
                    : LIGHT;
        }
        if (!starPath.isEmpty() && !bit(completedMask(), STAR)) return STAR;
        int k = family(g.cell());
        if (k >= 0) return k;
        if (signal > 0 && !bit(completedMask(), BELL)) return BELL;
        for (int i = 0; i < 4; i++) if (!bit(completedMask(), i)) return i;
        return 0;
    }

    void ask() {
        int k = g.mapMode == 1 ? focus : current();
        if (selected != k) {
            selected = k;
            hint = 0;
        }
        hint = min(3, hint + 1);
        tip = 6;
    }

    String advice() {
        if (!hard && inSky() && g.mapMode == 0 && g.cell() == sluice && !needSluice() && !diverted)
            return crossed == 0 ? "下楼走过 1 或 2 号桥" : "下楼调水轮";
        if (selected == TIDE) return tideHint();
        if (inSky() && g.mapMode == 0) return skyGuide(g.cell(), current() == TIDE);
        if (selected == LIGHT && !focused) return "乘电梯 → 桥心转向 → 紫台聚光";
        if (bit(completedMask(), selected)) return "已点亮   ·   由同色门进入中心";
        return switch (selected) {
            case STAR ->
                    !starPath.isEmpty()
                            ? starGuide() + (hint == 3 ? "   ·   参照地图虚线" : "")
                            : new String[] {"按序连星，末星接 1", "原路撤回，避免交叉", "沿金色虚线闭环"}[hint - 1];
            case LIGHT ->
                    linked
                            ? (shade < 0
                                    ? "在日或月按 F 留影"
                                    : "去" + (shade == source ? "月" : "日") + "端按 F 合光")
                            : new String[] {
                                        "日月两端各需一人",
                                        "转镜会带动邻镜",
                                        "转镜顺序   " + list(advice(coupling, glass ^ goalMask))
                                    }
                                    [hint - 1];
            default ->
                    found
                            ? "侧移对齐双环，F 合月"
                            : new String[] {"挥剑测距，寻找钟台", "朝距离减小处走", "去绿点挥剑，F 登台"}[hint - 1];
        };
    }

    void glyph(Graphics2D p, int k, int x, int y, int r) {
        p.setColor(ink[k]);
        switch (k) {
            case STAR -> g.star(p, x, y, r + 2, ink[k]);
            case TIDE -> p.drawOval(x - r, y - r, 2 * r, 2 * r);
            case LIGHT -> MazeGame.diamond(p, x, y, r, false);
            default ->
                    p.fillPolygon(new int[] {x, x - r, x + r}, new int[] {y - r, y + r, y + r}, 3);
        }
    }

    void map(Graphics2D p) {
        boolean large = g.mapMode == 1;
        int step = large ? min(21, 585 / n) : 5, cx = large ? 471 : 1183, cy = large ? 362 : 94;
        int x = cx - step * (large ? n / 2 : g.cell() % n),
                y = cy - step * (large ? n / 2 : g.cell() / n);
        Graphics2D a = (Graphics2D) p.create();
        if (large) {
            a.setColor(new Color(2, 10, 19, 240));
            a.fillRect(0, 0, 1280, 720);
            g.label(
                    a,
                    g.count >= need
                            ? "星门已开    " + g.count + " 印"
                            : "星门    " + g.count + " / " + need,
                    cx,
                    44,
                    19,
                    MazeGame.PEARL);
            g.label(a, "北", cx, 67, 13, MazeGame.GOLD);
        } else {
            a.setColor(new Color(1, 9, 17, 168));
            a.fillOval(cx - 66, cy - 66, 132, 132);
            a.clip(new java.awt.geom.Ellipse2D.Double(cx - 65, cy - 65, 130, 130));
        }
        for (int i = 0; i < n * n; i++)
            if (g.seen[i] && g.wall[i] == 0) {
                a.setColor(new Color(0x496576));
                a.fillRect(x + i % n * step - step / 2, y + i / n * step - step / 2, step, step);
            }
        a.setStroke(new BasicStroke(large ? 2f : 1f));
        if (tip > 0 && hint == 3 && selected == STAR && !bit(completedMask(), STAR)) {
            a.setColor(MazeGame.GOLD);
            a.setStroke(new BasicStroke(2, 0, 1, 1, new float[] {4, 5}, 0));
            for (int i = 0; i < circuit.length; i++)
                line(a, circuit[i], circuit[(i + 1) % circuit.length], x, y, step);
        }
        a.setStroke(new BasicStroke(large ? 2f : 1f));
        a.setColor(ink[LIGHT]);
        for (int j = 1; j < beam.size(); j++) line(a, beam.get(j - 1), beam.get(j), x, y, step);
        a.setColor(ink[STAR]);
        for (int j = 1; j < starPath.size(); j++)
            line(a, starPath.get(j - 1), starPath.get(j), x, y, step);
        for (int k = 0; k < 4; k++) {
            int b = gate[k], px = x + b % n * step, py = y + b / n * step;
            glyph(a, k, px, py, large ? 6 : 3);
            if (bit(completedMask(), k)) a.fillOval(px - 2, py - 2, 5, 5);
        }
        if (large) {
            a.setColor(new Color(145, 177, 202, 38));
            a.drawRect(cx - 49, cy - 49, 98, 98);
        }
        g.star(
                a,
                cx + (mid % n - (large ? n / 2 : g.cell() % n)) * step,
                cy + (mid / n - (large ? n / 2 : g.cell() / n)) * step,
                large ? 12 : 5,
                g.count >= need ? MazeGame.ICE : MazeGame.WHITE);
        for (int j = 0; j < max(len, tides); j++) {
            for (int k = 0; k <= 2; k++) {
                if (j >= (k == TIDE ? tides : len)) continue;
                int c = k == STAR ? star[j] : k == TIDE ? valve[j] : mirror[j],
                        px = x + c % n * step,
                        py = y + c / n * step;
                if (!large && !g.seen[c]) continue;
                if (large) {
                    a.setColor(MazeGame.DARK);
                    a.fillOval(px - 9, py - 9, 18, 18);
                }
                if (large && k == STAR) {
                    a.setColor(ink[STAR]);
                    if (starPath.contains(c)) a.fillRoundRect(px - 7, py - 7, 14, 14, 5, 5);
                    else a.drawRoundRect(px - 7, py - 7, 14, 14, 5, 5);
                    g.label(
                            a,
                            "" + (j + 1),
                            px,
                            py + 4,
                            12,
                            starPath.contains(c) ? MazeGame.DARK : ink[STAR]);
                } else {
                    glyph(a, k, px, py, large ? 8 : 3);
                    if (k == STAR && starPath.contains(c)) {
                        a.setColor(Color.WHITE);
                        a.fillOval(px - 2, py - 2, 4, 4);
                    }
                    if (large) g.label(a, "" + (j + 1), px, py + 4, 11, ink[k]);
                }
            }
            if (j >= tides) continue;
            int c = bridge[j], px = x + c % n * step, py = y + c / n * step;
            if (large || g.seen[c]) {
                a.setColor(ink[TIDE]);
                int r = large ? 6 : 2;
                if (bit(water, j)) a.fillRect(px - r, py - r, r * 2, r * 2);
                else a.drawRect(px - r, py - r, r * 2, r * 2);
                if (large)
                    g.label(
                            a,
                            "" + (j + 1),
                            px,
                            py + 4,
                            10,
                            bit(water, j) ? MazeGame.DARK : ink[TIDE]);
            }
        }
        if (large) {
            if (shade >= 0) {
                a.setColor(ink[LIGHT]);
                a.drawOval(x + shade % n * step - 10, y + shade / n * step - 10, 20, 20);
            }
            g.label(a, "日", x + source % n * step, y + source / n * step + 6, 15, ink[LIGHT]);
            g.label(a, "月", x + receiver % n * step, y + receiver / n * step + 6, 15, ink[LIGHT]);
        }
        if (found || tip > 0 && selected == BELL && hint == 3)
            glyph(a, BELL, x + tower % n * step, y + tower / n * step, large ? 8 : 3);
        if (inSky() || large && (focus == LIGHT || focus == TIDE)) {
            a.setStroke(new BasicStroke(large ? 3 : 2));
            a.setColor(MazeGame.GOLD);
            line(a, west, hub - (across ? 2 : 0) * axis, x, y, step);
            line(a, east, hub + (across ? 2 : 0) * axis, x, y, step);
            a.setColor(ink[LIGHT]);
            line(a, sun, hub + (across ? 0 : 2) * side, x, y, step);
            a.setColor(ink[TIDE]);
            line(a, sluice, hub - (across ? 0 : 2) * side, x, y, step);
            if (large)
                for (int e : new int[] {sun, sluice, hub}) {
                    int px = x + e % n * step, py = y + e / n * step;
                    a.setColor(MazeGame.DARK);
                    a.fillOval(px - 9, py - 9, 18, 18);
                    g.label(
                            a,
                            e == sun ? "光" : e == sluice ? "闸" : "转",
                            px,
                            py + 5,
                            14,
                            e == sun ? ink[LIGHT] : e == sluice ? ink[TIDE] : MazeGame.GOLD);
                }
        }
        for (int e : new int[] {west, east})
            if (large || inSky() || g.seen[e]) {
                int px = x + e % n * step, py = y + e / n * step;
                a.setColor(MazeGame.GOLD);
                a.fillOval(
                        px - (large ? 8 : 3), py - (large ? 8 : 3), large ? 16 : 6, large ? 16 : 6);
                if (large) g.label(a, "升", px, py + 4, 12, MazeGame.DARK);
            }
        if (large && focus == BELL && !found)
            for (var sample : probes.entrySet()) {
                int c = sample.getKey();
                if (c == g.cell()) continue;
                int px = x + c % n * step, py = y + c / n * step;
                a.setColor(MazeGame.DARK);
                a.fillRoundRect(px - 11, py - 7, 22, 14, 6, 6);
                g.label(a, "" + sample.getValue(), px, py + 4, 11, ink[BELL]);
            }
        Graphics2D arrow = (Graphics2D) a.create();
        arrow.translate(x + (g.x - .5) * step, y + (g.y - .5) * step);
        arrow.rotate(g.yaw);
        arrow.setColor(Color.BLACK);
        MazeGame.poly(arrow, true, 11, 0, -7, -7, -4, 0, -7, 7);
        arrow.setColor(Color.WHITE);
        MazeGame.poly(arrow, true, 9, 0, -5, -5, -2, 0, -5, 5);
        arrow.dispose();
        if (large) {
            g.print(a, inSky() ? "上 层 回 廊" : "回 响 图", 963, 121, 32, MazeGame.PEARL);
            for (int i = 0; i < 4; i++) {
                int b = 173 + i * 40;
                if (i == focus) g.star(a, 826, b - 5, 8, MazeGame.GOLD);
                glyph(a, i, 877, b - 5, 7);
                g.label(a, name[i], 938, b, 17, ink[i]);
                g.label(
                        a,
                        bit(completedMask(), i) ? "已通" : "·",
                        1044,
                        b,
                        16,
                        i == focus ? MazeGame.GOLD : MazeGame.DIM);
            }
            g.thread(a, 962, 322, 163);
            g.label(
                    a,
                    new String[] {
                                bit(completedMask(), STAR)
                                        ? "星线已闭合"
                                        : starPath.isEmpty() ? "任选起点，按编号递增" : starGuide(),
                                tideGoal(),
                                focused ? "日月留影   ·   接通光路" : "登上紫台，瞄准日环",
                                "挥剑测距，循声登台"
                            }
                            [focus],
                    964,
                    355,
                    16,
                    ink[focus]);
            if (focus == TIDE && hard) {
                g.label(a, "方桥", 840, 380, 14, MazeGame.DIM);
                g.label(a, "升降", 898, 380, 14, MazeGame.DIM);
                g.label(a, "目标", 951, 380, 14, MazeGame.DIM);
                g.label(a, "圆轮 → 桥号", 1063, 380, 14, MazeGame.DIM);
                for (int j = 0; j < tides; j++) {
                    int y0 = 406 + j * 25;
                    g.label(
                            a,
                            (j + 1) + (bit(crossed, j) ? " 已渡" : " 未渡"),
                            840,
                            y0,
                            14,
                            bit(crossed, j) ? MazeGame.GOLD : MazeGame.MIST);
                    g.label(a, bit(water, j) ? "升" : "沉", 898, y0, 14, bridgeColor(water, j));
                    g.label(
                            a,
                            bit(targetWater, j) ? "升" : "沉",
                            951,
                            y0,
                            14,
                            bridgeColor(targetWater, j));
                    g.label(a, (j + 1) + " → " + numbers(links[j]), 1063, y0, 14, MazeGame.WHITE);
                }
            } else if (focus == TIDE) {
                g.label(a, "方块 · 桥位", 852, 384, 14, MazeGame.DIM);
                g.label(a, "圆圈 · 水轮", 958, 384, 14, MazeGame.DIM);
                g.label(a, "联动桥号", 1070, 384, 14, MazeGame.DIM);
                for (int j = 0; j < len; j++) {
                    int y0 = 409 + j * 24;
                    g.label(
                            a,
                            (j + 1) + "   " + (bit(water, j) ? "升" : "降"),
                            852,
                            y0,
                            15,
                            bit(water, j) ? ink[TIDE] : MazeGame.MIST);
                    g.label(a, "" + (j + 1), 958, y0, 15, ink[TIDE]);
                    g.label(a, numbers(links[j]), 1070, y0, 15, MazeGame.WHITE);
                }
                for (int j = 0; j < 2; j++)
                    g.label(
                            a,
                            (j + 1) + " 号桥   " + (bit(crossed, j) ? "已渡" : "未渡"),
                            893 + j * 140,
                            538,
                            15,
                            bit(crossed, j) ? ink[TIDE] : MazeGame.MIST);
            }
            if (focus == LIGHT)
                g.label(
                        a,
                        (shade < 0 ? "未留影" : shade == source ? "日端留影" : "月端留影")
                                + (linked ? "   ·   光路已通" : "   ·   光路未通"),
                        963,
                        534,
                        15,
                        ink[LIGHT]);
            if (focus == LIGHT)
                for (int j = 0; j < len; j++)
                    g.label(
                            a,
                            (j + 1)
                                    + "   "
                                    + (bit(glass, j) ? "＼" : "／")
                                    + "    →    "
                                    + list(coupling[j]),
                            961,
                            396 + j * 28,
                            15,
                            MazeGame.WHITE);
            if (focus == STAR)
                g.label(
                        a,
                        "已连  "
                                + starsTouched()
                                + " / "
                                + len
                                + (bit(completedMask(), STAR) ? "" : "    R  收线"),
                        963,
                        410,
                        16,
                        MazeGame.WHITE);
            if (focus == BELL)
                g.label(
                        a,
                        found
                                ? "钟台已现"
                                : echoDistance < 0 ? "左键   回响" : "上次回响   " + echoDistance + " 格",
                        963,
                        410,
                        16,
                        MazeGame.WHITE);
            g.label(a, "↑  ↓   切换     H   提示     M   收起", 960, 568, 15, MazeGame.MIST);
            g.label(a, "种子   " + g.seed, 960, 607, 13, MazeGame.DIM);
        }
        a.dispose();
    }

    void line(Graphics2D p, int a, int b, int x, int y, int s) {
        p.drawLine(x + a % n * s, y + a / n * s, x + b % n * s, y + b / n * s);
    }

    void hud(Graphics2D p) {
        if (g.mapMode != 2) map(p);
        String next = g.mapMode == 0 ? starGuide() : "";
        p.setColor(new Color(2, 10, 19, 185));
        p.fillRoundRect(24, 22, 104, 34, 14, 14);
        g.label(p, g.clockText(), 76, 45, 19, MazeGame.WHITE);
        if (!next.isEmpty()) {
            p.setColor(new Color(2, 10, 19, 185));
            p.fillRoundRect(24, 62, 222, 32, 14, 14);
            g.label(p, next, 135, 84, 16, ink[STAR]);
        }
        if (g.mapMode == 1) {
            if (tip > 0) g.flashText(p, advice(), 683, 1);
            return;
        }
        p.setColor(MazeGame.WHITE);
        p.fillOval(638, 358, 4, 4);
        for (int i = 0; i < 3; i++)
            g.star(p, 43 + 30 * i, 666, 10, i < g.hp ? new Color(0xffb6a3) : MazeGame.DIM);
        for (int i = 0; i < 4; i++) {
            glyph(p, i, 44 + i * 27, 624, 6);
            if (bit(completedMask(), i)) p.fillOval(42 + i * 27, 622, 5, 5);
        }
        int c = g.cell(), i = at(valve, c), j = at(mirror, c);
        String s = "";
        if (age < 4 && starPath.isEmpty()) s = "M 地图   ·   " + (need == 2 ? "任选两印" : "集齐四印");
        if (at(star, c) >= 0 && starPath.isEmpty() && !bit(completedMask(), STAR))
            s = "F 连星 " + (at(star, c) + 1);
        if ((c == source || c == receiver) && !bit(completedMask(), LIGHT))
            s = shade < 0 ? "F   留影" : shade == c ? "F   收回残影" : linked ? "F   合光" : "光路未通";
        if (at(bridge, c) >= 0 && !bit(completedMask(), TIDE))
            s =
                    (hard
                                    ? at(bridge, c) == Integer.bitCount(crossed)
                                    : at(bridge, c) < 2 && !bit(crossed, at(bridge, c)))
                            ? "走到对岸"
                            : tideGoal();
        if (i >= 0 && !bit(completedMask(), TIDE))
            s = "F 水轮 " + (i + 1) + "   ·   " + bridgeChanges(i, water ^ links[i]);
        if (j >= 0 && !bit(completedMask(), LIGHT))
            s = "F   转镜 " + (j + 1) + "    →    " + list(coupling[j]);
        if (signal > 0 && !found && s.isEmpty()) s = "钟距   " + echoDistance + " 格";
        if (c == tower && found)
            s =
                    !up
                            ? "F   登台"
                            : bit(completedMask(), BELL)
                                    ? "F   降下"
                                    : aligned()
                                            ? "F   合月"
                                            : cos(g.yaw - azimuth()) < .9
                                                    ? "寻找双环    ·    R 降下"
                                                    : abs(lateral() - offset) < .111
                                                            ? "瞄准圆心"
                                                            : lateral() < offset
                                                                    ? "D   右移"
                                                                    : "A   左移";
        for (int k = 0; k < 4; k++)
            if (g.span(c, gate[k]) <= 1 && !bit(completedMask(), k)) s = name[k] + "   ·   未点亮";
        if (g.span(c, mid) <= 1 && g.count < need) s = "星门   " + g.count + " / " + need;
        if (landing(c) && !inSky()) s = "F 乘电梯";
        if (inSky()) s = skyGuide(c, current() == TIDE);
        if (tip > 0 && !(selected == STAR && !next.isEmpty())) s = advice();
        else if (g.notice > 0
                && (!inSky()
                        || g.message.contains("已完成")
                        || g.message.startsWith("换潮成功")
                        || g.message.startsWith("日轮"))) s = g.message;
        g.flashText(p, s, 657, 1);
    }
}

package runeechoes;

import static java.awt.event.KeyEvent.*;
import static java.lang.Math.*;

import java.util.*;

class WeaveTest extends Walk {
    boolean pictures;

    @Override
    void ok(boolean test) {
        if (!test)
            throw new AssertionError(
                    "seed "
                            + seed
                            + " level "
                            + level
                            + " "
                            + x
                            + ","
                            + y
                            + " done "
                            + weave.completedMask()
                            + " mode "
                            + mode);
    }

    void travel(int dest) {
        boolean skip = dest != weave.mid && count >= weave.need;
        if (skip) wall[weave.mid] = 1;
        if (weave.hard) {
            int[] saved = wall.clone();
            for (int c : weave.bridge) wall[c] = 1;
            int[] route = weave.path(cell(), dest);
            System.arraycopy(saved, 0, wall, 0, wall.length);
            if (skip) wall[weave.mid] = 0;
            ok(route.length > 0);
            for (int c : route) go(cx(c), cy(c));
            return;
        }
        int a = weave.bridge[0], b = weave.bridge[1], u = wall[a], v = wall[b];
        wall[a] = wall[b] = 1;
        int[] path = weave.path(cell(), dest);
        wall[a] = u;
        wall[b] = v;
        if (skip) wall[weave.mid] = 0;
        ok(path.length > 0);
        for (int c : path) {
            if (mode == Mode.WIN) return;
            go(cx(c), cy(c));
        }
    }

    void snap(String s, double a, double b) throws Exception {
        if (pictures) {
            setSize(1280, 720);
            shot(s, a, b);
        }
    }

    void cross(int i) throws Exception {
        Weave m = weave;
        int target = m.phaseMask(i);
        int actions = m.advice(m.links, m.water ^ target);
        for (int j = 0; j < m.len; j++)
            if (Weave.bit(actions, j)) {
                travel(m.valve[j]);
                tap(VK_F);
            }
        ok(m.activeBridge() == i);
        int c = m.bridge[i], step = wall[c + 1] == 0 ? 1 : n;
        // Approach one bank without crossing the pontoon in the route planner.
        wall[c] = 1;
        travel(c - step);
        wall[c] = 0;
        go(cx(c), cy(c));
        go(cx(c - step), cy(c - step));
        ok(!Weave.bit(m.crossed, i));
        go(cx(c), cy(c));
        go(cx(c + step), cy(c + step));
        ok(Weave.bit(m.crossed, i));
    }

    void upper(boolean light) throws Exception {
        Weave m = weave;
        int from = light ? m.west : m.east, to = light ? m.east : m.west;
        travel(from);
        tap(VK_F);
        waitFor(1.6);
        ok(m.upstairs);
        if (light) snap("sky", yaw, -.16);
        go(cx(m.hub), cy(m.hub));
        ok(!m.free(cx(m.hub + m.side), cy(m.hub + m.side)));
        tap(VK_F);
        waitFor(.8);
        ok(!m.free(cx(m.hub + m.axis), cy(m.hub + m.axis)));
        int end = light ? m.sun : m.sluice, t = light ? m.source : m.bellows;
        go(cx(end), cy(end));
        pitch = 0;
        yaw = atan2(cy(t) - y, cx(t) - x) + PI;
        tap(VK_F);
        ok(light ? !m.focused : !m.diverted);
        if (m.hard && !light) {
            int after = m.water;
            ok(m.skyGuide(end, true).equals("F 换潮"));
            tap(VK_F);
            ok(m.water == (after ^ m.tideMask));
            tap(VK_F);
            ok(m.water == after);
        } else {
            yaw -= PI;
            pitch = atan2(m.targetZ(end) - m.height - .205, dist(t));
            ok(m.aimed(end));
            notice = 0;
            snap(light ? "sun" : "sluice", yaw, pitch);
            tap(VK_F);
            ok(light ? m.focused : m.diverted);
            if (light) {
                tap(VK_M);
                snap("upper", yaw, pitch);
                tap(VK_M);
            }
        }
        go(cx(m.hub), cy(m.hub));
        tap(VK_F);
        waitFor(.8);
        go(cx(to), cy(to));
        tap(VK_F);
        waitFor(1.6);
        ok(!m.inSky() && cell() == to);
        pitch = 0;
    }

    void setWater(int target) {
        int mask = weave.advice(weave.links, weave.water ^ target);
        for (int j = 0; j < weave.tides; j++)
            if (Weave.bit(mask, j)) {
                travel(weave.valve[j]);
                tap(VK_F);
            }
        ok(weave.water == target);
    }

    void solveSchool(int k) throws Exception {
        Weave m = weave;
        if (k == 0) {
            travel(m.star[(int) (seed % m.len)]);
            tap(VK_F);
            tap(VK_F);
            ok(m.starGuide().startsWith("下一星") && notice == 0);
            int p = 0;
            while (m.circuit[p] != cell()) p++;
            int length = m.circuit.length;
            // Visit the wrong star first. Reverse each step and resume from the same origin.
            int wrong = 0;
            do {
                int c = m.circuit[(p + length - ++wrong) % length];
                go(cx(c), cy(c));
            } while (m.at(m.star, cell()) < 0);
            ok(
                    m.starsTouched() == 1
                            && !Weave.bit(m.completedMask(), k)
                            && m.starGuide().startsWith("退过错星"));
            while (wrong > 0) {
                int c = m.circuit[(p + length - --wrong) % length];
                go(cx(c), cy(c));
            }
            ok(m.starPath.size() == 1 && m.starGuide().startsWith("下一星"));
            for (int i = 1; i <= m.circuit.length; i++) {
                int c = m.circuit[(p + i) % m.circuit.length];
                go(cx(c), cy(c));
                if (i == m.circuit.length - 1) {
                    ok(m.starGuide().equals("回到起点 " + (m.at(m.star, m.origin) + 1) + " 号"));
                    if (pictures) {
                        tap(VK_M);
                        snap("trail", yaw, 0);
                        tap(VK_M);
                    }
                }
            }
        } else if (k == 3) {
            travel(m.tower);
            fire();
            ok(m.found);
            tap(VK_F);
            waitFor(2.2);
            yaw = m.azimuth();
            pitch = .15;
            ok(!m.aligned());
            int key = m.offset > 0 ? VK_D : VK_A;
            keys.add(key);
            waitFor(abs(m.offset));
            keys.remove(key);
            ok(m.aligned());
            snap("tower", yaw, pitch);
            snap("above", yaw, -.38);
            pitch = .15;
            tap(VK_F);
            waitFor(2.3);
        } else if (k == 1 && m.hard) {
            int initial = m.water;
            upper(false);
            ok(m.water == (initial ^ m.tideMask));
            setWater(m.tideMask);
            for (int i = 0; i < m.tides; i++) {
                int c = m.bridge[i], step = wall[c + 1] == 0 ? 1 : n;
                travel(c - step);
                go(cx(c), cy(c));
                go(cx(c - step), cy(c - step));
                ok(!Weave.bit(m.crossed, i));
                go(cx(c), cy(c));
                go(cx(c + step), cy(c + step));
                ok(Weave.bit(m.crossed, i));
            }
            setWater(m.targetWater);
        } else if (k == 1) {
            int first = (int) (seed & 1);
            cross(first);
            ok(!Weave.bit(m.completedMask(), k));
            if (pictures) {
                tap(VK_M);
                m.focus = 1;
                snap("tides", yaw, 0);
                tap(VK_M);
            }
            upper(false);
            cross(1 - first);
        } else {
            int a = (seed & 1) == 0 ? m.source : m.receiver,
                    b = a == m.source ? m.receiver : m.source;
            travel(a);
            tap(VK_E);
            ok(m.shade < 0);
            tap(VK_F);
            ok(m.shade == a);
            tap(VK_F);
            ok(m.shade < 0);
            tap(VK_F);
            travel(b);
            tap(VK_F);
            ok(!Weave.bit(m.completedMask(), k) && m.shade == a);
            upper(true);
            if (pictures && m.stop >= 0) {
                int c = m.stop, prev = m.beam.get(m.beam.size() - 2);
                travel(prev);
                snap("mirrorNear", atan2(cy(c) - y, cx(c) - x), .08);
                int delta = m.d[m.stopDir];
                int stand = c == prev ? m.beam.get(m.beam.size() - 2) : c;
                travel(stand);
                double ax = cx(c + delta) - cx(c), ay = cy(c + delta) - cy(c);
                go(cx(stand) - .29 * ay, cy(stand) + .29 * ax);
                snap("beam", atan2(cy(c) + .5 * ay - y, cx(c) + .5 * ax - x), .20);
            }
            int mask = m.advice(m.coupling, m.glass ^ m.goalMask);
            ok(mask != 0);
            for (int j = 0; j < m.len; j++)
                if (Weave.bit(mask, j)) {
                    travel(m.mirror[j]);
                    tap(VK_F);
                }
            ok(m.linked && !Weave.bit(m.completedMask(), k));
            if (pictures) {
                int c = m.rayPath[1];
                travel(c);
                snap("mirror", (m.heading - 1) * PI / 2, .04);
            }
            travel(b);
            tap(VK_F);
        }
        ok(Weave.bit(m.completedMask(), k));
    }

    void simulate() throws Exception {
        shot("main", 0, 0);
        ok(buttons.size() == 3);
        tap(VK_ENTER);
        shot("levels", 0, 0);
        tap(VK_ENTER);
        ok(weave != null);
        tick(3599);
        ok(clockText().equals("59:59"));
        double sim = elapsed;
        tap(VK_M);
        tick(5);
        ok(mapMode == 1 && elapsed == sim && clockText().equals("60:04"));
        tap(VK_M);
        tick(1);
        ok(mapMode == 0 && clockText().equals("60:05"));
        tap(VK_M);
        tap(VK_ESCAPE);
        tick(1);
        ok(mapMode == 0 && mode == Mode.PLAY && clockText().equals("60:06"));
        tap(VK_ESCAPE);
        tick(5);
        ok(mode == Mode.PAUSE && clockText().equals("60:06"));
        tap(VK_ESCAPE);
        tick(1);
        ok(mode == Mode.PLAY && clockText().equals("60:07"));
        begin(0, DEMO);
        ok(clockText().equals("00:00"));
        for (int l = 0; l < 3; l++) {
            for (int j = 0; j < 24; j++) {
                begin(l, DEMO + j);
                int[] initial = wall.clone();
                begin(l, DEMO + j);
                ok(Arrays.equals(initial, wall));
                pictures = false; // Render checks run inside Unreal.
                Weave m = weave;
                ok(m.need == (l == 2 ? 4 : 2));
                for (Guard h : guards) h.hits = 2;
                spawnClock = 100000;
                if (pictures) {
                    waitFor(1);
                    snap("start", yaw, .05);
                    tap(VK_M);
                    snap("survey", yaw, 0);
                    tap(VK_M);
                }
                int[] order = {0, 1, 2, 3};
                int a = j;
                for (int i = 3; i > 0; i--) {
                    int b = a % (i + 1);
                    a /= i + 1;
                    int q = order[b];
                    order[b] = order[i];
                    order[i] = q;
                }
                for (int i = 0; i < m.need; i++) {
                    solveSchool(order[i]);
                    ok(count == i + 1);
                    if (count < m.need) {
                        travel(m.mid);
                        ok(mode == Mode.PLAY);
                        if (pictures && count == 3) {
                            tap(VK_M);
                            snap("three", yaw, 0);
                            tap(VK_M);
                        }
                    }
                }
                travel(m.mid);
                ok(mode == Mode.WIN);
                if (pictures) {
                    mode = Mode.PLAY;
                    Arrays.fill(seen, true);
                    mapMode = 1;
                    m.focus = 2;
                    snap("all", yaw, 0);
                }
            }
            System.out.println("difficulty " + l + " complete");
        }
    }

    public static void main(String[] args) {
        try {
            new WeaveTest().simulate();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

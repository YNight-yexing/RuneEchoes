package runeechoes;

import static java.lang.Math.*;

import java.nio.*;

class Stage extends Bridge {
    ByteBuffer sceneBuffer;
    int objectCount;

    record ScenePoint(double x, double y, double z) {
        ScenePoint add(double a, double b, double c) {
            return new ScenePoint(x + a, y + b, z + c);
        }

        ScenePoint up(double c) {
            return add(0, 0, c);
        }

        ScenePoint go(double r, double t) {
            return add(r * cos(t), r * sin(t), 0);
        }
    }

    ScenePoint at(int k) {
        return new ScenePoint(cx(k), cy(k), 0);
    }

    void put(int id, ScenePoint p, double w, double d, double h, double t) {
        pose(id, p, w, d, h, t, 0, 0);
    }

    void pose(
            int id,
            ScenePoint p,
            double w,
            double d,
            double h,
            double t,
            double pitch0,
            double roll) {
        objectCount++;
        sceneBuffer.putInt(id);
        for (double a : new double[] {p.x, p.y, p.z, w, d, h, t, pitch0, roll})
            sceneBuffer.putFloat((float) a);
    }

    void buildMaze() {
        int[] dirs = {-n, 1, n, -1};
        java.util.Random rand = new java.util.Random(seed);
        for (int i = 0; i < wall.length; i++) {
            if (solid(i)) {
                put(1002, at(i).up(.605), .997, .997, 1.355, 0);
                continue;
            }
            ScenePoint p = at(i);
            if (!contains(weave.bridge, i)) {
                put(1002, p.up(-.042), 1.001, 1.001, .044, 0);
                for (int b = 0; b < 4; b++) {
                    double left = -.5;
                    for (int a = 0; a < 4; a++) {
                        double end = a == 3 ? .5 : (a - 1) * .25 + (rand.nextDouble() - .5) * .092;
                        pose(
                                4,
                                p.add(
                                        (left + end) * .5,
                                        (b - 1.5) * .25,
                                        -.017 - rand.nextDouble() * .0026),
                                end - left + .001,
                                .251,
                                .034,
                                rand.nextBoolean() ? PI : 0,
                                .006 * (rand.nextDouble() - .5),
                                .005 * (rand.nextDouble() - .5));
                        left = end;
                    }
                }
            } else {
                put(6, p.up(-.32), 1, 1, .48, 0);
                put(1002, p.up(-.58), 1.06, 1.06, .16, 0);
                put(84, p.up(-.32), 1, 1, .025, 0);
                for (int side = 0; side < 4; side++) {
                    double angle = side * PI / 2;
                    put(1002, p.go(.516, angle).up(-.29), .048, 1.06, .574, angle);
                }
            }
            for (int k = 0; k < 4; k++) {
                if (!solid(i + dirs[k])) continue;
                double t = k * PI / 2;
                ScenePoint q = p.go(.5, t - PI / 2);

                for (int b = 0; b < 4; b++) {
                    double left = -.5;
                    for (int a = 0; a < 3; a++) {
                        double end = a == 2 ? .5 : (a - .5) / 3. + (rand.nextDouble() - .5) * .125;
                        put(
                                1,
                                q.go((left + end) * .5, t)
                                        .go(.014 + rand.nextDouble() * .022, t - PI / 2)
                                        .up(.159 + b * .326),
                                end - left + .003,
                                .079,
                                .331,
                                t);
                        left = end;
                    }
                }
                if (rand.nextInt(6) == 0 && i != weave.tower && !weave.landing(i))
                    put(5, q.go(.146, t + PI / 2).up(.025), .31, .21, .062, t);
                put(3, q.go(.05, t - PI / 2).up(1.3), 1.006, .217, .053, t);
                int blocks = 4 + rand.nextInt(3);
                double edge = -.5;
                for (int j = 1; j <= blocks; j++) {
                    double end =
                            j == blocks
                                    ? .5
                                    : j / (double) blocks - .5 + (rand.nextDouble() - .5) * .073;
                    double h = .058 + rand.nextDouble() * .061;
                    put(
                            2,
                            q.go((edge + end) / 2, t)
                                    .go(rand.nextDouble() * .019, t + PI / 2)
                                    .up(h * .5 - .006),
                            end - edge + .001,
                            .076 + .054 * rand.nextDouble(),
                            h,
                            t + rand.nextDouble() * .041 - .02);
                    edge = end;
                }
                int r = rand.nextInt(15);
                if (r < 2
                        || i == start && k == 0
                        || span(i, start) == 1 && solid(i + dirs[(k + 2) % 4]) && k < 2
                        || span(i, start) == 2 && k >= 2) {
                    ScenePoint lamp = q.go(.111, t + PI / 2).up(.39);
                    put(10, lamp, .128, .196, .292, t);
                    put(1003, lamp.go(.035, t + PI / 2).up(.004), 0, 0, 0, 0);
                } else if (r < 6) put(8, q.go(.045, t + PI / 2).up(1.054), .18, .048, .49, t);
                else if (r < 10)
                    put(r == 6 ? 5 : 7, q.go(.098, t + PI / 2).up(.019), .21, .091, .048, t);
            }
        }
        for (int j = 0; j < 4; j++)
            put(41, at(weave.mid).go(2, (j - 1) * PI / 2).up(.57), 1.02, .171, 1.14, j * PI / 2);
    }

    boolean contains(int[] l, int i) {
        for (int v : l) if (i == v) return true;
        return false;
    }

    boolean solid(int i) {
        return wall[i] != 0 && !contains(weave.gate, i) && !contains(weave.bridge, i);
    }

    ScenePoint optic(int i) {
        ScenePoint p = at(i);
        return p.up(.34);
    }

    void beam(ScenePoint a, ScenePoint b, int id) {
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        pose(
                -id,
                new ScenePoint((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2),
                hypot(hypot(dx, dy), dz),
                .013,
                .013,
                atan2(dy, dx),
                atan2(dz, hypot(dx, dy)),
                0);
    }

    @Override
    public void scene(ByteBuffer data, boolean reset, boolean world) {
        sceneBuffer = data;
        objectCount = 0;
        double[] a = new double[1410];
        if (world) weave.state(a);
        double eye = .205 + a[90] + (bob ? .003 * bounce * sin(phase) : 0);
        data.putInt((reset ? 1 : 0) | (toggle ? 2 : 0) | (sensitivity << 2) | (lookSerial << 13));
        toggle = false;
        for (double v :
                library >= 0 ? new double[] {0, 0, 0, 0, 0} : new double[] {x, y, eye, yaw, pitch})
            data.putFloat((float) v);
        int pos = data.position();
        data.putInt(0);
        if (library >= 0) {
            double[] e = entries[library];
            put(
                    -(int) e[0],
                    new ScenePoint(.8, 0, 0),
                    .56 * e[1],
                    .56 * e[2],
                    .56 * e[3],
                    turn * PI / 180 - PI / 2);
        } else if (world) {
            if (reset) buildMaze();
            ScenePoint horizon = new ScenePoint(x, y, 0);
            put(-78, horizon, 120, 120, 120, 0);
            for (int j = 0; j < 8; j++) {
                double a0 = j * PI / 4;
                put(-80, horizon.go(16, a0).up(.05), 14, .53, 11 + 1.4 * sin(a0 * 3), a0 + PI / 2);
            }
            ScenePoint mid = at(weave.mid);
            for (int j = 0; j < 4; j++)
                if (((int) a[94] & (1 << j)) == 0)
                    put(-44, mid.go(2, (j - 1) * PI / 2).up(.355), .842, .064, .71, j * PI / 2);
            if (a[10] > 0) put(-45, mid.up(.416), .53, .06, .53, elapsed * .1);
            put(-46, mid.up(.416), .827, .153, .827, 0);
            double swing = max(0, min(1, 1 - pulse * 2));
            double cut =
                    pulse <= 0
                            ? 0
                            : swing < .16
                                    ? -.12 * sin(PI * swing / .16)
                                    : pow(sin(PI * (swing - .16) / .84), 2);
            put(-2001, new ScenePoint(cut, 0, 0), 0, 0, 0, 0);
            if (spark > 0)
                for (int i = 0; i < 8; i++) {
                    double r = .32 - spark;
                    ScenePoint ember =
                            new ScenePoint(sx, sy, .26 + .55 * r - r * r * 1.6 + i * .003)
                                    .go(r * .46, i * 2.4);
                    beam(ember, ember.go(.024, i * 2.4).up(.009), 1001);
                }
            if (a[101] > 3.1)
                for (int j = 0; j < 24; j++) {
                    ScenePoint p = at((int) a[102]).up(.022);
                    double r = (4 - a[101]) * .5;
                    beam(p.go(r, j * PI / 12), p.go(r, (j + 1) * PI / 12), 1000);
                }
            if (a[79] >= 0) put(-74, optic((int) a[79]).up(.184), .196, .07, .43, elapsed * .24);
            for (int j = 0; j < guards.length; j++) {
                Guard g = guards[j];
                double hit = g.stun > 1.5 ? 0 : max(0, g.stun - 1.18) / .32;
                if (g.hits >= 2) continue;
                double dir = atan2(y - g.b, x - g.a), step = sin(elapsed * 6 + j);
                pose(
                        -28,
                        new ScenePoint(g.a, g.b, .25 + .012 * step)
                                .go(
                                        .08 * max(0, g.cool - .9) / .3
                                                - .068 * sin(PI * g.windup / .38),
                                        dir),
                        .316,
                        .172,
                        .472,
                        dir - PI / 2,
                        .22 * hit - .3 * sin(PI * g.windup / .38),
                        .04 * step);
            }
            ScenePoint hub = at((int) a[1400]);
            double z = a[1407], u = 0;
            put(-63, hub.up(z - .216), .46, .46, .432, 0);
            for (int j = 1; j <= 4; j++) {
                int index = (int) a[1400 + j];
                ScenePoint e = at(index);
                double t = atan2(e.y - hub.y, e.x - hub.x);
                if (j == 2) u = t;
                for (int l = 2; l < round(hypot(e.x - hub.x, e.y - hub.y)); l++) {
                    ScenePoint q = hub.go(l, t).up(z);
                    put(-61, q.up(-.056), 1, .743, .116, t);
                    for (int s : new int[] {-1, 1})
                        put(-62, q.go(.353 * s, t + PI / 2).up(.061), .986, .046, .144, t);
                }
                if (j < 3)
                    for (int sideRail : new int[] {-1, 1})
                        put(-60, e.go(.43 * sideRail, t + PI / 2).up(z / 2), .082, .062, z, t);
                if (j < 3) {
                    ScenePoint deck = e.up(a[87] == index ? a[88] : 0);
                    // Disc face is 0.144 above the centre of the 0.477 m mesh.
                    put(-59, deck.up(.005 - .095 * .144 / .477), .801, .801, .095, 0);
                    for (int side : new int[] {-1, 1}) {
                        ScenePoint tip = deck.go(.275 * side, t).up(.015);
                        for (int arm : new int[] {-1, 1})
                            beam(tip, tip.go(-.099 * side, t).go(.085 * arm, t + PI / 2), 1004);
                        for (int h = 0; h < 3; h++) {
                            ScenePoint arrow = e.go(.393 * side, t + PI / 2).up(.27 + .074 * h);
                            for (int arm : new int[] {-1, 1})
                                beam(arrow, arrow.go(.035 * arm, t).up(-.038), 1004);
                        }
                    }
                }
                if (a[87] != index) put(-61, e.up(z - .05), .991, .744, .105, t);
                if (j == 3) put(-65, e.up(z + .241), .46, .46, .482, t);
                if (j == 4) {
                    put(-66, e.up(z - .04), .62, .61, .088, t);
                    if (weave.hard) {
                        ScenePoint wheel = e.go(.37, t).up(z);
                        put(-54, wheel.up(.15), .31, .29, .30, t);
                        pose(
                                -55,
                                wheel.up(.329),
                                .46,
                                .15,
                                .46,
                                t - PI / 2,
                                weave.angle(weave.tides),
                                0);
                    }
                }
            }
            ScenePoint sun = at((int) a[1403]),
                    aim = at((int) a[97]).up(2.52),
                    well = at((int) a[1405]).up(1.08);
            double d = atan2(sun.y - hub.y, sun.x - hub.x);
            double rotation = u + atan2(sin(d - u), cos(d - u)) * a[1406];
            put(-64, hub.up(z - .084), .938, .816, .18, rotation - Math.toRadians(26));
            for (int side : new int[] {1, -1})
                put(-61, hub.go(.969 * side, rotation).up(z - .056), 1.088, .743, .116, rotation);
            put(-67, aim, .644, .069, .644, d + PI / 2);
            if (!weave.hard) {
                // Maintain sightline height from the upper deck. Support both trunnion feet.
                double footing = well.z - .253 - .434;
                for (int side : new int[] {-1, 1}) {
                    ScenePoint base = well.go(.282 * side, d + PI / 2).up(-well.z);
                    put(-2, base.up(.044), .23, .232, .099, d);
                    put(-1002, base.up(footing * .5), .154, .153, footing, d);
                    put(-2, base.up(footing - .031), .19, .192, .066, d);
                }
                put(-68, well.up(-.253), .714, .28, .868, d + PI / 2);
            }
            if (a[85] > 0) {
                beam(sun.up(z + .49), aim, 1000);
                beam(aim, optic((int) a[97]), 1000);
            }
            if (!weave.hard && a[86] > 0) beam(at((int) a[1404]).up(z + .06), well, 1001);
            for (int i = 0; i < weave.tides; i++) {
                ScenePoint v = at(weave.valve[i]);
                boolean open = ((int) a[95] & (1 << i)) != 0;

                put(-54, v.up(.113), .226, .212, .22, PI / 2);
                pose(-55, v.up(.242), .339, .11, .339, 0, weave.angle(i), 0);
                put(-56, at(weave.bridge[i]).up(open ? -.042 : -.456), .988, .988, .092, 0);
            }
            for (int i = 0; i < a[92]; i++) {
                ScenePoint p = at((int) a[104 + i]), m = optic((int) a[119 + i]);
                pose(-52, p, .485, .029, .485, 0, 0, PI / 2);
                for (int j = 0; j <= i; j++)
                    put(-51, p.go(.14, 2 * PI * j / (i + 1)).up(.03), .035, .035, .042, 0);
                put(-53, p.up(.285 + .03 * sin(elapsed * 2 + i)), .19, .17, .227, elapsed * .44);
                double ang = ((int) a[96] & (1 << i)) != 0 ? .785 : -.785;
                put(-69, m.up(-m.z * .5), .155, .155, m.z, 0);
                put(-70, m, .387, .037, .259, ang);
                put(-71, m, .346, .012, .225, ang);
            }
            for (int j = 0; j < 2; j++)
                put(-72 - j, optic((int) a[97 + j]).up(-.103), .329, .276, .482, 0);
            for (int j = 1; j < a[129]; j++)
                beam(optic((int) a[129 + j]), optic((int) a[130 + j]), 1000);
            if (a[83] >= 0) {
                ScenePoint end = optic((int) a[83]);
                beam(end, end.go(.48, (a[84] - 1) * PI / 2), 1000);
            }
            for (int j = 1; j < a[155]; j++)
                beam(at((int) a[155 + j]).up(.018), at((int) a[156 + j]).up(.018), 1001);
            if (a[99] >= 0) {
                ScenePoint t = at((int) a[99]);
                double rise = weave.lift;
                // The planisphere is 1.0925 m up a 1.915 m mesh. Align its surface to the rider.
                double h = .105 + .289 * min(1, rise / .45);
                double deck = rise + .005;
                put(-75, t.up(deck - h * (1.0925 / 1.915 - .5)), .88, .88, h, 0);
                if (rise > .12) put(-1002, t.up((rise - .12) * .5), .47, .47, rise - .12, 0);
                for (int j = 1; j <= 2; j++)
                    put(
                            -75 - j,
                            t.go(j * 1.54, a[100]).go(a[154], a[100] + PI / 2).up(1.755 + j * .233),
                            .58,
                            .056,
                            .58,
                            a[100] - PI / 2);
            }
        }
        data.putInt(pos, objectCount);
    }
}

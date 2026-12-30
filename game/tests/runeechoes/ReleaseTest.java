package runeechoes;

import java.nio.*;

class ReleaseTest extends Stage {
    void verify(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    ByteBuffer packet = ByteBuffer.allocate(24000000);

    int countModel(int id) {
        packet.clear();
        scene(packet, false, true);
        int hits = 0;
        for (int i = 28; i < packet.position(); i += 40) if (packet.getInt(i) == id) hits++;
        return hits;
    }

    float swordCut() {
        verify(countModel(-2001) == 1);
        float cut = Float.NaN;
        for (int i = 28; i < packet.position(); i += 40) {
            int id = Math.abs(packet.getInt(i));
            verify(id < 17 || id > 27);
            if (id == 2001) cut = packet.getFloat(i + 4);
        }
        return cut;
    }

    void verifyTides() {
        for (int level = 0; level < 2; level++) {
            begin(level, 42014);
            Weave w = weave;
            for (int mask = 0; mask <= w.all; mask++) {
                w.water = mask;
                w.updateWater();
                int i = w.nextBridge();
                verify(
                        (mask ^ w.effect(w.links, w.advice(w.links, mask ^ w.phaseMask(i))))
                                == w.phaseMask(i));
                for (int j = 0; j < w.len; j++) {
                    x = cx(w.valve[j]);
                    y = cy(w.valve[j]);
                    String expected =
                            w.bridgeChanges(j, mask ^ w.links[j])
                                    .replace("升起", "已升")
                                    .replace("降下", "已降");
                    w.interact();
                    verify(
                            message.length() <= 26
                                    && message.contains(expected)
                                    && w.water == (mask ^ w.links[j]));
                    String last = message;
                    w.interact();
                    verify(!last.equals(message) && w.water == mask);
                }
            }
            w.upstairs = true;
            w.height = Weave.HEIGHT;
            w.across = true;
            x = cx(w.sluice);
            y = cy(w.sluice);
            w.ask();
            verify(w.advice().contains("下楼"));
            for (int i = 0; i < 2; i++) {
                w.firstCrossedBridge = i;
                w.crossed = 1 << i;
                w.water = w.phaseMask(i);
                w.diverted = false;
                pitch = 1;
                verify(w.advice().contains("蓝环"));
                yaw = Math.atan2(cy(w.bellows) - y, cx(w.bellows) - x);
                pitch = Math.atan2(w.targetZ(w.sluice) - w.height - .205, dist(w.bellows));
                verify(w.advice().equals("F 换潮"));
                w.interact();
                verify(w.diverted && w.activeBridge() == 1 - i && w.advice().contains("下楼"));
            }
        }
        System.out.println(
                "All 24 easy/standard bridge states, valve feedback and both sluice routes PASS");
    }

    void verifyHardTides() {
        int sizes = 0;
        for (int seed = 0; seed < 128; seed++) {
            begin(2, seed);
            Weave w = weave;
            int nBridges = w.tides;
            verify(
                    nBridges >= 4
                            && nBridges <= 6
                            && w.valve.length == nBridges
                            && w.bridge.length == nBridges);
            sizes |= 1 << nBridges;
            int singles = 0, triples = 0;
            for (int i = 0; i < nBridges; i++) {
                int size = Integer.bitCount(w.links[i]);
                verify(Weave.bit(w.links[i], i) && size <= 3);
                if (size == 1) singles++;
                if (size == 3) triples++;
            }
            verify(singles <= 1 && 2 * triples >= nBridges);
            for (int m = 0; m <= w.tideMask; m++)
                verify(w.effect(w.links, w.advice(w.links, m)) == m);
            w.water = 0;
            w.updateWater();
            verify(w.validBanks());
            if (nBridges == 6) {
                verify(w.bits(20).equals("001010") && w.bits(20 ^ 19).equals("111000"));
                verify(w.bits(20 ^ w.tideMask).equals("110101"));
            }
            w.water = w.targetWater;
            w.updateWater();
            w.checkTide();
            verify(count == 0);
            w.water = w.tideMask;
            w.updateWater();
            for (int j = -1; j < nBridges; j++) {
                int b = w.bridge[j < 0 ? 1 : j], step = b % n % 2 == 0 ? 1 : n;
                w.previous = b - step;
                w.enter(b);
                w.enter(b - step);
                verify(w.crossed == (1 << Math.max(0, j)) - 1);
                w.enter(b);
                w.enter(b + step);
                verify(w.crossed == (1 << (j + 1)) - 1);
            }
            if (w.targetWater != w.tideMask) {
                verify(count == 0);
                w.water = w.targetWater ^ w.tideMask;
                w.updateWater();
                w.upstairs = true;
                x = cx(w.sluice);
                y = cy(w.sluice);
                pitch = 1.2;
                w.interact();
            }
            verify(
                    count == 1
                            && Weave.bit(w.completedMask(), Weave.TIDE)
                            && w.water == w.targetWater);
            w.checkTide();
            verify(count == 1);
        }
        verify(sizes == 112);
        System.out.println(
                "Hard tides: 128 seeds, full state coverage, ordered crossings and delayed "
                        + "completion PASS");
    }

    void verifyScene() {
        verifyHardTides();
        verifyTides();
        begin(2, 42014);
        verify(swordCut() == 0);
        bounce = 1;
        phase = 1.3;
        verify(swordCut() == 0);
        pulse = .21;
        verify(swordCut() > .99);
        pulse = 0;
        bounce = phase = 0;
        verify(swordCut() == 0);
        for (int k = 0; k < 4; k++) {
            int c = weave.gate[k];
            verify(!free(cx(c), cy(c)));
            verify(free(cx(c) + (k % 2) * .23, cy(c) + (1 - k % 2) * .23));
        }
        verify(guards.length == 12 && delay() >= 8 && delay() <= 11);
        weave.rotateValve(0);
        elapsed += .16;
        verify(Math.abs(weave.angle(0) - Math.PI / 16) < 1e-6);
        elapsed += .16;
        verify(Math.abs(weave.angle(0) - Math.PI / 8) < 1e-6);
        verify(countModel(-1004) == 32 && countModel(-64) == 1 && countModel(-63) == 1);
        int original = countModel(-28);
        verify(original > 0);
        guards[0].hits = 2;
        guards[0].stun = 1.5;
        verify(countModel(-28) == original - 1);
        int m = weave.mirror[0];
        ScenePoint before = optic(m);
        x = cx(m);
        y = cy(m);
        verify(before.equals(optic(m)));
        verify(
                countModel(-56) == weave.tides
                        && countModel(-68) == 0
                        && countModel(-55) == weave.tides + 1);
        begin(1, 1798176202671L);
        Weave w = weave;
        w.water = 5;
        w.updateWater();
        int b = w.bridge[0], step = wall[b - 1] == 0 ? 1 : n;
        w.previous = b - step;
        w.enter(b);
        w.enter(b - step);
        verify(w.crossed == 0);
        w.enter(b);
        w.enter(b + step);
        verify(w.crossed == 1 && w.firstCrossedBridge < 0);
        w.water = w.phaseMask(0);
        w.updateWater();
        w.checkTide();
        verify(w.firstCrossedBridge == 0 && w.nextBridge() == 1);
        mapMode = 1;
        w.focus = 0;
        press(104);
        verify(w.focus == 3);
        press(98);
        verify(w.focus == 0);
        press(40);
        verify(w.focus == 1);
        press(38);
        verify(w.focus == 0);
        press(37);
        verify(w.focus == 0);
        w.found = true;
        verify(countModel(-75) == 1);
        w.finish(3);
        verify(message.equals("寻钟已完成   解谜进度：1/4"));
        System.out.println("Seed 1798176202671 / map / progress PASS");
        System.out.println("gate, guard despawn, fixed optics, bridges PASS");
    }

    public static void main(String[] a) {
        new ReleaseTest().verifyScene();
    }
}

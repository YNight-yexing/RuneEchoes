package runeechoes;

import static java.awt.event.KeyEvent.*;
import static java.lang.Math.*;

import java.awt.*;
import java.io.*;

import javax.imageio.ImageIO;

class Walk extends MazeGame {
    Walk() {
        super(true);
        setSize(960, 540);
    }

    void ok(boolean b) {
        if (!b) throw new AssertionError("at " + x + "," + y);
    }

    void tap(int k) {
        press(k);
        keys.remove(k);
    }

    void waitFor(double t) {
        for (int i = 0; i < t * 60; i++) tick(1. / 60);
    }

    void go(double a, double b) {
        keys.add(VK_W);
        for (int i = 0; i < 900 && mode == Mode.PLAY && hypot(a - x, b - y) > .018; i++) {
            yaw = atan2(b - y, a - x);
            tick(.016);
        }
        keys.clear();
        ok(mode == Mode.WIN || hypot(a - x, b - y) < .022);
    }

    void shot(String name, double angle, double tilt) throws Exception {
        yaw = angle;
        pitch = tilt;
        if (name.equals("wmenu") || name.equals("wa") || name.equals("wj") || name.equals("wh"))
            setSize(2560, 1440);
        var im = image(getWidth(), getHeight());
        var g = im.createGraphics();
        paintComponent(g);
        g.dispose();
        ImageIO.write(im, "png", new File(System.getProperty("shots", "."), name + ".png"));
        setSize(960, 540);
    }
}

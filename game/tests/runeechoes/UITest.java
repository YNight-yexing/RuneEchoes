package runeechoes;

import java.awt.image.BufferedImage;

class UITest extends Stage {
    void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    void paintUI() throws Exception {
        BufferedImage im = image(2560, 1440);
        var g = im.createGraphics();
        paintComponent(g);
        g.dispose();
        javax.imageio.ImageIO.write(im, "png", new java.io.File("menu-test.png"));
    }

    void runTest() throws Exception {
        paintUI();
        input("1 119");
        check(library < 0);
        input("4 284 422");
        check(focus == 1);
        input("5 284 422");
        paintUI();
        check(submenu == 2);
        input("4 284 486");
        check(focus == sliderIndex);
        input("5 194 486");
        check(sensitivity == 10);
        input("4 374 486");
        input("7 0");
        check(sensitivity == 1500);
        input("1 37");
        input("2 37");
        check(sensitivity == 1495);
        adjust(125);
        paintUI();
        sensitivity = 0;
        loadSensitivity();
        check(sensitivity == 125);
        for (int i = 0; i < 3; i++) {
            begin(i, 42014);
            var data = java.nio.ByteBuffer.allocate(24000000);
            scene(data, true, true);
            System.out.println("Scene bytes " + data.position());
        }
        double old = yaw;
        input("3 100 0");
        check(Math.abs(yaw - old - .275) < .0001);
        double prev = yaw, up = pitch;
        input("3 0.42 -0.73 17");
        check(
                Math.abs(yaw - prev - .42 * .00275) < 1e-9
                        && Math.abs(pitch - up - .73 * .00275) < 1e-9
                        && lookSerial == 17);
        System.out.println("UI PASS");
    }

    public static void main(String[] args) {
        try {
            new UITest().runTest();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

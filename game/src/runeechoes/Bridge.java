package runeechoes;

import static java.lang.Math.*;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.zip.*;

public abstract class Bridge extends MazeGame implements SceneWriter {
    Bridge() {
        super(true);
        setSize(2560, 1440);
        loadSensitivity();
        remote = true;
    }

    boolean toggle;

    @Override
    void fullscreen() {
        full = !full;
        toggle = true;
    }

    int lookSerial;
    boolean hoverOnly;
    boolean dragging;
    int hud = 1;
    boolean loaded = false;
    int[] previousGrid;

    @Override
    void change(Mode next) {
        super.change(next);
        hud = 1;
        dragging = false;
    }

    void input(String line) {
        ClientEvent event;
        try {
            event = ClientEvent.parse(line);
        } catch (IllegalArgumentException | IndexOutOfBoundsException invalid) {
            return;
        }
        switch (event) {
            case ClientEvent.Look look -> {
                if (look.serial() != -1) lookSerial = look.serial();
                if (mode == Mode.PLAY && mapMode == 0) {
                    double gain = .000022 * sensitivity;
                    yaw += look.dx() * gain;
                    pitch = max(-1.32, min(1.48, pitch - look.dy() * gain));
                }
                return;
            }
            case ClientEvent.Key key -> {
                if (key.down()) press(key.code());
                else keys.remove(key.code());
            }
            case ClientEvent.Pointer pointer -> {
                handlePointer(pointer.x(), pointer.y(), pointer.click());
                if (!pointer.click()) return;
            }
            case ClientEvent.Signal signal -> {
                switch (signal) {
                    case READY -> loaded = true;
                    case RELEASE -> {
                        dragging = false;
                        return;
                    }
                    case FOCUS_LOST -> {
                        dragging = false;
                        keys.clear();
                        if (mode == Mode.PLAY) change(Mode.PAUSE);
                    }
                }
            }
        }
        hoverOnly = false;
        hud = 1;
    }

    private void handlePointer(int k, int y0, boolean click) {
        boolean moved = mx != k || my != y0;
        mx = k;
        my = y0;
        if (mode != Mode.PLAY && library < 0 && (moved || click)) {
            if (!dragging)
                for (int i = 0; i < buttons.size(); i++)
                    if (buttons.get(i).area().contains(mx, my) && focus != i) {
                        if (hud == 0) hoverOnly = true;
                        focus = i;
                        hud = 1;
                    }
            if (sliderIndex >= 0 && sliderIndex < buttons.size()) {
                Rectangle r = buttons.get(sliderIndex).area();
                if (dragging || click && r.contains(mx, my)) {
                    dragging = true;
                    adjust(10 + (int) round((mx - r.getCenterX() + 90) * 1490 / 180));
                    hud = 1;
                    return;
                }
            }
        }
        if (click && library < 0) {
            if (mode == Mode.PLAY) fire();
            else
                for (Button b : buttons)
                    if (b.area().contains(mx, my)) {
                        b.action().run();
                        break;
                    }
        }
    }

    void serve(int port) throws Exception {
        try (ServerSocket server = new ServerSocket(port, 1, InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(180000);
            launchRenderer(port);
            try (Socket s = server.accept()) {
                runSession(s);
            }
        }
    }

    private static void launchRenderer(int port) throws IOException {
        if (port == 39414
                && !Boolean.getBoolean("qa")
                && System.getProperty("jpackage.app-path") != null) {
            File base = new File(System.getProperty("jpackage.app-path")).getParentFile();
            Process child =
                    new ProcessBuilder(
                                    new File(base, "UE/Echo/Binaries/Win64/Echo-Win64-Shipping.exe")
                                            .getAbsolutePath(),
                                    "-dx12",
                                    "-preferNvidia",
                                    "-NoSplash")
                            .directory(base)
                            .start();
            Runtime.getRuntime()
                    .addShutdownHook(
                            new Thread(
                                    () -> {
                                        if (child.isAlive()) child.destroy();
                                    }));
        }
    }

    private void runSession(Socket s) throws IOException {
        s.setTcpNoDelay(true);
        BufferedReader in =
                new BufferedReader(
                        new InputStreamReader(
                                s.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
        OutputStream out = s.getOutputStream();
        FrameBuffer frame = new FrameBuffer();
        BufferedImage ui = image(2560, 1440);
        try (OverlayEncoder overlay = new OverlayEncoder()) {
            long last = System.nanoTime(), prev = 0;
            boolean shown = false;
            if (Boolean.getBoolean("qa")) {
                begin(1, 42014);
                inv = 500;
                pitch = Double.parseDouble(System.getProperty("qaPitch", "0"));
                guards[0].a = x + cos(yaw) * 1.45;
                guards[0].b = y + sin(yaw) * 1.45;
                guards[0].stun = 500;
                guards[0].hits = 0;
            }
            while (true) {
                long now = System.nanoTime();
                while (in.ready()) {
                    String line = in.readLine();
                    if (line == null) return;
                    input(line);
                }
                boolean fresh = wall != previousGrid;
                if (wall != previousGrid) {
                    loaded = false;
                    previousGrid = wall;
                }
                if (loaded) tick((now - last) * 1.e-9);
                last = now;
                boolean play = mode == Mode.PLAY;
                boolean world =
                        weave != null
                                && mode != Mode.MENU
                                && !(mode == Mode.GUIDE && back == Mode.MENU);
                ByteBuffer data = frame.begin();
                data.putInt(play && mapMode == 0 ? 1 : 0);
                scene(data, fresh || shown != world, world);
                shown = world;
                loaded = true;
                if (hud != 0 || play && now - prev > 80000000L) {
                    hud = 0;
                    prev = now;
                    boolean band = hoverOnly && mode == Mode.MENU && library < 0;
                    hoverOnly = false;
                    Graphics2D pen = ui.createGraphics();
                    if (band) pen.setClip(260, 650, 620, 620);
                    pen.setComposite(AlphaComposite.Clear);
                    pen.fillRect(0, 0, 2560, 1440);
                    pen.setComposite(AlphaComposite.SrcOver);
                    if (library >= 0) {
                        pen.scale(2, 2);
                        buttons.clear();
                        pen.setColor(Color.WHITE);
                        pen.setFont(new Font("Microsoft YaHei", 0, 23));
                        pen.drawString(captions[library], 34, 48);
                        pen.drawString("← → 切换    ↑ ↓ 旋转    Esc 返回", 34, 680);
                    } else paintComponent(pen);
                    pen.dispose();
                    overlay.append(data, pixels(ui), band);
                }
                frame.send(out);
                long delay = (mode == Mode.MENU ? 4000000 : 6000000) - (System.nanoTime() - now);
                if (delay > 0) java.util.concurrent.locks.LockSupport.parkNanos(delay);
            }
        }
    }

    public static void main(String[] args) {
        try {
            new Stage().serve(args.length == 0 ? 39414 : Integer.parseInt(args[0]));
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }
}

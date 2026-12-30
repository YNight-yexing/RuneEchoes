package runeechoes;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Random;

final class DomainTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        check(ClientEvent.parse("1 70").equals(new ClientEvent.Key(70, true)));
        check(ClientEvent.parse("3 1.5 -2 7").equals(new ClientEvent.Look(1.5, -2, 7)));
        Stage client = new Stage();
        client.input("1 87");
        check(client.keys.contains(87));
        client.input("6 0");
        check(client.keys.isEmpty());
        double previousYaw = client.yaw;
        client.input("3 NaN 4 0");
        client.input("3 1");
        check(client.yaw == previousYaw);
        System.out.println("Input PASS: key, focus loss, mouse, malformed line");
        PuzzleProgress progress = new PuzzleProgress();
        for (int i = 0; i < 4; i++) {
            check(progress.complete(i));
            check(!progress.complete(i));
            check(progress.count() == i + 1);
        }
        int[] walls = {1, 1, 1, 1, 1, 1, 0, 0, 0, 1, 1, 1, 1, 1, 1};
        int[] offsets = {-5, 1, 5, -1};
        check(DistanceField.compute(walls, offsets, 6, v -> true)[8] == 2);
        check(DistanceField.compute(walls, offsets, 6, v -> v != 7)[8] == -1);
        check(!SwitchNetwork.coversAll(new int[] {3, 3}));
        Random random = new Random(152);
        for (int n = 4; n <= 6; n++) {
            for (int i = 0; i < 1000; i++) {
                TideLayout layout = TideLayout.generate(n, random);
                int[] links = layout.links();
                int buttons = SwitchNetwork.solution(links, layout.initial() ^ layout.target());
                check((layout.initial() ^ SwitchNetwork.effect(links, buttons)) == layout.target());
                links[0] = 0;
                check(layout.links()[0] != 0);
            }
        }
        FrameBuffer frame = new FrameBuffer();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        frame.begin().putInt(0x12345678);
        frame.send(output);
        frame.begin().put((byte) 9);
        frame.send(output);
        check(
                Arrays.equals(
                        output.toByteArray(),
                        new byte[] {4, 0, 0, 0, 120, 86, 52, 18, 1, 0, 0, 0, 9}));

        int[] pixels = new int[2560 * 1440];
        try (OverlayEncoder overlay = new OverlayEncoder()) {
            java.nio.ByteBuffer data = frame.begin();
            overlay.append(data, pixels, false);
            check(data.position() > 20);
            data = frame.begin();
            overlay.append(data, pixels, false);
            check(data.position() == 4);
            pixels[900 * 2560 + 410] = 0xff123456;
            overlay.append(data, pixels, true);
            data.flip();
            data.position(4);
            check(data.getInt() == 410 && data.getInt() == 900);
            check(data.getInt() == 1 && data.getInt() == 1);
            java.util.zip.Inflater decoder = new java.util.zip.Inflater();
            try {
                decoder.setInput(data);
                byte[] rgba = new byte[4];
                check(decoder.inflate(rgba) == 4);
                check(Arrays.equals(rgba, new byte[] {86, 52, 18, -1}));
            } finally {
                decoder.end();
            }
        }
        System.out.println("HUD PASS: initial, unchanged, single pixel zlib round trip");
        System.out.println("Domain PASS: progress, BFS, 3000 tide layouts, frame reuse");
    }
}

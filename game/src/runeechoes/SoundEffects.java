package runeechoes;

import static java.lang.Math.*;

import java.util.Set;
import java.util.concurrent.*;

import javax.sound.sampled.*;

/** Owns the effect workers and audio lines. A missing mixer must not stop gameplay. */
final class SoundEffects implements AutoCloseable {
    private final ExecutorService audio =
            Executors.newFixedThreadPool(
                    4,
                    r -> {
                        Thread t = new Thread(r);
                        t.setDaemon(true);
                        return t;
                    });
    private final Set<SourceDataLine> lines = ConcurrentHashMap.newKeySet();

    void play(int id) {
        if (audio.isShutdown()) return;
        audio.execute(
                () -> {
                    try (SourceDataLine line =
                            AudioSystem.getSourceDataLine(
                                    new AudioFormat(22050, 16, 1, true, false))) {
                        lines.add(line);
                        try {
                            double[] freq = {
                                270, 160, 110, 90, 440, 523, 330, 415, 494, 659, 146.83
                            };
                            int len =
                                    id == 10
                                            ? 52920
                                            : id == 5
                                                    ? 26000
                                                    : id == 4 ? 14000 : id == 0 ? 2300 : 6500;
                            byte[] data = new byte[len * 2];
                            double phase = 0;
                            for (int j = 0; j < len; j++) {
                                double p = j / (double) len, f = freq[id];
                                if (id == 4 || id == 5)
                                    f *= new double[] {1, 1.25, 1.5, 2}[(int) (p * 4)];
                                if (id > 0 && id < 4) f *= 2.1 - 1.65 * p;
                                phase += 2 * PI * f / 22050;
                                int v =
                                        (int)
                                                (4800
                                                        * min(1, j / 160.)
                                                        * pow(1 - p, 1.5)
                                                        * (sin(phase)
                                                                + .28 * sin(phase * 2.01)
                                                                + (id == 3
                                                                        ? .6 * sin(phase * .74)
                                                                        : 0)));
                                if (id == 10)
                                    v =
                                            (int)
                                                    (5700
                                                            * min(1, j / 60.)
                                                            * exp(-4 * p)
                                                            * (sin(phase)
                                                                    + .62 * sin(phase * 2.71)
                                                                    + .34 * sin(phase * 4.18)
                                                                    + .38 * sin(phase * 1.009)));
                                data[2 * j] = (byte) v;
                                data[2 * j + 1] = (byte) (v >> 8);
                            }
                            line.open(new AudioFormat(22050, 16, 1, true, false));
                            line.start();
                            line.write(data, 0, data.length);
                            line.drain();
                        } finally {
                            lines.remove(line);
                        }
                    } catch (Exception ignored) {
                    }
                });
    }

    @Override
    public void close() {
        audio.shutdownNow();
        for (SourceDataLine line : lines) line.close();
    }
}

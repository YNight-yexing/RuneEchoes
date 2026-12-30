package runeechoes;

import static java.lang.Math.*;

import java.nio.*;
import java.util.zip.Deflater;

/** Tracks the last transmitted HUD. The bounding rectangle is inclusive on both axes. */
final class OverlayEncoder implements AutoCloseable {
    private final ByteBuffer raw =
            ByteBuffer.allocate(2560 * 1440 * 4).order(ByteOrder.LITTLE_ENDIAN);
    private final Deflater zip = new Deflater(1);
    private final int[] previous = new int[2560 * 1440];
    private boolean first = true;

    void append(ByteBuffer data, int[] pix, boolean band) {

        int lo = 1440, hi = -1, left = 2560, right = -1;
        for (int y0 = band ? 650 : 0; y0 < (band ? 1270 : 1440); y0++) {
            int start = 2560 * y0, end = start + 2560;
            if (!first && java.util.Arrays.equals(pix, start, end, previous, start, end)) continue;
            lo = min(lo, y0);
            hi = y0;
            int l = start, r = end - 1;
            if (!first) {
                while (pix[l] == previous[l]) l++;
                while (pix[r] == previous[r]) r--;
            }
            left = min(left, l - start);
            right = max(right, r - start);
            System.arraycopy(pix, start, previous, start, 2560);
        }
        first = false;
        if (hi >= lo) {
            int width = right - left + 1;
            data.putInt(left).putInt(lo).putInt(width).putInt(hi - lo + 1);
            raw.clear();
            IntBuffer rows = raw.asIntBuffer();
            for (int y0 = lo; y0 <= hi; y0++) rows.put(pix, y0 * 2560 + left, width);
            zip.reset();
            zip.setLevel(band ? 0 : 1);
            zip.setInput(raw.array(), 0, rows.position() * 4);
            zip.finish();
            while (!zip.finished()) {
                if (!data.hasRemaining()) throw new java.nio.BufferOverflowException();
                data.position(
                        data.position()
                                + zip.deflate(data.array(), data.position(), data.remaining()));
            }
        }
    }

    @Override
    public void close() {
        zip.end();
    }
}

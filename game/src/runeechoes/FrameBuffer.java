package runeechoes;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Each TCP message starts with a little-endian body length, excluding the header. */
final class FrameBuffer {
    static final int CAPACITY = 24_000_000;
    private final ByteBuffer bytes = ByteBuffer.allocate(CAPACITY).order(ByteOrder.LITTLE_ENDIAN);

    ByteBuffer begin() {
        bytes.clear();
        bytes.position(Integer.BYTES);
        return bytes;
    }

    void send(OutputStream output) throws IOException {
        int end = bytes.position();
        bytes.putInt(0, end - Integer.BYTES);
        output.write(bytes.array(), 0, end);
    }
}

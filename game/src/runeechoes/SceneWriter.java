package runeechoes;

import java.nio.ByteBuffer;

/** Appends scene state to a frame owned by the transport. */
interface SceneWriter {
    void scene(ByteBuffer target, boolean reset, boolean world);
}

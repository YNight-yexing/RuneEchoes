package runeechoes;

/** A switch toggles a fixed set of bits. Switches commute and cancel in pairs. */
final class SwitchNetwork {
    private SwitchNetwork() {}

    static int effect(int[] links, int buttons) {
        int change = 0;
        for (int index = 0; index < links.length; index++) {
            if ((buttons & (1 << index)) != 0) change ^= links[index];
        }
        return change;
    }

    static int solution(int[] links, int difference) {
        for (int buttons = 1; buttons < (1 << links.length); buttons++)
            if (effect(links, buttons) == difference) return buttons;
        return 0;
    }

    static boolean coversAll(int[] links) {
        boolean[] seen = new boolean[1 << links.length];
        for (int buttons = 0; buttons < seen.length; buttons++) {
            int result = effect(links, buttons);
            if (seen[result]) return false;
            seen[result] = true;
        }
        return true;
    }
}

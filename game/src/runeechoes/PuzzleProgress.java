package runeechoes;

/** One bit per school. Only the first completion may trigger rewards. */
final class PuzzleProgress {
    private int completed;

    boolean complete(int school) {
        if (school < 0 || school >= 4)
            throw new IllegalArgumentException("Unknown puzzle: " + school);
        int flag = 1 << school;
        if ((completed & flag) != 0) return false;
        completed |= flag;
        return true;
    }

    int count() {
        return Integer.bitCount(completed);
    }

    int mask() {
        return completed;
    }
}

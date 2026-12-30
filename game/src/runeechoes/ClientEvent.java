package runeechoes;

/** UTF-8 protocol from EchoMode.cpp. Parse a whole line before mutating the game. */
sealed interface ClientEvent {
    record Key(int code, boolean down) implements ClientEvent {}

    record Look(double dx, double dy, int serial) implements ClientEvent {
        public Look {
            if (!Double.isFinite(dx) || !Double.isFinite(dy))
                throw new IllegalArgumentException("Nonfinite motion");
        }
    }

    record Pointer(int x, int y, boolean click) implements ClientEvent {}

    enum Signal implements ClientEvent {
        FOCUS_LOST,
        RELEASE,
        READY
    }

    static ClientEvent parse(String line) {
        String[] fields = line.strip().split("\\s+");
        return switch (fields[0]) {
            case "1", "2" -> new Key(Integer.parseInt(fields[1]), fields[0].equals("1"));
            case "3" ->
                    new Look(
                            Double.parseDouble(fields[1]),
                            Double.parseDouble(fields[2]),
                            fields.length > 3 ? Integer.parseInt(fields[3]) : -1);
            case "4", "5" ->
                    new Pointer(
                            Integer.parseInt(fields[1]),
                            Integer.parseInt(fields[2]),
                            fields[0].equals("5"));
            case "6" -> Signal.FOCUS_LOST;
            case "7" -> Signal.RELEASE;
            case "8" -> Signal.READY;
            default -> throw new IllegalArgumentException("Unknown opcode");
        };
    }
}

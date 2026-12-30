package runeechoes;

import java.util.Random;

/** Generated once per hard maze. Defensive copies protect the validated wiring. */
record TideLayout(int[] links, int initial, int target) {
    TideLayout {
        links = links.clone();
    }

    @Override
    public int[] links() {
        return links.clone();
    }

    static TideLayout generate(int tides, Random rng) {
        if (tides < 4 || tides > 6) throw new IllegalArgumentException("Bridge count: " + tides);
        int[] links = new int[tides];
        for (int attempt = 0; attempt < 256; attempt++) {
            // At most one single-bridge wheel. At least half toggle three bridges.
            int single = rng.nextBoolean() ? rng.nextInt(tides) : -1;
            int triples = 0;
            for (int i = 0; i < tides; i++) {
                int size = i == single ? 1 : 2 + rng.nextInt(2);
                if (size == 3) triples++;
                links[i] = 1 << i;
                while (Integer.bitCount(links[i]) < size) links[i] |= 1 << rng.nextInt(tides);
            }
            if (2 * triples < tides) continue;

            if (!SwitchNetwork.coversAll(links)) continue;
            int states = 1 << tides;
            return new TideLayout(links, rng.nextInt(states), rng.nextInt(states));
        }
        throw new IllegalStateException("No solvable tide layout in 256 attempts");
    }
}

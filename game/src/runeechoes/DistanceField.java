package runeechoes;

import java.util.Arrays;
import java.util.function.IntPredicate;

/** Unit-cost BFS. The maze generator keeps an impassable border around the grid. */
final class DistanceField {
    private DistanceField() {}

    static int[] compute(int[] walls, int[] offsets, int origin, IntPredicate allowed) {
        int[] distance = new int[walls.length];
        int[] queue = new int[walls.length];
        Arrays.fill(distance, -1);
        distance[origin] = 0;
        queue[0] = origin;
        int tail = 1;
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            for (int offset : offsets) {
                int next = cell + offset;
                if (walls[next] != 0 || distance[next] >= 0 || !allowed.test(next)) continue;
                distance[next] = distance[cell] + 1;
                queue[tail++] = next;
            }
        }
        return distance;
    }
}

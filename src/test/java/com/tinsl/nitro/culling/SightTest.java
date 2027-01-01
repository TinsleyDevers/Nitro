package com.tinsl.nitro.culling;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SightTest {
    private static final Sight.Blocks WALL = (x, y, z) -> x == 5;
    private static final Sight.Blocks WALL_WITH_HOLE = (x, y, z) -> x == 5 && !(y == 1 && z == 1);

    @Test
    void wallHidesAndHoleShows() {
        assertFalse(Sight.clear(WALL, 0.5, 1.5, 1.5, 9.5, 1.5, 1.5));
        assertFalse(Sight.clear(WALL, 9.5, 1.5, 1.5, 0.5, 1.5, 1.5));
        assertTrue(Sight.clear(WALL_WITH_HOLE, 0.5, 1.5, 1.5, 9.5, 1.5, 1.5));
        assertTrue(Sight.clear(WALL, 0.5, 1.5, 1.5, 4.5, 9.5, -7.5));
        assertFalse(Sight.anyPartVisible(WALL, 0.5, 1.5, 1.5, 7, 0, 0, 8, 2, 1));
        assertTrue(Sight.anyPartVisible((x, y, z) -> x == 5 && y < 3, 0.5, 1.5, 1.5, 6, 0, 0, 7, 9, 1));
    }

    @Test
    void endBlocksDoNotCount() {
        assertTrue(Sight.clear((x, y, z) -> x == 0 || x == 3, 0.5, 0.5, 0.5, 3.5, 0.5, 0.5));
    }

    /** Small steps along the line may miss a corner but never find a block the grid walk does not. */
    @Test
    void agreesWithSmallSteps() {
        Random random = new Random(7);
        for (int run = 0; run < 3000; run++) {
            long seed = random.nextLong();
            Sight.Blocks blocks = (x, y, z) -> (Long.hashCode((x * 73856093L ^ y * 19349663L ^ z * 83492791L ^ seed) * 0x9E3779B97F4A7C15L) & 15) == 0;
            double[] from = point(random);
            double[] to = point(random);
            if (hits(blocks, from, to)) {
                assertFalse(Sight.clear(blocks, from[0], from[1], from[2], to[0], to[1], to[2]));
            }
        }
    }

    private static double[] point(Random random) {
        return new double[] {random.nextDouble(-20, 20), random.nextDouble(-20, 20), random.nextDouble(-20, 20)};
    }

    private static boolean hits(Sight.Blocks blocks, double[] from, double[] to) {
        for (int i = 0; i <= 2000; i++) {
            int[] at = new int[3];
            boolean first = true;
            boolean last = true;
            for (int axis = 0; axis < 3; axis++) {
                at[axis] = (int) Math.floor(from[axis] + (to[axis] - from[axis]) * i / 2000);
                first &= at[axis] == (int) Math.floor(from[axis]);
                last &= at[axis] == (int) Math.floor(to[axis]);
            }
            if (!first && !last && blocks.solid(at[0], at[1], at[2])) {
                return true;
            }
        }
        return false;
    }
}

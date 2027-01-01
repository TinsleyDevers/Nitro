package com.tinsl.nitro.shapes;

import java.util.Arrays;
import java.util.BitSet;

/**
 * Joins voxel grids a row at a time. A row of up to 64 result cells along Z is one long, so the
 * boolean operator runs once per row instead of once per voxel. Each source row is stretched onto
 * the result grid once, however many result rows it ends up in.
 */
public final class RowJoin {
    public static final int MAX_ROW = 64;

    /** Voxels in vanilla's order: Z fastest, then Y, then X. */
    public record Grid(BitSet cells, int sizeX, int sizeY, int sizeZ) {}

    /** Inclusive-exclusive bounds, with vanilla's values when nothing is filled. */
    public static final class Result {
        public final BitSet cells;
        public int minX = Integer.MAX_VALUE;
        public int minY = Integer.MAX_VALUE;
        public int minZ = Integer.MAX_VALUE;
        public int maxX = Integer.MIN_VALUE + 1;
        public int maxY = Integer.MIN_VALUE + 1;
        public int maxZ = Integer.MIN_VALUE + 1;

        private Result(BitSet cells) {
            this.cells = cells;
        }
    }

    private RowJoin() {}

    /**
     * @param both       operator result where both shapes are filled
     * @param onlyFirst  operator result where only the first is
     * @param onlySecond operator result where only the second is
     */
    public static Result join(Grid first, Grid second, AxisMap xs, AxisMap ys, AxisMap zs,
                              boolean both, boolean onlyFirst, boolean onlySecond) {
        int row = zs.size;
        long[] words = new long[(xs.size * ys.size * row + 63) >>> 6];
        long[] firstRows = stretch(first, AxisMap.spread(zs.first, row, first.sizeZ));
        long[] secondRows = stretch(second, AxisMap.spread(zs.second, row, second.sizeZ));
        long keepBoth = both ? -1L : 0L;
        long keepFirst = onlyFirst ? -1L : 0L;
        long keepSecond = onlySecond ? -1L : 0L;

        int minX = Integer.MAX_VALUE;
        int maxX = -1;
        int minY = Integer.MAX_VALUE;
        int maxY = -1;
        long usedZ = 0L;
        int at = 0;
        for (int x = 0; x < xs.size; x++) {
            int firstX = xs.first[x];
            int secondX = xs.second[x];
            boolean firstInX = firstX >= 0 && firstX < first.sizeX;
            boolean secondInX = secondX >= 0 && secondX < second.sizeX;
            for (int y = 0; y < ys.size; y++, at += row) {
                int firstY = ys.first[y];
                int secondY = ys.second[y];
                long a = firstInX && firstY >= 0 && firstY < first.sizeY ? firstRows[firstX * first.sizeY + firstY] : 0L;
                long b = secondInX && secondY >= 0 && secondY < second.sizeY ? secondRows[secondX * second.sizeY + secondY] : 0L;
                long filled = a & b & keepBoth | a & ~b & keepFirst | b & ~a & keepSecond;
                if (filled == 0L) {
                    continue;
                }
                put(words, at, filled, row);
                usedZ |= filled;
                minX = Math.min(minX, x);
                maxX = x;
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }
        Result result = new Result(BitSet.valueOf(words));
        if (usedZ != 0L) {
            result.minX = minX;
            result.minY = minY;
            result.minZ = Long.numberOfTrailingZeros(usedZ);
            result.maxX = maxX + 1;
            result.maxY = maxY + 1;
            result.maxZ = 64 - Long.numberOfLeadingZeros(usedZ);
        }
        return result;
    }

    private static long[] stretch(Grid grid, long[] spread) {
        long[] rows = new long[grid.sizeX * grid.sizeY];
        int sizeZ = grid.sizeZ;
        BitSet cells = grid.cells;
        for (int bit = cells.nextSetBit(0); bit >= 0; ) {
            int row = bit / sizeZ;
            int end = Math.min(cells.nextClearBit(bit), (row + 1) * sizeZ);
            long mask = 0L;
            for (int z = bit - row * sizeZ, stop = end - row * sizeZ; z < stop; z++) {
                mask |= spread[z];
            }
            rows[row] |= mask;
            bit = cells.nextSetBit(end);
        }
        return rows;
    }

    /** Fills boxes given as cell ranges (x0, y0, z0, x1, y1, z1). Rows are at most 64 cells. */
    static Result boxes(int[] boxes, int count, int sizeX, int sizeY, int sizeZ) {
        long[] rows = new long[sizeX * sizeY];
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] high = new int[3];
        for (int i = 0; i < count * 6; i += 6) {
            int length = boxes[i + 5] - boxes[i + 2];
            if (length <= 0 || boxes[i] >= boxes[i + 3] || boxes[i + 1] >= boxes[i + 4]) {
                continue;
            }
            for (int axis = 0; axis < 3; axis++) {
                low[axis] = Math.min(low[axis], boxes[i + axis]);
                high[axis] = Math.max(high[axis], boxes[i + 3 + axis]);
            }
            long mask = -1L >>> (64 - length) << boxes[i + 2];
            for (int x = boxes[i]; x < boxes[i + 3]; x++) {
                for (int y = boxes[i + 1]; y < boxes[i + 4]; y++) {
                    rows[x * sizeY + y] |= mask;
                }
            }
        }
        long[] words = new long[(rows.length * sizeZ + 63) >>> 6];
        for (int i = 0, at = 0; i < rows.length; i++, at += sizeZ) {
            put(words, at, rows[i], sizeZ);
        }
        Result result = new Result(BitSet.valueOf(words));
        result.minX = low[0];
        result.minY = low[1];
        result.minZ = low[2];
        result.maxX = high[0];
        result.maxY = high[1];
        result.maxZ = high[2];
        return result;
    }

    private static void put(long[] words, int at, long row, int length) {
        int shift = at & 63;
        words[at >>> 6] |= row << shift;
        if (shift + length > 64) {
            words[(at >>> 6) + 1] |= row >>> (64 - shift);
        }
    }

    /** Sorted distinct values; neighbours closer than {@code epsilon} collapse onto the first. */
    static double[] distinct(double[] values, double epsilon) {
        Arrays.sort(values);
        int kept = 0;
        for (double value : values) {
            if (kept == 0 || value - values[kept - 1] > epsilon) {
                values[kept++] = value;
            }
        }
        return Arrays.copyOf(values, kept);
    }
}

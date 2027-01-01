package com.tinsl.nitro.shapes;

import java.util.Arrays;

/**
 * One axis of a shape join: which cell of each source shape every result cell comes from.
 * Cells outside a source are -1 or past its end, and count as empty.
 */
public final class AxisMap {
    int[] first;
    int[] second;
    int size;

    public AxisMap(int expected) {
        first = new int[Math.max(expected, 1)];
        second = new int[first.length];
    }

    /** Result cells arrive in order, so the result index is only checked. */
    public boolean add(int firstCell, int secondCell, int resultCell) {
        if (resultCell != size) {
            throw new IllegalStateException("result cells out of order");
        }
        if (size == first.length) {
            first = Arrays.copyOf(first, size * 2);
            second = Arrays.copyOf(second, size * 2);
        }
        first[size] = firstCell;
        second[size++] = secondCell;
        return true;
    }

    /** For each source cell, a mask of the result cells it covers. Needs at most 64 result cells. */
    static long[] spread(int[] cells, int size, int sourceSize) {
        long[] masks = new long[sourceSize];
        for (int i = 0; i < size; i++) {
            int cell = cells[i];
            if (cell >= 0 && cell < sourceSize) {
                masks[cell] |= 1L << i;
            }
        }
        return masks;
    }
}

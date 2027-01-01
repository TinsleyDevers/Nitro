package com.tinsl.nitro.client.model;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class StateSelectorTest {
    /** What vanilla does: look at every state and keep the ones whose values agree. */
    private static int[] scan(int[] sizes, int[] digits) {
        return IntStream.range(0, IntStream.of(sizes).reduce(1, (a, b) -> a * b)).filter(at -> {
            for (int i = sizes.length - 1; i >= 0; i--) {
                if (digits[i] >= 0 && at % sizes[i] != digits[i]) {
                    return false;
                }
                at /= sizes[i];
            }
            return true;
        }).toArray();
    }

    @Test
    void findsWhatAFullScanFinds() {
        Random random = new Random(3);
        for (int round = 0; round < 500; round++) {
            int[] sizes = IntStream.range(0, random.nextInt(6)).map(i -> 1 + random.nextInt(6)).toArray();
            int[] digits = IntStream.of(sizes).map(size -> random.nextInt(size + 1) - 1).toArray();
            assertArrayEquals(scan(sizes, digits), StateSelector.positions(sizes, digits));
        }
    }
}

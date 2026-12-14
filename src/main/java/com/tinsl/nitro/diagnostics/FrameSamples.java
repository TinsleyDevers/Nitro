package com.tinsl.nitro.diagnostics;

import java.util.Arrays;

/** Fixed-size rolling frame interval samples. Mutated and read on the render thread. */
public final class FrameSamples {
    public record Summary(int count, double medianMs, double p95Ms, double p99Ms, double worstMs, int over50Ms) {}

    private final long[] samples;
    private int count;
    private int cursor;
    private long previous;

    public FrameSamples(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        samples = new long[capacity];
    }

    public void frame(long now) {
        if (previous != 0 && now > previous) {
            samples[cursor] = now - previous;
            cursor = (cursor + 1) % samples.length;
            count = Math.min(count + 1, samples.length);
        }
        previous = now;
    }

    public void pause() {
        previous = 0;
    }

    public void reset() {
        cursor = 0;
        count = 0;
        pause();
    }

    public Summary snapshot() {
        if (count == 0) {
            return new Summary(0, 0, 0, 0, 0, 0);
        }
        long[] sorted = Arrays.copyOf(samples, count);
        Arrays.sort(sorted);
        int slow = 0;
        for (int i = count - 1; i >= 0 && sorted[i] > 50_000_000L; i--) {
            slow++;
        }
        return new Summary(count, percentile(sorted, .50), percentile(sorted, .95), percentile(sorted, .99),
            percentile(sorted, 1), slow);
    }

    private static double percentile(long[] sorted, double percentage) {
        return sorted[(int) Math.ceil(sorted.length * percentage) - 1] / 1_000_000.0;
    }
}

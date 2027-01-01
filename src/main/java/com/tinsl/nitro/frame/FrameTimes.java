package com.tinsl.nitro.frame;

import java.util.Arrays;

/** A growing list of durations in nanoseconds. */
final class FrameTimes {
    private long[] times = new long[256];
    private int count;

    void add(long nanos) {
        if (count == times.length) {
            times = Arrays.copyOf(times, count * 2);
        }
        times[count++] = nanos;
    }

    int count() {
        return count;
    }

    /** @param share 0.5 for the median, 0.99 for the time only one frame in a hundred exceeds */
    double millis(double share) {
        if (count == 0) {
            return 0;
        }
        long[] sorted = Arrays.copyOf(times, count);
        Arrays.sort(sorted);
        return sorted[Math.min(count - 1, (int) (count * share))] / 1e6;
    }

    double averageMillis() {
        return count == 0 ? 0 : Arrays.stream(times, 0, count).sum() / 1e6 / count;
    }
}

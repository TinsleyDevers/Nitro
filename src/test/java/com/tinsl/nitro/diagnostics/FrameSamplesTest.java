package com.tinsl.nitro.diagnostics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FrameSamplesTest {
    @Test
    void reportsRecentFrameIntervalsWithoutCountingMenuTime() {
        FrameSamples samples = new FrameSamples(4);
        samples.frame(1_000_000L);
        samples.frame(17_000_000L);
        samples.frame(77_000_000L);
        samples.pause();
        samples.frame(1_000_000_000L);
        samples.frame(1_010_000_000L);
        samples.frame(1_085_000_000L);
        samples.frame(1_105_000_000L);

        assertEquals(new FrameSamples.Summary(4, 20, 75, 75, 75, 2), samples.snapshot());
        samples.reset();
        assertEquals(0, samples.snapshot().count());
    }
}

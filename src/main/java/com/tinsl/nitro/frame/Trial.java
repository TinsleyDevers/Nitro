package com.tinsl.nitro.frame;

/**
 * Runs a few seconds with a feature on and off in turns and compares the time per frame.
 *
 * The turns go on, off, off, on, so a scene that slowly gets heavier weighs on both sides equally.
 */
final class Trial {
    private static final int TURNS = 24;
    private static final int FRAMES = 30;
    /** The first frames after a switch still carry work from before it. */
    private static final int SKIP = 3;
    /** Differences below this are noise. */
    private static final double TOLERANCE = 1.03;

    private final FrameTimes on = new FrameTimes();
    private final FrameTimes off = new FrameTimes();
    private int frame;

    boolean wantsOn() {
        int turn = frame / FRAMES % 4;
        return turn == 0 || turn == 3;
    }

    void add(long nanos) {
        if (frame % FRAMES >= SKIP) {
            (wantsOn() ? on : off).add(nanos);
        }
        frame++;
    }

    boolean done() {
        return frame >= TURNS * FRAMES;
    }

    boolean slower() {
        return on.averageMillis() > off.averageMillis() * TOLERANCE && on.millis(0.5) > off.millis(0.5) * TOLERANCE;
    }

    double millisOn() {
        return on.averageMillis();
    }

    double millisOff() {
        return off.averageMillis();
    }
}

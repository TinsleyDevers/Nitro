package com.tinsl.nitro.frame;

import org.lwjgl.glfw.GLFW;

import java.util.concurrent.locks.LockSupport;

/**
 * Ends each frame on time. Minecraft waits with a call that is only accurate to a few milliseconds,
 * so a 144 FPS limit gives frames of uneven length. This sleeps for most of the wait and spins for the
 * rest, and it learns how late the system tends to wake it.
 */
public final class FrameLimiter {
    private static final long SHORTEST_MARGIN = 200_000;
    private static final long LONGEST_MARGIN = 3_000_000;

    private static long last;
    private static long margin = 1_500_000;

    private FrameLimiter() {}

    public static void await(int fps) {
        long step = 1_000_000_000L / fps;
        long due = last + step;
        long now = System.nanoTime();
        if (now - due >= 0 || due - now > step) {
            // Already late, or the first frame. Starting over from here avoids a burst of short frames to catch up.
            last = now;
            return;
        }
        while (due - now > margin) {
            long wake = due - margin;
            LockSupport.parkNanos(wake - now);
            now = System.nanoTime();
            margin = nextMargin(margin, now - wake);
        }
        while (due - now > 0) {
            Thread.onSpinWait();
            now = System.nanoTime();
        }
        last = due;
        // Mouse and keys that arrived during the wait belong to the next frame.
        GLFW.glfwPollEvents();
    }

    /** Grows at once when a wake-up came late, shrinks slowly when they are punctual. */
    static long nextMargin(long margin, long late) {
        long wanted = late > margin / 2 ? late * 2 : margin - margin / 64;
        return Math.clamp(wanted, SHORTEST_MARGIN, LONGEST_MARGIN);
    }
}

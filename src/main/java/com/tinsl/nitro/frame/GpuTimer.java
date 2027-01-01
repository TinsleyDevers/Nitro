package com.tinsl.nitro.frame;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/**
 * Time the graphics card spends on a frame. Uses timestamps, because the F3 screen's own timer is of a
 * kind that only one user can have running. Results are picked up a few frames later so nothing waits.
 */
final class GpuTimer {
    private static final int FRAMES = 6;

    private final int[] starts = new int[FRAMES];
    private final int[] ends = new int[FRAMES];
    private int written;
    private int read;
    private boolean open;
    private double millis;

    static boolean supported() {
        return GL.getCapabilities().OpenGL33 || GL.getCapabilities().GL_ARB_timer_query;
    }

    void begin() {
        if (starts[0] == 0) {
            GL15.glGenQueries(starts);
            GL15.glGenQueries(ends);
        }
        collect();
        open = written - read < FRAMES;
        if (open) {
            GL33.glQueryCounter(starts[written % FRAMES], GL33.GL_TIMESTAMP);
        }
    }

    void end() {
        if (open) {
            GL33.glQueryCounter(ends[written++ % FRAMES], GL33.GL_TIMESTAMP);
            open = false;
        }
    }

    private void collect() {
        while (read < written && GL15.glGetQueryObjecti(ends[read % FRAMES], GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            long nanos = GL33.glGetQueryObjecti64(ends[read % FRAMES], GL15.GL_QUERY_RESULT)
                - GL33.glGetQueryObjecti64(starts[read % FRAMES], GL15.GL_QUERY_RESULT);
            read++;
            // A smooth value, one odd frame should not change the resolution.
            millis = millis == 0 ? nanos / 1e6 : millis * 0.9 + nanos / 1e6 * 0.1;
        }
    }

    double millis() {
        return millis;
    }
}

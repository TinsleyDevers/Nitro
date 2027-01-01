package com.tinsl.nitro.frame;

/** Picks how large the world is drawn, as a share of the window's width. Works in steps of 5%. */
final class Resolution {
    private static final double STEP = 0.05;
    private static final double AIM = 0.9;

    private Resolution() {}

    /**
     * @param gpuMillis what a frame costs the graphics card at {@code scale}
     * @param budget    what it may cost to reach the wanted FPS
     */
    static double next(double scale, double gpuMillis, double budget, double smallest) {
        if (gpuMillis <= 0) {
            return scale;
        }
        // Cost follows the number of pixels, the square of the scale.
        double ideal = scale * Math.sqrt(budget * AIM / gpuMillis);
        boolean tooSlow = gpuMillis > budget;
        boolean roomForNext = ideal >= scale + STEP;
        if (!tooSlow && !roomForNext) {
            return scale;
        }
        double stepped = Math.floor(ideal / STEP + 1e-6) * STEP;
        // Down at once, up one step at a time, so it settles instead of swinging.
        double wanted = tooSlow ? Math.min(stepped, scale - STEP) : scale + STEP;
        return Math.round(Math.clamp(wanted, smallest, 1) / STEP) * STEP;
    }
}

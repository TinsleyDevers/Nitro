package com.tinsl.nitro.frame;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.lwjgl.opengl.GL11.*;

class FramePacingTest {
    @Test
    void marginGrowsAtOnceAndShrinksSlowly() {
        assertEquals(2_000_000, FrameLimiter.nextMargin(1_000_000, 1_000_000));
        long shrunk = FrameLimiter.nextMargin(1_000_000, 10_000);
        assertTrue(shrunk < 1_000_000 && shrunk > 950_000);
        assertEquals(3_000_000, FrameLimiter.nextMargin(1_000_000, 50_000_000));
        assertEquals(200_000, FrameLimiter.nextMargin(200_000, 0));
    }

    @Test
    void trialFindsWhatIsSlowerAndIgnoresNoise() {
        assertTrue(run(2_000_000, 1_000_000).slower());
        assertFalse(run(1_000_000, 2_000_000).slower());
        assertFalse(run(1_010_000, 1_000_000).slower());
    }

    private static Trial run(long on, long off) {
        Trial trial = new Trial();
        while (!trial.done()) {
            trial.add(trial.wantsOn() ? on : off);
        }
        return trial;
    }

    @Test
    void trialIsFairWhenTheSceneGetsHeavier() {
        Trial trial = new Trial();
        for (int frame = 0; !trial.done(); frame++) {
            trial.add(1_000_000 + frame * 5_000L);
        }
        assertEquals(trial.millisOff(), trial.millisOn(), trial.millisOff() * 0.02);
        assertFalse(trial.slower());
    }

    @Test
    void resolutionReachesTheBudgetAndStaysThere() {
        double scale = 1;
        for (int i = 0; i < 40; i++) {
            scale = Resolution.next(scale, 25 * scale * scale, 16.6, 0.5);
        }
        double settled = scale;
        assertTrue(25 * settled * settled <= 16.6, "still too slow at " + settled);
        assertEquals(settled, Resolution.next(settled, 25 * settled * settled, 16.6, 0.5), 1e-9);
        assertTrue(settled > 0.7, "gave away more than needed: " + settled);
        for (int i = 0; i < 40; i++) {
            scale = Resolution.next(scale, 5 * scale * scale, 16.6, 0.5);
        }
        assertEquals(1, scale, 1e-9);
        assertEquals(0.5, Resolution.next(0.55, 500, 16.6, 0.5), 1e-9);
    }

    /** Text over a half transparent panel, stored first and then put on the world, against drawing both directly. */
    @Test
    void storedHudLooksLikeOneDrawnDirectly() {
        double[][] layers = {{0.1, 0.5}, {0.9, 1.0}, {0.3, 0.25}};
        double world = 0.6;
        double direct = world;
        double colour = 0;
        double alpha = 0;
        for (double[] layer : layers) {
            direct = layer[0] * layer[1] + direct * (1 - layer[1]);
            colour = layer[0] * layer[1] + colour * (1 - layer[1]);
            assertEquals(GL_ONE, HudBlend.sourceAlpha(GL_ONE_MINUS_SRC_ALPHA));
            assertEquals(GL_ONE_MINUS_SRC_ALPHA, HudBlend.destinationAlpha(GL_ONE_MINUS_SRC_ALPHA));
            alpha = layer[1] + alpha * (1 - layer[1]);
        }
        assertEquals(direct, colour + world * (1 - alpha), 1e-9);
    }

    @Test
    void crosshairAndVignetteNeedTheWorld() {
        assertTrue(HudBlend.needsWorld(GL_ONE_MINUS_DST_COLOR, GL_ONE_MINUS_SRC_COLOR));
        assertTrue(HudBlend.needsWorld(GL_ZERO, GL_ONE_MINUS_SRC_COLOR));
        assertFalse(HudBlend.needsWorld(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA));
        assertFalse(HudBlend.needsWorld(GL_SRC_ALPHA, GL_ONE));
    }
}

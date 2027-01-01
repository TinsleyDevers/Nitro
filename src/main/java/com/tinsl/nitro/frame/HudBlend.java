package com.tinsl.nitro.frame;

import static org.lwjgl.opengl.GL11.*;

/**
 * Blend factors for drawing into a transparent image instead of onto the world.
 *
 * Vanilla's usual blend replaces the image's alpha with that of the last thing drawn, so text on a
 * panel would punch a hole into the panel. Alpha has to add up instead. Blends that read what is
 * already on screen, like the inverted crosshair, cannot be stored in an image at all.
 */
final class HudBlend {
    private HudBlend() {}

    static boolean needsWorld(int source, int destination) {
        return switch (source) {
            case GL_DST_COLOR, GL_ONE_MINUS_DST_COLOR, GL_DST_ALPHA, GL_ONE_MINUS_DST_ALPHA -> true;
            default -> destination == GL_SRC_COLOR || destination == GL_ONE_MINUS_SRC_COLOR;
        };
    }

    /** Light added on top covers nothing, everything else covers as much as its alpha says. */
    static int sourceAlpha(int destination) {
        return destination == GL_ONE ? GL_ZERO : GL_ONE;
    }

    static int destinationAlpha(int destination) {
        return destination == GL_ONE ? GL_ONE : GL_ONE_MINUS_SRC_ALPHA;
    }
}

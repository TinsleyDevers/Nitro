package com.tinsl.nitro.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.jetbrains.annotations.Nullable;

/**
 * Stands in for Minecraft's main render target for a while. Mods that switch to a buffer of their own
 * ask for the main target to get back, and have to land in the substitute.
 */
public final class TargetSwap {
    @Nullable private static RenderTarget substitute;

    private TargetSwap() {}

    @Nullable
    public static RenderTarget current() {
        return substitute;
    }

    static void begin(RenderTarget target) {
        substitute = target;
    }

    static void end() {
        substitute = null;
    }
}

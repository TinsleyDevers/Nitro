package com.tinsl.nitro.mixin.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.tinsl.nitro.frame.DynamicResolution;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Vanilla leaves the viewport alone where all buffers have the window's size, glowing outlines for one. */
@Mixin(RenderTarget.class)
public abstract class ViewportMixin {
    @ModifyVariable(method = "_bindWrite", at = @At("HEAD"), argsOnly = true)
    private boolean nitro$matchSize(boolean setViewport) {
        return setViewport || DynamicResolution.resizing();
    }
}

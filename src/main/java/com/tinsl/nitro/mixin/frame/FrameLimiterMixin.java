package com.tinsl.nitro.mixin.frame;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tinsl.nitro.frame.FrameLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low limits keep vanilla's wait: it wakes up for input, which matters more than precision there. */
@Mixin(RenderSystem.class)
public abstract class FrameLimiterMixin {
    @Inject(method = "limitDisplayFPS", at = @At("HEAD"), cancellable = true, remap = false)
    private static void nitro$precise(int fps, CallbackInfo callback) {
        if (fps > 30) {
            FrameLimiter.await(fps);
            callback.cancel();
        }
    }
}

package com.tinsl.nitro.mixin.shaders;

import com.tinsl.nitro.shaders.ShaderCrashGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** Iris comes through here for each program of a pack, right before the graphics driver gets to see it. */
@Mixin(targets = "net.irisshaders.iris.pipeline.transform.TransformPatcher", remap = false)
public abstract class IrisLoadingMixin {
    @Inject(method = "transform", at = @At("HEAD"))
    private static void nitro$packIsLoading(CallbackInfoReturnable<Map<?, String>> callback) {
        ShaderCrashGuard.loading();
    }
}

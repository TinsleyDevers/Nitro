package com.tinsl.nitro.mixin.moonlight;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tinsl.nitro.resources.GenerationPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** See {@link GenerationPool}. */
@Mixin(targets = {
    "net.mehvahdjukaar.every_compat.dynamicpack.ClientDynamicResourcesHandler",
    "net.mehvahdjukaar.every_compat.dynamicpack.ServerDynamicResourcesHandler"}, remap = false)
public abstract class SingleTasksMixin {
    @ModifyExpressionValue(method = "regenerateDynamicAssets", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I"))
    private int nitro$oneByOne(int batch) {
        return GenerationPool.batch(batch);
    }
}

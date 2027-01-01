package com.tinsl.nitro.mixin.moreculling;

import com.tinsl.nitro.client.CullingShapes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With {@link MoreCullingLazyShapeMixin} the reload only has to say that the shapes are out of date, which
 * does not take a visit to each of the millions of block states.
 */
@Mixin(value = Minecraft.class, priority = 1500)
public abstract class StaleShapesMixin {
    /** The reload listener MoreCulling registers. Its name is a different one in every launch, apart from this part. */
    @Inject(method = "/onBlockRenderManagerInitialized\\$1(\\$\\d+)?$/", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void nitro$allAtOnce(CallbackInfo callback) {
        CullingShapes.startOver();
        callback.cancel();
    }
}

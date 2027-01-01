package com.tinsl.nitro.mixin.culling;

import com.tinsl.nitro.culling.HiddenObjects;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class CullingFrameMixin {
    @Inject(method = "prepareCullFrustum", at = @At("HEAD"))
    private void nitro$beginFrame(CallbackInfo callback) {
        HiddenObjects.beginFrame();
    }
}

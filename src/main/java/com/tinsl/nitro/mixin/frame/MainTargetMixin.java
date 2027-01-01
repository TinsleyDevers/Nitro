package com.tinsl.nitro.mixin.frame;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.tinsl.nitro.frame.TargetSwap;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MainTargetMixin {
    @ModifyReturnValue(method = "getMainRenderTarget", at = @At("RETURN"))
    private RenderTarget nitro$substitute(RenderTarget main) {
        RenderTarget substitute = TargetSwap.current();
        return substitute == null ? main : substitute;
    }
}

package com.tinsl.nitro.mixin.frame;

import com.mojang.blaze3d.platform.GlStateManager;
import com.tinsl.nitro.frame.HudCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Keeps the alpha of the stored HUD image correct while it is being drawn. */
@Mixin(value = GlStateManager.class, remap = false)
public abstract class HudBlendMixin {
    @Shadow
    public static void _blendFuncSeparate(int source, int destination, int sourceAlpha, int destinationAlpha) {
        throw new AssertionError();
    }

    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static int nitro$sourceAlpha(int sourceAlpha, int source, int destination) {
        return HudCache.storing() ? HudCache.sourceAlpha(source, destination) : sourceAlpha;
    }

    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private static int nitro$destinationAlpha(int destinationAlpha, int source, int destination) {
        return HudCache.storing() ? HudCache.destinationAlpha(destination) : destinationAlpha;
    }

    @Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true)
    private static void nitro$separateAlpha(int source, int destination, CallbackInfo callback) {
        if (HudCache.storing()) {
            _blendFuncSeparate(source, destination, source, destination);
            callback.cancel();
        }
    }
}

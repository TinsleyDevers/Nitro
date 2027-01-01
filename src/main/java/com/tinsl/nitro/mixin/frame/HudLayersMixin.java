package com.tinsl.nitro.mixin.frame;

import com.tinsl.nitro.frame.HudCache;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.gui.GuiLayerManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Draws only the layers that belong to the current pass, see {@link HudCache}. */
@Mixin(value = GuiLayerManager.class, remap = false)
public abstract class HudLayersMixin {
    @Shadow @Final private List<GuiLayerManager.NamedLayer> layers;

    @Inject(method = "renderInner", at = @At("HEAD"), cancellable = true)
    private void nitro$onlyStoredLayers(GuiGraphics graphics, DeltaTracker time, CallbackInfo callback) {
        if (HudCache.drawLayers(layers, graphics, time)) {
            callback.cancel();
        }
    }
}

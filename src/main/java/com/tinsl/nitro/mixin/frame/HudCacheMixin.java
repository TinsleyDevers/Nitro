package com.tinsl.nitro.mixin.frame;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.frame.HudCache;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Gui.class)
public abstract class HudCacheMixin {
    @WrapMethod(method = "render")
    private void nitro$throughCache(GuiGraphics graphics, DeltaTracker time, Operation<Void> original) {
        HudCache.render(graphics, time, () -> original.call(graphics, time));
    }
}

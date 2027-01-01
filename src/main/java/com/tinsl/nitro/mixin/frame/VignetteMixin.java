package com.tinsl.nitro.mixin.frame;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.border.WorldBorder;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In daylight the vignette fades to nothing but is still blended over the whole screen. */
@Mixin(Gui.class)
public abstract class VignetteMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public float vignetteBrightness;

    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
    private void nitro$skipInvisible(GuiGraphics graphics, @Nullable Entity entity, CallbackInfo callback) {
        if (vignetteBrightness >= 0.5F / 255 || minecraft.level == null) {
            return;
        }
        WorldBorder border = minecraft.level.getWorldBorder();
        double moving = Math.min(border.getLerpSpeed() * border.getWarningTime() * 1000, Math.abs(border.getLerpTarget() - border.getSize()));
        if (entity != null && border.getDistanceToBorder(entity) < Math.max(border.getWarningBlocks(), moving)) {
            return;
        }
        // What the full method leaves behind.
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        callback.cancel();
    }
}

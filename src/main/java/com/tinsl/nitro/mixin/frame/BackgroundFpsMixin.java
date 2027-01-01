package com.tinsl.nitro.mixin.frame;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tinsl.nitro.common.NitroSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Draws fewer frames while another window has focus. Loading is left alone, it needs the frames. */
@Mixin(Minecraft.class)
public abstract class BackgroundFpsMixin {
    @Unique private static final int NITRO$LIMIT = NitroSettings.load(FMLPaths.GAMEDIR.get()).backgroundFps;

    @Shadow private boolean windowActive;
    @Shadow @Nullable private Overlay overlay;

    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
    private int nitro$background(int limit) {
        return windowActive || overlay != null ? limit : Math.min(limit, NITRO$LIMIT);
    }
}

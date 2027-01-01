package com.tinsl.nitro.mixin.frame;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.tinsl.nitro.frame.PendingScreenshot;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;

/** Runs vanilla's method once the picture has arrived, so events, names and messages stay the same. */
@Mixin(Screenshot.class)
public abstract class ScreenshotMixin {
    @Unique @Nullable private static NativeImage nitro$picture;

    @Shadow
    private static void _grab(File folder, @Nullable String name, RenderTarget target, Consumer<Component> message) {
        throw new AssertionError();
    }

    @Inject(method = "_grab", at = @At("HEAD"), cancellable = true)
    private static void nitro$later(File folder, @Nullable String name, RenderTarget target, Consumer<Component> message, CallbackInfo callback) {
        if (nitro$picture == null) {
            PendingScreenshot.take(target, picture -> {
                nitro$picture = picture;
                try {
                    _grab(folder, name, target, message);
                } finally {
                    nitro$picture = null;
                }
            });
            callback.cancel();
        }
    }

    @WrapOperation(method = "_grab", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Screenshot;takeScreenshot(Lcom/mojang/blaze3d/pipeline/RenderTarget;)Lcom/mojang/blaze3d/platform/NativeImage;"))
    private static NativeImage nitro$finished(RenderTarget target, Operation<NativeImage> original) {
        return nitro$picture != null ? nitro$picture : original.call(target);
    }
}

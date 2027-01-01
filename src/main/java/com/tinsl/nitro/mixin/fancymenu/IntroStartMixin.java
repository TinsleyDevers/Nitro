package com.tinsl.nitro.mixin.fancymenu;

import com.tinsl.nitro.startup.IntroPreload;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

@Mixin(ModelManager.class)
public abstract class IntroStartMixin {
    @Inject(method = "reload", at = @At("HEAD"))
    private void nitro$startIntro(CallbackInfoReturnable<CompletableFuture<Void>> callback) {
        IntroPreload.start();
    }
}

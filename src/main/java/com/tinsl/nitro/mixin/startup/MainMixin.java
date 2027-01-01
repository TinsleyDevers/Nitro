package com.tinsl.nitro.mixin.startup;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.startup.ClassPreload;
import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Main.class)
public abstract class MainMixin {
    @Inject(method = "main", at = @At("HEAD"))
    private static void nitro$loadClassesEarly(CallbackInfo callback) {
        ClassPreload.start();
    }

    /** A report nobody reads, so that the classes for a real one are there if memory runs out. */
    @WrapOperation(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/CrashReport;preload()V"))
    private static void nitro$practiceCrashMeanwhile(Operation<Void> original) {
        Thread thread = new Thread(() -> original.call(), "Nitro crash report");
        thread.setDaemon(true);
        thread.start();
    }
}

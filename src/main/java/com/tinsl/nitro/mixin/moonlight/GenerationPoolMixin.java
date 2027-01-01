package com.tinsl.nitro.mixin.moonlight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.resources.GenerationPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.ExecutorService;

@Mixin(targets = "net.mehvahdjukaar.moonlight.api.resources.pack.DynamicResourcesProvider", remap = false)
public abstract class GenerationPoolMixin {
    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Ljava/util/concurrent/Executors;newCachedThreadPool()Ljava/util/concurrent/ExecutorService;"))
    private static ExecutorService nitro$onePerCore(Operation<ExecutorService> original) {
        return GenerationPool.create();
    }
}

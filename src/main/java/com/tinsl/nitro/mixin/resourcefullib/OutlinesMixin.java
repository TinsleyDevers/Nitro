package com.tinsl.nitro.mixin.resourcefullib;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.Nitro;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Resourceful Lib works out the outline of every block with a shape of its own while the loading screen
 * waits. Nothing asks for one before the player looks at a block, so this happens next to the rest.
 */
@Mixin(targets = "com.teamresourceful.resourcefullib.client.highlights.HighlightHandler", remap = false)
public abstract class OutlinesMixin {
    @Unique private static volatile CompletableFuture<Void> nitro$outlines = CompletableFuture.completedFuture(null);

    @WrapMethod(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V")
    private void nitro$applyLater(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler, Operation<Void> original) {
        nitro$outlines = nitro$outlines.thenRunAsync(() -> {
            try {
                original.call(files, manager, InactiveProfiler.INSTANCE);
            } catch (RuntimeException e) {
                Nitro.LOGGER.error("Resourceful Lib could not read its block outlines", e);
            }
        }, Util.backgroundExecutor());
    }

    @Inject(method = "onBlockHighlight", at = @At("HEAD"))
    private static void nitro$outlinesReady(CallbackInfoReturnable<Boolean> callback) {
        nitro$outlines.join();
    }
}

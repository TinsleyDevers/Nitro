package com.tinsl.nitro.mixin.vortex;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.Nitro;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import com.google.gson.JsonElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Create Deep Seas loads the model of every block that gives light to find its colour, four seconds of the
 * loading screen here. Nothing needs the colours before a world is on screen, and its lists are swapped in
 * whole when they are done, so the search can go on in the background.
 */
@Mixin(targets = "com.maxenonyme.vortexengine.light.GlowDefinitions", remap = false)
public abstract class GlowScanMixin {
    @Unique private static final AtomicInteger nitro$reload = new AtomicInteger();

    @WrapMethod(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V")
    private void nitro$inBackground(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler,
                                    Operation<Void> original) {
        int reload = nitro$reload.incrementAndGet();
        Util.backgroundExecutor().execute(() -> {
            if (reload != nitro$reload.get()) {
                return;
            }
            try {
                original.call(files, manager, InactiveProfiler.INSTANCE);
            } catch (RuntimeException e) {
                Nitro.LOGGER.warn("Nitro: finding glowing blocks in the background failed, trying again on the main thread", e);
                Minecraft.getInstance().execute(() -> original.call(files, manager, InactiveProfiler.INSTANCE));
            }
        });
    }

    /** Goes through the loaded chunks, which belong to the main thread. */
    @WrapOperation(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        at = @At(value = "INVOKE", target = "Lcom/maxenonyme/vortexengine/light/LightIndex;rescanAll()V"))
    private void nitro$onMain(Operation<Void> original) {
        Minecraft.getInstance().execute(original::call);
    }
}

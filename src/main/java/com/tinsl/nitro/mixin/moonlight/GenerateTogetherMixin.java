package com.tinsl.nitro.mixin.moonlight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.resources.GenerationPool;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Before anything else is loaded, every mod with generated resources makes its pack, one mod after the other. */
@Mixin(targets = "net.mehvahdjukaar.moonlight.core.pack.DynamicResourcesInternals", remap = false)
public abstract class GenerateTogetherMixin {
    @WrapOperation(method = "lambda$init$2", at = @At(value = "INVOKE",
        target = "Lnet/mehvahdjukaar/moonlight/api/resources/pack/DynamicResourcesProvider;reload(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/mehvahdjukaar/moonlight/api/misc/IProgressTracker;)V"))
    private static void nitro$start(@Coerce Object pack, ResourceManager manager, @Coerce Object progress, Operation<Void> original) {
        GenerationPool.start(pack.toString(), () -> original.call(pack, manager, progress));
    }

    /** Marks the packs as up to date, which they are once all of them are done. */
    @WrapOperation(method = "lambda$init$2", at = @At(value = "INVOKE",
        target = "Lnet/mehvahdjukaar/moonlight/api/resources/pack/GlobalCachedStrategy;writeNewState(Lnet/minecraft/server/packs/PackType;)V"))
    private static void nitro$await(PackType type, Operation<Void> original) {
        GenerationPool.await();
        original.call(type);
    }
}

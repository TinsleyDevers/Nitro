package com.tinsl.nitro.mixin.snow;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.diagnostics.NitroDiagnostics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.BiConsumer;

/** Keep Snow's existing pack ordering and skip models the loader already knows have no metadata. */
@Mixin(targets = "snownee.snow.util.ClientProxy", remap = false)
abstract class SnowModelMetadataMixin {
    @WrapOperation(method = "lambda$onInitializeClient$5", at = @At(value = "INVOKE",
        target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V", ordinal = 0), require = 0)
    private static void nitro$skipMetadataLessModels(Map<ResourceLocation, Resource> models,
            BiConsumer<ResourceLocation, Resource> scan, Operation<Void> original) {
        int[] skipped = {0};
        original.call(models, (BiConsumer<ResourceLocation, Resource>) (id, resource) -> {
            if (resource.getClass() != Resource.class || !(resource instanceof ResourceMetadataAccessor access)
                || access.nitro$metadataSupplier() != ResourceMetadata.EMPTY_SUPPLIER) {
                scan.accept(id, resource);
            } else {
                skipped[0]++;
            }
        });
        if (NitroDiagnostics.detailed()) {
            Nitro.LOGGER.info("Nitro diagnostics: Snow! Real Magic skipped {} of {} model metadata callbacks",
                skipped[0], models.size());
        }
    }
}

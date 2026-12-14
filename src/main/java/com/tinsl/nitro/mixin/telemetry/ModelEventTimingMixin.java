package com.tinsl.nitro.mixin.telemetry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.diagnostics.NitroDiagnostics;
import net.minecraft.client.resources.model.AtlasSet;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Map;

/** Times both model-event dispatches, including any existing ModernFix wrappers. */
@Mixin(value = ClientHooks.class, remap = false)
abstract class ModelEventTimingMixin {
    @WrapMethod(method = "onModifyBakingResult")
    private static void nitro$timeModelChanges(Map<ModelResourceLocation, BakedModel> models,
                                               Map<ResourceLocation, AtlasSet.StitchResult> atlases, ModelBakery bakery,
                                               Operation<Void> original) {
        long started = System.nanoTime();
        try {
            original.call(models, atlases, bakery);
        } finally {
            NitroDiagnostics.modelEvent(false, System.nanoTime() - started);
        }
    }

    @WrapMethod(method = "onModelBake")
    private static void nitro$timeModelCompletion(ModelManager manager, Map<ModelResourceLocation, BakedModel> models,
                                                   ModelBakery bakery, Operation<Void> original) {
        long started = System.nanoTime();
        try {
            original.call(manager, models, bakery);
        } finally {
            NitroDiagnostics.modelEvent(true, System.nanoTime() - started);
        }
    }
}

package com.tinsl.nitro.mixin.models;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Athena asks each of its loaders about every state of every block in the game, and each answer
 * reads the block's JSON again. The answer is per block, so it is kept until Athena gets new data.
 */
@Mixin(targets = "earth.terrarium.athena.impl.loading.AthenaResourceLoader", remap = false)
public abstract class AthenaLookupMixin {
    @Unique private static final Map<ResourceLocation, Map<ResourceLocation, Optional<JsonObject>>> NITRO$ANSWERS = new ConcurrentHashMap<>();

    @WrapMethod(method = "getData")
    private static JsonObject nitro$askOncePerBlock(ResourceLocation loader, ResourceLocation block, Operation<JsonObject> original) {
        return NITRO$ANSWERS.computeIfAbsent(loader, id -> new ConcurrentHashMap<>())
            .computeIfAbsent(block, id -> Optional.ofNullable(original.call(loader, id))).orElse(null);
    }

    @Inject(method = {"setGetter", "reload"}, at = @At("RETURN"))
    private static void nitro$newData(CallbackInfo callback) {
        NITRO$ANSWERS.clear();
    }
}

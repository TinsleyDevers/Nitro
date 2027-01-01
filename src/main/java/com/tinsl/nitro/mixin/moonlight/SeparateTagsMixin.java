package com.tinsl.nitro.mixin.moonlight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.resources.GeneratedTags;
import net.minecraft.tags.TagBuilder;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.BiFunction;

/**
 * A generated tag that is for blocks and items was kept as one builder for both, so what another mod then
 * added for blocks only was in the item tag as well. Whether that happened changed from start to start:
 * Every Compat's 58 beams were planks in about half of them. Each gets a builder of its own.
 */
@Mixin(targets = "net.mehvahdjukaar.moonlight.api.resources.pack.ResourceSink", remap = false)
public abstract class SeparateTagsMixin {
    @WrapOperation(method = "addTag", at = @At(value = "INVOKE",
        target = "Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"))
    private Object nitro$ownBuilder(Map<?, ?> tags, Object key, Object builder, BiFunction<?, ?, ?> merge, Operation<Object> original) {
        return original.call(tags, key, GeneratedTags.copy((TagBuilder) builder, ((TagKey<?>) key).location()), merge);
    }
}

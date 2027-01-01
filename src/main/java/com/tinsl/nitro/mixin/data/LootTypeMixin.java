package com.tinsl.nitro.mixin.data;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.tinsl.nitro.data.LootAhead;
import net.minecraft.world.level.storage.loot.LootDataType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LootDataType.class)
public abstract class LootTypeMixin {
    @WrapOperation(method = "deserialize", at = @At(value = "INVOKE",
        target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"))
    private DataResult<?> nitro$decoded(Codec<?> codec, DynamicOps<?> ops, Object json, Operation<DataResult<?>> original) {
        DataResult<?> decoded = LootAhead.take(json);
        return decoded != null ? decoded : original.call(codec, ops, json);
    }
}

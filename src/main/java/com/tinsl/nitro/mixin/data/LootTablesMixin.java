package com.tinsl.nitro.mixin.data;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.tinsl.nitro.data.LootAhead;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.world.level.storage.loot.LootDataType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.BiConsumer;

@Mixin(ReloadableServerRegistries.class)
public abstract class LootTablesMixin {
    /** In the task that loads one kind of loot data. */
    @WrapOperation(method = "/^lambda\\$scheduleElementParse\\$\\d+$/", require = 0,
        at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
    private static void nitro$decodeTogether(Map<ResourceLocation, JsonElement> files, BiConsumer<ResourceLocation, JsonElement> register,
                                             Operation<Void> original, @Local(argsOnly = true) LootDataType<?> type,
                                             @Local(argsOnly = true) RegistryOps<JsonElement> ops) {
        LootAhead.decode(type.conditionalCodec(), ops, files.values());
        try {
            original.call(files, register);
        } finally {
            LootAhead.done();
        }
    }
}

package com.tinsl.nitro.mixin.puzzles;

import com.tinsl.nitro.client.PuzzlesModelView;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** These mods replace a handful of vanilla blocks, and are asked about every state of every block to find them. */
@Mixin(targets = {
    "fuzs.easyanvils.client.handler.BlockModelHandler",
    "fuzs.easymagic.client.handler.BlockModelHandler",
    "fuzs.visualworkbench.client.handler.BlockModelHandler"
}, remap = false)
public abstract class BlockReplacementsMixin {
    @Shadow(remap = false)
    @Final
    private static Supplier<Map<ModelResourceLocation, ModelResourceLocation>> MODEL_LOCATIONS;
    @Unique
    private static Set<ResourceLocation> nitro$blocks;

    @Inject(method = "onModifyUnbakedModel", at = @At("HEAD"))
    private static void nitro$onlyTheirBlocks(ModelResourceLocation model, Supplier<?> unbaked, Function<?, ?> getter,
                                              BiConsumer<?, ?> adder, CallbackInfoReturnable<?> callback) {
        Set<ResourceLocation> blocks = nitro$blocks;
        if (blocks == null) {
            blocks = new HashSet<>();
            for (ModelResourceLocation replaced : MODEL_LOCATIONS.get().keySet()) {
                blocks.add(replaced.id());
            }
            nitro$blocks = blocks;
        }
        if (!blocks.contains(model.id())) {
            PuzzlesModelView.skipRestOf(model.id());
        }
    }
}

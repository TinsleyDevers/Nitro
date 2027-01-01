package com.tinsl.nitro.mixin.puzzles;

import com.tinsl.nitro.client.PuzzlesModelView;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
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

/** Diagonal Fences and Walls change fences, walls and panes only. */
@Mixin(targets = "fuzs.diagonalblocks.client.handler.DiagonalModelHandler", remap = false)
public abstract class DiagonalModelsMixin {
    @Shadow
    @Final
    private static Supplier<Map<?, Map<ResourceLocation, Block>>> BASE_BLOCKS_BY_DIAGONAL_LOCATION;
    @Unique
    private static Set<ResourceLocation> nitro$blocks;

    @Inject(method = "onModifyUnbakedModel", at = @At("HEAD"))
    private static void nitro$onlyDiagonalBlocks(ModelResourceLocation model, Supplier<?> unbaked, Function<?, ?> getter,
                                                 BiConsumer<?, ?> adder, CallbackInfoReturnable<?> callback) {
        Set<ResourceLocation> blocks = nitro$blocks;
        if (blocks == null) {
            blocks = new HashSet<>();
            for (Map<ResourceLocation, Block> ofOneKind : BASE_BLOCKS_BY_DIAGONAL_LOCATION.get().values()) {
                blocks.addAll(ofOneKind.keySet());
            }
            nitro$blocks = blocks;
        }
        if (!blocks.contains(model.id())) {
            PuzzlesModelView.skipRestOf(model.id());
        }
    }
}

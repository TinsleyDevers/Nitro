package com.tinsl.nitro.mixin.framedblocks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.InfestedRotatedPillarBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

/**
 * FramedBlocks looks for the blocks it can turn. It works out the shape and light of every block before it
 * asks for the block's type, and only goes on with these five.
 */
@Mixin(targets = "xfacthd.framedblocks.common.data.camo.block.rotator.BlockCamoRotators", remap = false)
public abstract class CamoRotatorsMixin {
    @WrapOperation(method = "reloadSync", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/DefaultedRegistry;forEach(Ljava/util/function/Consumer;)V"))
    private static void nitro$typeFirst(DefaultedRegistry<Block> blocks, Consumer<Block> check, Operation<Void> original) {
        original.call(blocks, (Consumer<Block>) block -> {
            if (block instanceof RotatedPillarBlock || block instanceof InfestedRotatedPillarBlock || block instanceof DirectionalBlock
                || block instanceof HorizontalDirectionalBlock || block instanceof RedstoneLampBlock) {
                check.accept(block);
            }
        });
    }
}

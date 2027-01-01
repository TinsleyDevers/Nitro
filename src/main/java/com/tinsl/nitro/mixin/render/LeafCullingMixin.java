package com.tinsl.nitro.mixin.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Drops leaf faces deep inside a tree. A face stays while at most one other leaf block covers it, so
 * a canopy keeps two visible layers and does not look hollow.
 *
 * This is NeoForge's own face hiding hook, which vanilla and Sodium both ask while building a chunk.
 */
@Mixin(LeavesBlock.class)
public abstract class LeafCullingMixin implements IBlockExtension {
    /** {@code side} points from this block to the neighbour whose face is in question. */
    @Override
    public boolean hidesNeighborFace(BlockGetter level, BlockPos pos, BlockState state, BlockState neighbour, Direction side) {
        if (!(neighbour.getBlock() instanceof LeavesBlock)) {
            return false;
        }
        // Breaking a block only rebuilds sections next to it. Two blocks across a border would go unnoticed.
        int along = pos.get(side.getAxis());
        int toNeighbour = side.getAxisDirection().getStep();
        if (SectionPos.blockToSectionCoord(along) != SectionPos.blockToSectionCoord(along + toNeighbour)) {
            return false;
        }
        return level.getBlockState(pos.relative(side, -1)).getBlock() instanceof LeavesBlock;
    }
}

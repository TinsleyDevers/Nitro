package com.tinsl.nitro.mixin.shapes;

import com.tinsl.nitro.shapes.AxisMap;
import com.tinsl.nitro.shapes.RowJoin;
import com.tinsl.nitro.shapes.VoxelGrid;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.IndexMerger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.BitSet;

/** Hands shape joins to {@link RowJoin}. Vanilla runs three nested callbacks for every voxel. */
@Mixin(BitSetDiscreteVoxelShape.class)
public abstract class VoxelJoinMixin implements VoxelGrid {
    @Shadow @Final @Mutable private BitSet storage;
    @Shadow private int xMin;
    @Shadow private int yMin;
    @Shadow private int zMin;
    @Shadow private int xMax;
    @Shadow private int yMax;
    @Shadow private int zMax;

    @Inject(method = "join", at = @At("HEAD"), cancellable = true)
    private static void nitro$joinRows(DiscreteVoxelShape first, DiscreteVoxelShape second, IndexMerger xs, IndexMerger ys,
                                       IndexMerger zs, BooleanOp op, CallbackInfoReturnable<BitSetDiscreteVoxelShape> result) {
        int row = zs.size() - 1;
        if (row > RowJoin.MAX_ROW || op.apply(false, false)) {
            return;
        }
        RowJoin.Result joined = RowJoin.join(nitro$grid(first), nitro$grid(second), nitro$map(xs), nitro$map(ys), nitro$map(zs),
            op.apply(true, true), op.apply(true, false), op.apply(false, true));
        BitSetDiscreteVoxelShape shape = new BitSetDiscreteVoxelShape(xs.size() - 1, ys.size() - 1, row);
        ((VoxelGrid) (Object) shape).nitro$fill(joined);
        result.setReturnValue(shape);
    }

    @Unique
    private static AxisMap nitro$map(IndexMerger merger) {
        AxisMap map = new AxisMap(merger.size() - 1);
        merger.forMergedIndexes(map::add);
        return map;
    }

    /** Slices and other views have no bits of their own, so theirs are read once up front. */
    @Unique
    private static RowJoin.Grid nitro$grid(DiscreteVoxelShape shape) {
        int sizeX = shape.getXSize();
        int sizeY = shape.getYSize();
        int sizeZ = shape.getZSize();
        if ((Object) shape instanceof VoxelGrid grid) {
            return new RowJoin.Grid(grid.nitro$cells(), sizeX, sizeY, sizeZ);
        }
        BitSet cells = new BitSet(sizeX * sizeY * sizeZ);
        for (int x = 0, at = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++, at++) {
                    if (shape.isFull(x, y, z)) {
                        cells.set(at);
                    }
                }
            }
        }
        return new RowJoin.Grid(cells, sizeX, sizeY, sizeZ);
    }

    @Override
    public BitSet nitro$cells() {
        return storage;
    }

    @Override
    public void nitro$fill(RowJoin.Result joined) {
        storage = joined.cells;
        xMin = joined.minX;
        yMin = joined.minY;
        zMin = joined.minZ;
        xMax = joined.maxX;
        yMax = joined.maxY;
        zMax = joined.maxZ;
    }
}

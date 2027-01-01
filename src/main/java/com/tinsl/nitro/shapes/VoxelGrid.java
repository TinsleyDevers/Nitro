package com.tinsl.nitro.shapes;

import java.util.BitSet;

/** Direct access to the bits of a vanilla voxel shape. */
public interface VoxelGrid {
    BitSet nitro$cells();

    void nitro$fill(RowJoin.Result joined);
}

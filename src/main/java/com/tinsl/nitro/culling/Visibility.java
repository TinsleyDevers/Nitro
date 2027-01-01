package com.tinsl.nitro.culling;

import net.minecraft.world.phys.AABB;

/** The render thread writes the box and reads the answer, the culling thread does the opposite. */
public final class Visibility {
    volatile boolean hidden;
    volatile boolean waiting;
    /** Set before {@link #waiting}, read after it. */
    AABB box;
    long asked;
}

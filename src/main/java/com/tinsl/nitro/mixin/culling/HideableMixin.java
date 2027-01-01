package com.tinsl.nitro.mixin.culling;

import com.tinsl.nitro.culling.Hideable;
import com.tinsl.nitro.culling.Visibility;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({Entity.class, BlockEntity.class})
public abstract class HideableMixin implements Hideable {
    @Unique private Visibility nitro$visibility;

    /** Made on first use, most of a world's block entities are never drawn. */
    @Override
    public Visibility nitro$visibility() {
        if (nitro$visibility == null) {
            nitro$visibility = new Visibility();
        }
        return nitro$visibility;
    }
}

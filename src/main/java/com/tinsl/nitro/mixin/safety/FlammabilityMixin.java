package com.tinsl.nitro.mixin.safety;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;

/** Two mods making blocks flammable at the same moment can corrupt the table or lose an entry. */
@Mixin(FireBlock.class)
public abstract class FlammabilityMixin {
    @WrapMethod(method = "setFlammable")
    private void nitro$oneAtATime(Block block, int ignite, int burn, Operation<Void> original) {
        synchronized (FireBlock.class) {
            original.call(block, ignite, burn);
        }
    }
}

package com.tinsl.nitro.mixin.safety;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;

/** Mods register dispenser behaviour during setup, which runs on several threads, into a plain map. */
@Mixin(DispenserBlock.class)
public abstract class DispenserBehaviorsMixin {
    @WrapMethod(method = "registerBehavior")
    private static void nitro$oneAtATime(ItemLike item, DispenseItemBehavior behavior, Operation<Void> original) {
        synchronized (DispenserBlock.class) {
            original.call(item, behavior);
        }
    }

    @WrapMethod(method = "registerProjectileBehavior")
    private static void nitro$oneProjectileAtATime(ItemLike item, Operation<Void> original) {
        synchronized (DispenserBlock.class) {
            original.call(item);
        }
    }
}

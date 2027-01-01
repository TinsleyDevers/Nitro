package com.tinsl.nitro.mixin.chiselsandbits;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Registry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Collection;

/**
 * Chisels & Bits picks random blocks for the item it shows, and for each pick asks its library for all blocks,
 * which makes a new list of them every time. Registries only ever grow, so the same size means the same list.
 */
@Mixin(targets = "com.communi.suggestu.scena.forge.platform.registry.delegates.ForgeRegistryPlatformDelegate", remap = false)
public abstract class RegistryValuesMixin {
    @Shadow @Final private Registry<?> delegate;
    @Unique private volatile Collection<?> nitro$values;

    @WrapMethod(method = "getValues")
    private Collection<?> nitro$keepList(Operation<Collection<?>> original) {
        Collection<?> values = nitro$values;
        if (values == null || values.size() != delegate.size()) {
            values = original.call();
            nitro$values = values;
        }
        return values;
    }
}

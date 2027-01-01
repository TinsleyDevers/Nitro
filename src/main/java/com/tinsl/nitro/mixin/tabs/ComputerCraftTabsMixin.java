package com.tinsl.nitro.mixin.tabs;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.compat.TabRebuild;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * ComputerCraft fills every creative tab when a server starts, 19 seconds here, so that scripts can
 * ask which tabs an item is in. It also leaves the tabs marked as built for the server, which makes
 * Copycats+ build them all once more on the client. Now it happens when a script asks.
 */
@Mixin(targets = "dan200.computercraft.shared.CommonHooks", remap = false)
public abstract class ComputerCraftTabsMixin {
    @WrapOperation(method = "onServerStarted", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/CreativeModeTabs;tryRebuildTabContents(Lnet/minecraft/world/flag/FeatureFlagSet;ZLnet/minecraft/core/HolderLookup$Provider;)Z"))
    private static boolean nitro$whenAsked(FeatureFlagSet features, boolean permissions, HolderLookup.Provider registries, Operation<Boolean> original) {
        TabRebuild.postpone(features, permissions, registries);
        return false;
    }
}

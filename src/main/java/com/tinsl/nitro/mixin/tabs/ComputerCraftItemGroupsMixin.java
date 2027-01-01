package com.tinsl.nitro.mixin.tabs;

import com.tinsl.nitro.compat.TabRebuild;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

@Mixin(targets = "dan200.computercraft.shared.details.ItemDetails", remap = false)
public abstract class ComputerCraftItemGroupsMixin {
    @Inject(method = "getItemGroups", at = @At("HEAD"))
    private static void nitro$fillTabs(ItemStack stack, CallbackInfoReturnable<List<Map<String, Object>>> callback) {
        TabRebuild.finish();
    }
}

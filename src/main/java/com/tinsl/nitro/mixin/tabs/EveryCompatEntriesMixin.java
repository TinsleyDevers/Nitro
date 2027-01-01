package com.tinsl.nitro.mixin.tabs;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.tinsl.nitro.compat.TabFilling;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Predicate;

/**
 * Every set of blocks belongs to one tab, but all of them did their work for each of the pack's tabs
 * and had it thrown away at the end. In the right tab, each block searched the tab from the start for
 * the place behind the previous one.
 */
@Mixin(targets = "net.mehvahdjukaar.every_compat.api.AbstractSimpleEntrySet", remap = false)
public abstract class EveryCompatEntriesMixin {
    @Shadow
    public abstract Holder<CreativeModeTab> getTab();

    @Inject(method = "registerItemsToExistingTabs", at = @At("HEAD"), cancellable = true)
    private void nitro$onlyOwnTab(@Coerce Object module, @Coerce Object filling, CallbackInfo callback) {
        if (filling instanceof TabFilling tab) {
            Holder<CreativeModeTab> own = getTab();
            if (own != null && !own.is(tab.nitro$event().getTabKey())) {
                callback.cancel();
            }
        }
    }

    /** The second call puts every block behind the last one of its kind, so all of them share a target. */
    @WrapOperation(method = "registerItemsToExistingTabs", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/mehvahdjukaar/moonlight/api/platform/RegHelper$ItemToTabEvent;addAfter(Lnet/minecraft/resources/ResourceKey;Ljava/util/function/Predicate;[Lnet/minecraft/world/level/ItemLike;)V"))
    private void nitro$behindPrevious(@Coerce Object filling, ResourceKey<CreativeModeTab> key, Predicate<ItemStack> kind, ItemLike[] items,
                                      Operation<Void> original, @Share("previous") LocalRef<ItemStack> previous) {
        ItemStack stack = items.length == 1 ? items[0].asItem().getDefaultInstance() : ItemStack.EMPTY;
        ItemStack before = previous.get();
        if (stack.isEmpty() || before == null || !(filling instanceof TabFilling tab) || !nitro$insert(tab.nitro$event(), before, stack)) {
            original.call(filling, key, kind, items);
        }
        // Once it is in, a block of the same kind is the last of them. Others leave the last one where it is.
        if (!stack.isEmpty() && kind.test(stack)) {
            previous.set(stack);
        }
    }

    @Unique
    private static boolean nitro$insert(BuildCreativeModeTabContentsEvent event, ItemStack before, ItemStack stack) {
        if (!event.getSearchEntries().contains(before)) {
            return false;
        }
        event.insertAfter(before, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        return true;
    }
}

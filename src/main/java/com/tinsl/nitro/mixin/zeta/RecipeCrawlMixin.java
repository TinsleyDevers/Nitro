package com.tinsl.nitro.mixin.zeta;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.Util;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * On the first tick of a world Zeta goes through each item of each ingredient of every recipe and sorts the
 * recipes by what they use. Quark's magnets are all that needs this, so the server carries on meanwhile and the
 * mods that listen are told a moment later.
 */
@Mixin(targets = "org.violetmoon.zeta.util.handler.RecipeCrawlHandler", remap = false)
public abstract class RecipeCrawlMixin {
    @Unique private static final Map<Item, ItemStack> nitro$left = new ConcurrentHashMap<>();
    @Unique private static List<Runnable> nitro$recipes = new ArrayList<>();
    @Unique private static CompletableFuture<Void> nitro$sorting;
    @Unique private static volatile Runnable nitro$tell;

    @Shadow private static boolean needsCrawl;

    @Inject(method = "onTick", at = @At("HEAD"))
    private static void nitro$tellWhenSorted(CallbackInfo callback) {
        CompletableFuture<Void> sorting = nitro$sorting;
        if (sorting != null && (sorting.isDone() || needsCrawl)) { // the next round starts with empty lists
            nitro$sorting = null;
            sorting.join();
            Runnable tell = nitro$tell;
            if (tell != null) {
                tell.run();
            }
        }
    }

    @WrapOperation(method = "onTick", at = @At(value = "INVOKE",
        target = "Lorg/violetmoon/zeta/util/handler/RecipeCrawlHandler;digest(Lnet/minecraft/world/item/crafting/Recipe;Lnet/minecraft/core/RegistryAccess;)V"))
    private static void nitro$digestLater(Recipe<?> recipe, RegistryAccess registries, Operation<Void> original) {
        nitro$recipes.add(() -> original.call(recipe, registries));
    }

    @WrapOperation(method = "onTick", at = @At(value = "INVOKE",
        target = "Lorg/violetmoon/zeta/util/handler/RecipeCrawlHandler;fire(Lorg/violetmoon/zeta/event/bus/IZetaPlayEvent;)V"))
    private static void nitro$sort(@Coerce Object event, Operation<Void> original) {
        List<Runnable> recipes = nitro$recipes;
        nitro$recipes = new ArrayList<>();
        nitro$tell = () -> original.call(event);
        nitro$sorting = CompletableFuture.runAsync(() -> recipes.forEach(Runnable::run), Util.backgroundExecutor());
    }

    /**
     * Big tags bring the same few thousand items back again and again, and several mods listen to the question.
     * The answer is only looked at to see if it is empty.
     */
    @WrapOperation(method = "digest", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;getCraftingRemainingItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack nitro$askOnce(ItemStack stack, Operation<ItemStack> original) {
        if (!stack.isComponentsPatchEmpty()) {
            return original.call(stack);
        }
        ItemStack known = nitro$left.get(stack.getItem());
        if (known == null) {
            known = original.call(stack);
            if (known != null) {
                nitro$left.put(stack.getItem(), known);
            }
        }
        return known;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private static void nitro$forget(CallbackInfo ci) {
        nitro$tell = null; // the recipes are being loaded again
        nitro$left.clear();
    }
}

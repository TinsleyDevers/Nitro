package com.tinsl.nitro.mixin.composter;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.tinsl.nitro.recipes.Composting;
import com.tinsl.nitro.recipes.Keywords;
import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Composter Compatibilities goes through every recipe for each of its items to find the ones that make
 * it: 13,000 items here, 20 seconds of every world join. Sorting the recipes by result once gives each
 * item the same recipes in the same order.
 */
@Mixin(targets = "com.fdimo.compostercompat.CommonClass", remap = false)
public abstract class ComposterRecipesMixin {
    /** Only there while the cache is being filled, the answers depend on tags and on the mod's config. */
    @Unique private static volatile Map<String, Map<List<String>, Boolean>> nitro$meat;

    @Shadow
    public static ItemStack getRecipeResult(Recipe<?> recipe, RegistryAccess registries) {
        throw new AssertionError();
    }

    @Shadow
    public static void rebuildComposterMap() {
        throw new AssertionError();
    }

    @WrapOperation(method = "populateComposterCache", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipes()Ljava/util/Collection;"))
    private static Collection<RecipeHolder<?>> nitro$onlyRecipesFor(
        RecipeManager manager, Operation<Collection<RecipeHolder<?>>> original, RecipeManager recipes, RegistryAccess registries,
        @Local(ordinal = 0) Item item, @Share("byResult") LocalRef<Map<Item, List<RecipeHolder<?>>>> byResult) {
        Map<Item, List<RecipeHolder<?>>> sorted = byResult.get();
        if (sorted == null) {
            sorted = new HashMap<>();
            for (RecipeHolder<?> recipe : original.call(manager)) {
                ItemStack result = getRecipeResult(recipe.value(), registries);
                if (!result.isEmpty()) {
                    sorted.computeIfAbsent(result.getItem(), made -> new ArrayList<>(2)).add(recipe);
                }
            }
            byResult.set(sorted);
        }
        return sorted.getOrDefault(item, List.of());
    }

    @WrapMethod(method = "populateComposterCache")
    private static void nitro$besidesTheServer(RecipeManager recipes, RegistryAccess registries, Operation<Void> original) {
        Runnable fill = () -> {
            nitro$meat = new ConcurrentHashMap<>();
            try {
                original.call(recipes, registries);
                rebuildComposterMap(); // what the client is going to ask for
            } finally {
                nitro$meat = null;
            }
        };
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !Composting.start(server, fill)) {
            fill.run();
        }
    }

    @ModifyExpressionValue(method = {"populateComposterCache", "getCompostChance", "setCompostChance", "removeCompostChance"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/ComposterBlock;COMPOSTABLES:Lit/unimi/dsi/fastutil/objects/Object2FloatMap;"))
    private static Object2FloatMap<ItemLike> nitro$list(Object2FloatMap<ItemLike> original) {
        return Composting.list(original);
    }

    /** Also runs when the tags change and when the client gets them, which comes second. */
    @WrapMethod(method = "rebuildComposterMap")
    private static void nitro$inOrder(Operation<Void> original) {
        if (!Composting.isWorking()) {
            if (Composting.isDoneForClient()) {
                return;
            }
            Composting.finish();
        }
        original.call();
    }

    /**
     * Looks for whole words with a regular expression per word, some fifty on every item and each of its tags,
     * and the whole item list is gone through three times while a world opens.
     */
    @WrapMethod(method = "matchesAnyKeyword")
    private static boolean nitro$plainSearch(String name, List<String> tags, String[] words, Operation<Boolean> original) {
        return Keywords.any(name, tags, words);
    }

    /** Asked for the same few ingredients again and again. */
    @WrapMethod(method = "isMeatLike")
    private static boolean nitro$rememberMeat(String name, List<String> tags, Operation<Boolean> original) {
        Map<String, Map<List<String>, Boolean>> known = nitro$meat;
        return known == null ? original.call(name, tags)
            : known.computeIfAbsent(name, unused -> new ConcurrentHashMap<>()).computeIfAbsent(tags, unused -> original.call(name, tags));
    }
}

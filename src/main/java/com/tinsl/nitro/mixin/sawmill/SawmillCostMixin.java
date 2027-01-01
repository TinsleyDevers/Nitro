package com.tinsl.nitro.mixin.sawmill;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.recipes.Reachable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Universal Sawmill works out what everything costs in logs by following recipes backwards. It remembers
 * what it found, but not where it found nothing, so it walks the same dead ends again for every item, and
 * looks up the items of the same ingredients every time. Here only recipes that lead back to wood are
 * followed, and each ingredient is looked up once.
 */
@Mixin(targets = "net.mehvahdjukaar.sawmill.SawmillRecipeGenerator", remap = false)
public abstract class SawmillCostMixin {
    @Unique
    private static final ThreadLocal<Map<Ingredient, ItemStack[]>> nitro$items = new ThreadLocal<>();

    @Shadow
    private static ItemStack[] getIngItems(Ingredient ingredient) {
        throw new AssertionError();
    }

    @WrapMethod(method = "createIngredientList")
    private static Map<?, ?> nitro$rememberItems(Collection<?> recipes, boolean trim, Operation<Map<?, ?>> original) {
        nitro$items.set(new IdentityHashMap<>());
        try {
            return original.call(recipes, trim);
        } finally {
            nitro$items.remove();
        }
    }

    @WrapMethod(method = "getIngItems")
    private static ItemStack[] nitro$lookUpOnce(Ingredient ingredient, Operation<ItemStack[]> original) {
        Map<Ingredient, ItemStack[]> known = nitro$items.get();
        ItemStack[] items = known == null ? null : known.get(ingredient);
        if (items == null) {
            items = original.call(ingredient);
            if (known != null) {
                known.put(ingredient, items);
            }
        }
        return items;
    }

    @Inject(method = "removeUnNeded", at = @At("HEAD"), cancellable = true)
    private static void nitro$onlyFromWood(Map<Item, ?> costs, Set<Recipe<?>> recipes, Set<Item> craftable, CallbackInfo callback) {
        Reachable.keep(costs.keySet(), recipes, SawmillCostMixin::nitro$needs, recipe -> recipe.getResultItem(RegistryAccess.EMPTY).getItem());
        callback.cancel();
    }

    @Unique
    private static List<Collection<Item>> nitro$needs(Recipe<?> recipe) {
        List<Collection<Item>> needs = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (!ingredient.isEmpty()) {
                List<Item> choices = new ArrayList<>();
                for (ItemStack stack : getIngItems(ingredient)) {
                    choices.add(stack.getItem());
                }
                needs.add(choices);
            }
        }
        return needs;
    }
}

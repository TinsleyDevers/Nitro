package com.tinsl.nitro.recipes;

import net.minecraft.Util;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * An ingredient finds the items that fit it when it is first asked and keeps them. In single-player the first to
 * ask is the recipe book, for every recipe there is, on the last step before the world appears. Here it happens
 * while the server starts, when most cores have nothing to do.
 */
public final class IngredientItems {
    private static final int BATCH = 2048;

    private IngredientItems() {}

    public static void findAhead(RecipeManager recipes) {
        List<RecipeHolder<?>> all = new ArrayList<>(recipes.getRecipes());
        for (int from = 0; from < all.size(); from += BATCH) {
            List<RecipeHolder<?>> batch = all.subList(from, Math.min(from + BATCH, all.size()));
            CompletableFuture.runAsync(() -> batch.forEach(IngredientItems::find), Util.backgroundExecutor());
        }
    }

    private static void find(RecipeHolder<?> recipe) {
        try {
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                // Those of other mods may use lists that only one thread at a time can work with.
                if (!ingredient.isCustom()) {
                    ingredient.getItems();
                }
            }
        } catch (RuntimeException e) {
            // A broken recipe. Whoever needs it gets the same error where it can be handled.
        }
    }
}

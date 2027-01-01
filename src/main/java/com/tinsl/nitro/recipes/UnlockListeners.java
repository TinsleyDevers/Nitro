package com.tinsl.nitro.recipes;

import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.RecipeUnlockedTrigger;
import net.minecraft.resources.ResourceLocation;

/** One player's advancements that wait for a recipe, by that recipe. */
public final class UnlockListeners extends IndexedSet<ResourceLocation, CriterionTrigger.Listener<RecipeUnlockedTrigger.TriggerInstance>> {
    public UnlockListeners() {
        super(listener -> listener.trigger().recipe());
    }
}

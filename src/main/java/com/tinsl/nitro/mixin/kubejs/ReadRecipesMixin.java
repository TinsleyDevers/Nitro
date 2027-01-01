package com.tinsl.nitro.mixin.kubejs;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.recipes.KubeRecipes;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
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

@Mixin(targets = "dev.latvian.mods.kubejs.recipe.RecipesKubeEvent", remap = false)
public abstract class ReadRecipesMixin {
    @Shadow @Final public Map<ResourceLocation, Object> originalRecipes;
    @Unique private final List<KubeRecipes.Waiting> nitro$waiting = new ArrayList<>();

    @Shadow
    private void parseOriginalRecipe(JsonObject json, ResourceLocation id) {}

    @WrapOperation(method = "discoverRecipes", at = @At(value = "INVOKE",
        target = "Ldev/latvian/mods/kubejs/recipe/RecipesKubeEvent;parseOriginalRecipe(Lcom/google/gson/JsonObject;Lnet/minecraft/resources/ResourceLocation;)V"))
    private void nitro$later(@Coerce Object self, JsonObject json, ResourceLocation id, Operation<Void> original) {
        nitro$waiting.add(new KubeRecipes.Waiting(json, id));
    }

    @Inject(method = "discoverRecipes", at = @At(value = "INVOKE", target = "Ljava/util/Map;putAll(Ljava/util/Map;)V"))
    private void nitro$readAll(CallbackInfo callback) {
        for (KubeRecipes.Waiting recipe : KubeRecipes.read(this, nitro$waiting, originalRecipes)) {
            parseOriginalRecipe(recipe.json(), recipe.id());
        }
        nitro$waiting.clear();
    }
}

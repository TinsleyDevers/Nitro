package com.tinsl.nitro.mixin.create;

import com.tinsl.nitro.recipes.Keywords;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create looks for wood among all item ids each time the data packs are listed, which is twice for every
 * world you open. Its patterns backtrack a lot on ids that cannot match, 100,000 of them here.
 */
@Mixin(targets = "com.simibubi.create.foundation.data.RuntimeDataGenerator", remap = false)
public abstract class RuntimeRecipesMixin {
    @Inject(method = "cuttingRecipes", at = @At("HEAD"), cancellable = true)
    private static void nitro$onlyWood(ResourceLocation item, CallbackInfo ci) {
        if (!Keywords.maybeWood(item.getPath())) {
            ci.cancel();
        }
    }
}

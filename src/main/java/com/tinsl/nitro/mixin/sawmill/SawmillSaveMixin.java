package com.tinsl.nitro.mixin.sawmill;

import com.tinsl.nitro.recipes.SawmillFiles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Universal Sawmill works its recipes out in a second and then writes each one to its own file, 25,000
 * here, while the world waits five seconds for the disk. The recipes in use never come from those files:
 * they are only read when nothing changed since the last launch, and reading them takes longer than
 * working them out again, which is what happens when they are missing.
 */
@Mixin(targets = "net.mehvahdjukaar.sawmill.SawmillRecipeGenerator", remap = false)
public abstract class SawmillSaveMixin {
    @Inject(method = "saveRecipesToPack", at = @At("HEAD"), cancellable = true)
    private void nitro$keepInMemory(List<?> recipes, CallbackInfo ci) {
        if (!SawmillFiles.needed()) {
            ci.cancel();
        }
    }
}

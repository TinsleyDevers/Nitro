package com.tinsl.nitro.mixin.puzzles;

import com.tinsl.nitro.client.ModelUniverse;
import com.tinsl.nitro.client.PuzzlesModelView;
import net.minecraft.client.resources.model.ModelResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/**
 * Puzzles Lib rebuilds the set of every top-level model location (one per block state plus one
 * per item, 4.35 million entries on this pack) for each of its model-modification passes, and
 * there is one pass per mod that registered a callback. Building it once takes ~6.5 s on the
 * single model-loading thread.
 *
 * ModernFix computes the same block-state and item locations for its own model-bake helper right
 * before these passes run. When that set is available for the current reload, Puzzles gets a
 * filtered, non-materialised view of it ({@link PuzzlesModelView}) instead of a fresh copy.
 * Without ModernFix the set is computed by Puzzles' own code once and reused for all passes; both
 * callers only iterate it.
 */
@Mixin(targets = "fuzs.puzzleslib.neoforge.impl.client.event.NeoForgeClientEventInvokers", remap = false)
public abstract class PuzzlesTopLevelModelsMixin {
    @Inject(method = "getTopLevelModelLocations", at = @At("HEAD"), cancellable = true)
    private static void nitro$cachedTopLevel(CallbackInfoReturnable<Set<ModelResourceLocation>> cir) {
        Set<ModelResourceLocation> locations = ModelUniverse.puzzlesLocations();
        if (locations != null) {
            cir.setReturnValue(locations);
        }
    }

    @Inject(method = "getTopLevelModelLocations", at = @At("RETURN"), cancellable = true)
    private static void nitro$storeTopLevel(CallbackInfoReturnable<Set<ModelResourceLocation>> cir) {
        Set<ModelResourceLocation> computed = cir.getReturnValue();
        if (computed != null && !(computed instanceof PuzzlesModelView)) {
            cir.setReturnValue(ModelUniverse.rememberPuzzlesLocations(computed));
        }
    }
}

package com.tinsl.nitro.mixin.models;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.client.model.BakeMemo;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The overload without a sprite function is the one bakeModels() uses for top-level models. */
@Mixin(targets = "net.minecraft.client.resources.model.ModelBakery$ModelBakerImpl")
public abstract class ModelBakerMemoMixin {
    @Shadow(remap = false) @Final ModelBakery this$0;

    @WrapMethod(method = "bakeUncached(Lnet/minecraft/client/resources/model/UnbakedModel;Lnet/minecraft/client/resources/model/ModelState;)Lnet/minecraft/client/resources/model/BakedModel;")
    private BakedModel nitro$bakeOnce(UnbakedModel model, ModelState state, Operation<BakedModel> original) {
        BakeMemo memo = ((BakeMemo.Holder) this$0).nitro$bakes();
        if (memo == null || state != BlockModelRotation.X0_Y0 || !memo.covers(model)) {
            return original.call(model, state);
        }
        BakedModel baked = memo.find(model);
        if (baked == null) {
            baked = original.call(model, state);
            memo.keep(model, baked);
        }
        return baked;
    }
}

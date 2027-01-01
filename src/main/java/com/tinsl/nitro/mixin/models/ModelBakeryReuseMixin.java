package com.tinsl.nitro.mixin.models;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.client.model.BakeMemo;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Every state of a block is registered under its own name, but most of them share one unbaked model
 * object. Vanilla walks its dependencies and parents again for each name.
 */
@Mixin(ModelBakery.class)
public abstract class ModelBakeryReuseMixin implements BakeMemo.Holder {
    @Unique private Set<UnbakedModel> nitro$loaded;
    @Unique private BakeMemo nitro$bakes;

    @WrapOperation(
        method = "registerModelAndLoadDependencies",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/UnbakedModel;getDependencies()Ljava/util/Collection;")
    )
    private Collection<ResourceLocation> nitro$loadDependenciesOnce(UnbakedModel model, Operation<Collection<ResourceLocation>> original) {
        if (nitro$loaded == null) {
            nitro$loaded = Collections.newSetFromMap(new IdentityHashMap<>());
        }
        return nitro$loaded.add(model) ? original.call(model) : List.of();
    }

    @WrapOperation(
        method = "<init>",
        at = @At(value = "INVOKE", target = "Ljava/util/Collection;forEach(Ljava/util/function/Consumer;)V")
    )
    private void nitro$resolveParentsOnce(Collection<UnbakedModel> models, Consumer<UnbakedModel> resolve, Operation<Void> original) {
        Set<UnbakedModel> distinct = Collections.newSetFromMap(new IdentityHashMap<>());
        distinct.addAll(models);
        original.call(distinct, resolve);
        nitro$loaded = null;
    }

    @Inject(method = "bakeModels", at = @At("HEAD"))
    private void nitro$startMemo(CallbackInfo callback) {
        nitro$bakes = new BakeMemo();
    }

    @Inject(method = "bakeModels", at = @At("RETURN"))
    private void nitro$endMemo(CallbackInfo callback) {
        nitro$bakes.report();
        nitro$bakes = null;
    }

    @Override
    public BakeMemo nitro$bakes() {
        return nitro$bakes;
    }
}

package com.tinsl.nitro.mixin.modernfix;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.client.ModelUniverse;
import com.tinsl.nitro.client.NamespaceIndex;
import com.tinsl.nitro.client.ReloadGeneration;
import com.tinsl.nitro.compat.ModTargets;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Limits temporary model indexes to the reload that needs them. */
@Mixin(ModelManager.class)
public abstract class ModelManagerReloadMixin {
    @WrapMethod(method = "reload")
    private CompletableFuture<Void> nitro$scopeModelIndex(PreparableReloadListener.PreparationBarrier barrier,
                                                         ResourceManager manager, ProfilerFiller prepareProfiler,
                                                         ProfilerFiller applyProfiler, Executor prepare, Executor apply,
                                                         Operation<CompletableFuture<Void>> original) {
        long generation = ReloadGeneration.next();
        if (ModTargets.check("modernfix.modelCache", true).active()) {
            ModelUniverse.prepare(manager);
        }
        try {
            CompletableFuture<Void> reload = original.call(barrier, manager, prepareProfiler, applyProfiler, prepare, apply);
            return reload.whenComplete((value, failure) -> nitro$releaseModelIndexes(generation));
        } catch (RuntimeException | Error failure) {
            nitro$releaseModelIndexes(generation);
            throw failure;
        }
    }

    @Unique
    private static void nitro$releaseModelIndexes(long generation) {
        NamespaceIndex.release(generation);
        ModelUniverse.release(generation);
    }
}

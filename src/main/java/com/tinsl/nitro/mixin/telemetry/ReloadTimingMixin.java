package com.tinsl.nitro.mixin.telemetry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.diagnostics.NitroDiagnostics;
import com.tinsl.nitro.diagnostics.ReloadTimings;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import net.minecraft.util.Unit;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(SimpleReloadInstance.class)
abstract class ReloadTimingMixin {
    @Unique private static final ThreadLocal<ReloadTimings> NITRO_RELOAD_TIMINGS = new ThreadLocal<>();

    @WrapMethod(method = "create")
    private static ReloadInstance nitro$timeReload(ResourceManager manager, List<PreparableReloadListener> listeners,
                                                   Executor prepare, Executor apply, CompletableFuture<Unit> initial,
                                                   boolean vanillaProfiler, Operation<ReloadInstance> original) {
        if (!NitroDiagnostics.detailed()) {
            return original.call(manager, listeners, prepare, apply, initial, vanillaProfiler);
        }
        ReloadTimings.Kind kind = manager instanceof ReloadTimings.TypedResources typed
            ? typed.nitro$reloadKind() : ReloadTimings.Kind.UNKNOWN;
        ReloadTimings timings = new ReloadTimings(kind);
        ReloadTimings previous = NITRO_RELOAD_TIMINGS.get();
        NITRO_RELOAD_TIMINGS.set(timings);
        final ReloadInstance reload;
        try {
            // Loader integrations sort the original listeners and can identify them by concrete type.
            reload = original.call(manager, listeners, prepare, apply, initial, vanillaProfiler);
        } catch (RuntimeException | Error failure) {
            timings.publish(true);
            throw failure;
        } finally {
            if (previous == null) {
                NITRO_RELOAD_TIMINGS.remove();
            } else {
                NITRO_RELOAD_TIMINGS.set(previous);
            }
        }
        reload.done().whenComplete((value, failure) -> timings.publish(failure != null));
        return reload;
    }

    // Match the interface call so the hook works with both mapped and production lambda names.
    @WrapOperation(method = "*", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/server/packs/resources/PreparableReloadListener;reload(Lnet/minecraft/server/packs/resources/PreparableReloadListener$PreparationBarrier;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;Lnet/minecraft/util/profiling/ProfilerFiller;Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private static CompletableFuture<Void> nitro$timeListener(PreparableReloadListener listener,
            PreparableReloadListener.PreparationBarrier barrier, ResourceManager manager,
            ProfilerFiller prepareProfiler, ProfilerFiller applyProfiler, Executor prepare, Executor apply,
            Operation<CompletableFuture<Void>> original) {
        ReloadTimings timings = NITRO_RELOAD_TIMINGS.get();
        if (timings == null) {
            return original.call(listener, barrier, manager, prepareProfiler, applyProfiler, prepare, apply);
        }
        return timings.timeListener(listener, prepare, apply, (timedPrepare, timedApply) ->
            original.call(listener, barrier, manager, prepareProfiler, applyProfiler, timedPrepare, timedApply));
    }
}

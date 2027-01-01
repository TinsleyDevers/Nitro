package com.tinsl.nitro.mixin.shaders;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.shaders.WaitingPipeline;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Set;

/**
 * When a world opens, Iris throws away its shader programs and builds them again: it compares the dimension
 * with the last one by identity, and that is a new object every time. Programs that were built for this
 * dimension while the server was starting, and that nothing has been drawn with, are kept.
 */
@Mixin(targets = "net.irisshaders.iris.pipeline.PipelineManager", remap = false)
public abstract class KeepPipelineMixin implements WaitingPipeline {
    @Shadow @Final private Map<Object, Object> pipelinesPerDimension;
    @Unique private int nitro$before;
    @Unique private boolean nitro$waiting;

    @Override
    public boolean nitro$isWaiting() {
        return nitro$waiting;
    }

    @Inject(method = "preparePipeline", at = @At("HEAD"))
    private void nitro$count(CallbackInfoReturnable<?> callback) {
        nitro$before = pipelinesPerDimension.size();
    }

    @Inject(method = "preparePipeline", at = @At("RETURN"))
    private void nitro$prepared(CallbackInfoReturnable<?> callback) {
        boolean inWorld = Minecraft.getInstance().level != null;
        nitro$waiting = !inWorld && (nitro$waiting || pipelinesPerDimension.size() > nitro$before);
    }

    @Inject(method = "destroyPipeline", at = @At("HEAD"), cancellable = true)
    private void nitro$keep(CallbackInfo callback) {
        if (nitro$waiting && Minecraft.getInstance().level != null) {
            try {
                Object dimension = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentDimension").invoke(null);
                if (dimension != null && pipelinesPerDimension.keySet().equals(Set.of(dimension))) {
                    callback.cancel();
                }
            } catch (ReflectiveOperationException e) {
                Nitro.LOGGER.debug("Nitro: could not ask Iris for the dimension", e);
            }
        }
        nitro$waiting = false;
    }
}

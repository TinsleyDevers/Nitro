package com.tinsl.nitro.mixin.shaders;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tinsl.nitro.shaders.SharedShadows;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** The first thing Iris does in a frame is to clear the shadows, unless there are none. */
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
public abstract class KeepShadowsMixin {
    @Coerce
    @ModifyExpressionValue(method = "beginLevelRendering", at = @At(value = "FIELD", ordinal = 0, opcode = Opcodes.GETFIELD,
        target = "Lnet/irisshaders/iris/pipeline/IrisRenderingPipeline;shadowRenderTargets:Lnet/irisshaders/iris/shadows/ShadowRenderTargets;"))
    private Object nitro$keepShadows(@Coerce Object targets) {
        return SharedShadows.beginFrame(this) ? null : targets;
    }
}

package com.tinsl.nitro.mixin.shaders;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tinsl.nitro.shaders.SharedShadows;
import org.joml.Matrix4fc;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link SharedShadows}. */
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
public abstract class SharedShadowsMixin {
    @Inject(method = "renderShadows", at = @At("HEAD"), cancellable = true)
    private void nitro$reuse(CallbackInfo callback) {
        if (SharedShadows.reusing()) {
            callback.cancel();
        }
    }

    @Inject(method = "renderShadows", at = @At("TAIL"))
    private void nitro$drew(CallbackInfo callback) {
        SharedShadows.drew();
    }

    @ModifyExpressionValue(method = "createShadowModelView", at = @At(value = "INVOKE",
        target = "Lnet/irisshaders/iris/uniforms/CameraUniforms;getUnshiftedCameraPosition()Lorg/joml/Vector3d;"))
    private static Vector3d nitro$fromWhereItWasDrawn(Vector3d camera) {
        return SharedShadows.cameraPosition(camera);
    }

    @ModifyExpressionValue(method = "createShadowModelView", at = @At(value = "INVOKE",
        target = "Lnet/irisshaders/iris/shadows/ShadowRenderer;getShadowAngle()F"))
    private static float nitro$whenItWasDrawn(float angle) {
        return SharedShadows.sunAngle(angle);
    }

    @ModifyReturnValue(method = "createShadowModelView", at = @At("RETURN"))
    private static PoseStack nitro$followCamera(PoseStack shadowView) {
        SharedShadows.follow(shadowView);
        return shadowView;
    }

    @ModifyExpressionValue(method = "createShadowFrustum", at = @At(value = "INVOKE",
        target = "Lnet/irisshaders/iris/uniforms/CapturedRenderingState;getGbufferProjection()Lorg/joml/Matrix4fc;"))
    private Matrix4fc nitro$aBitMoreThanInView(Matrix4fc projection) {
        return SharedShadows.widen(projection);
    }
}

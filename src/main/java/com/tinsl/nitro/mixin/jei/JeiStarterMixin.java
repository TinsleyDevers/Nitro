package com.tinsl.nitro.mixin.jei;

import com.tinsl.nitro.jei.AsyncJeiStarter;
import com.tinsl.nitro.diagnostics.NitroDiagnostics;
import mezz.jei.library.startup.JeiStarter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = JeiStarter.class, remap = false)
public abstract class JeiStarterMixin {
    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void nitro$startAsync(CallbackInfo ci) {
        if (AsyncJeiStarter.isBypassed()) {
            return;
        }
        // Only cancel JEI's own start when Nitro has actually taken the job on. It declines when the
        // installed JEI is not shaped the way the re-implementation needs, and then JEI starts
        // normally, exactly as if Nitro were not installed.
        try {
            if (AsyncJeiStarter.start((JeiStarter) (Object) this)) {
                ci.cancel();
            }
        } catch (RuntimeException | Error failure) {
            NitroDiagnostics.jeiState(NitroDiagnostics.JeiState.FAILED);
            throw failure;
        }
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void nitro$onStop(CallbackInfo ci) {
        AsyncJeiStarter.onStop();
    }
}

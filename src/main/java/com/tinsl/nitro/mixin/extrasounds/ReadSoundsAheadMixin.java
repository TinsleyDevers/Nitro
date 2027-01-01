package com.tinsl.nitro.mixin.extrasounds;

import com.tinsl.nitro.compat.SoundsAhead;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.arbor.extrasoundsnext.platform.neoforge.SoundPackLoaderForge", remap = false)
public abstract class ReadSoundsAheadMixin {
    /** Called for every registry. ExtraSounds waits for a late one, the first is seconds before it. */
    @Inject(method = "onRegisterEvent", at = @At("HEAD"))
    private static void nitro$start(CallbackInfo callback) {
        SoundsAhead.start(SoundCachePath.nitro$cache());
    }
}

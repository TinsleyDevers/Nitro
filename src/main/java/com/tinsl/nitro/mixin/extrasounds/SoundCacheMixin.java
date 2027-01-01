package com.tinsl.nitro.mixin.extrasounds;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.compat.SoundsAhead;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "dev.arbor.extrasoundsnext.mapping.SoundPackLoader$CacheData", remap = false)
public abstract class SoundCacheMixin {
    @Shadow @Final private CharSequence json;

    @WrapMethod(method = "asJsonObject")
    private JsonObject nitro$alreadyRead(Operation<JsonObject> original) {
        JsonObject read = SoundsAhead.take(json);
        return read != null ? read : original.call();
    }
}

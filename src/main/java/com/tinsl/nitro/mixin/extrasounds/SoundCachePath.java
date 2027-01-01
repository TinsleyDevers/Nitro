package com.tinsl.nitro.mixin.extrasounds;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.nio.file.Path;

@Mixin(targets = "dev.arbor.extrasoundsnext.mapping.SoundPackLoader", remap = false)
public interface SoundCachePath {
    @Accessor("CACHE_PATH_FILE")
    static Path nitro$cache() {
        throw new AssertionError();
    }
}

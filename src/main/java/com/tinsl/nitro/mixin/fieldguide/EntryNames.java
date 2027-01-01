package com.tinsl.nitro.mixin.fieldguide;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "com.evandev.fieldguide.entry.EntryResolver", remap = false)
public interface EntryNames {
    @Invoker("getEntryId")
    static ResourceLocation getEntryId(Object entry, boolean prefixed) {
        throw new AssertionError();
    }

    @Invoker("getRawId")
    static ResourceLocation getRawId(ResourceLocation id) {
        throw new AssertionError();
    }
}

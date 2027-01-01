package com.tinsl.nitro.mixin.fieldguide;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.evandev.fieldguide.api.GuideEntry", remap = false)
public interface GuideEntryAccess {
    @Accessor("id")
    ResourceLocation nitro$id();

    @Accessor("displayId")
    ResourceLocation nitro$displayId();
}

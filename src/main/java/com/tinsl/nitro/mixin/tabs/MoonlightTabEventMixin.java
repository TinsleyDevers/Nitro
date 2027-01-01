package com.tinsl.nitro.mixin.tabs;

import com.tinsl.nitro.compat.TabFilling;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.mehvahdjukaar.moonlight.api.platform.platform.RegHelperImpl$ItemToTabEventImpl", remap = false)
public abstract class MoonlightTabEventMixin implements TabFilling {
    @Shadow @Final private BuildCreativeModeTabContentsEvent event;

    @Override
    public BuildCreativeModeTabContentsEvent nitro$event() {
        return event;
    }
}

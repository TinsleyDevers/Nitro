package com.tinsl.nitro.compat;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/** Implemented by Every Compat's modules, whose own method of this name does the work. */
public interface TabOwner {
    ResourceKey<CreativeModeTab> getDedicatedTab();
}

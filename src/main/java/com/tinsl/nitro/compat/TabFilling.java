package com.tinsl.nitro.compat;

import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** Implemented by Moonlight's wrapper around the event, which hides which tab is being filled. */
public interface TabFilling {
    BuildCreativeModeTabContentsEvent nitro$event();
}

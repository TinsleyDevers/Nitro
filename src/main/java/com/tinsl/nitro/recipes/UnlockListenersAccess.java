package com.tinsl.nitro.recipes;

import net.minecraft.server.PlayerAdvancements;
import org.jetbrains.annotations.Nullable;

public interface UnlockListenersAccess {
    @Nullable
    UnlockListeners nitro$listeners(PlayerAdvancements player);
}

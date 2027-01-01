package com.tinsl.nitro.mixin.tabs;

import com.tinsl.nitro.compat.TabOwner;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net.mehvahdjukaar.every_compat.api.CompatModule", remap = false)
public abstract class EveryCompatModuleMixin implements TabOwner {}

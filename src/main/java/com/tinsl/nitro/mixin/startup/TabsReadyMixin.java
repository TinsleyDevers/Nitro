package com.tinsl.nitro.mixin.startup;

import com.tinsl.nitro.client.WorldWarmup;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeTabs.class)
public abstract class TabsReadyMixin {
    @Inject(method = "tryRebuildTabContents", at = @At("HEAD"))
    private static void nitro$oneAtATime(CallbackInfoReturnable<Boolean> callback) {
        WorldWarmup.finishTabs();
    }
}

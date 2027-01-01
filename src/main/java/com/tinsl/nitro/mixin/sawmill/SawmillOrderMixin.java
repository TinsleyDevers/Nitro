package com.tinsl.nitro.mixin.sawmill;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * To tell a joining player how the sawmill sorts its recipes, every creative tab is built on the server.
 * In your own world the client reads the very same list, and it sorts when a sawmill is opened.
 */
@Mixin(targets = "net.mehvahdjukaar.sawmill.RecipeSorter", remap = false)
public abstract class SawmillOrderMixin {
    @Inject(method = "sendOrderToClient", at = @At("HEAD"), cancellable = true)
    private static void nitro$notToYourself(ServerPlayer player, CallbackInfo ci) {
        if (player != null && !player.server.isDedicatedServer() && player.server.isSingleplayerOwner(player.getGameProfile())) {
            ci.cancel();
        }
    }
}

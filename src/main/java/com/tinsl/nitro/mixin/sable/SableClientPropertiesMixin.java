package com.tinsl.nitro.mixin.sable;

import com.tinsl.nitro.compat.SableProperties;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In single-player the server has just set these properties, on the same block states. After /reload it has
 * not: Sable's server leaves that to this packet.
 */
@Mixin(targets = "dev.ryanhcode.sable.network.packets.tcp.ClientboundPhysicsPropertyPacket", remap = false)
public abstract class SableClientPropertiesMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void nitro$alreadySet(CallbackInfo callback) {
        if (SableProperties.current && Minecraft.getInstance().hasSingleplayerServer()) {
            callback.cancel();
        }
    }
}

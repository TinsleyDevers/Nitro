package com.tinsl.nitro.mixin.network;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.local.LocalChannel;
import net.minecraft.network.protocol.Packet;
import net.neoforged.neoforge.network.filters.GenericPacketSplitter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * NeoForge writes every packet out once to see how large it is, cuts up those that are too large for a real
 * connection, and has the main thread put them together again. In single-player a packet never leaves the
 * game and may be any size, so it goes straight through and is read on the network thread like the others.
 */
@Mixin(value = GenericPacketSplitter.class, remap = false)
public abstract class LocalPacketsMixin {
    @Inject(method = "encode(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;Ljava/util/List;)V",
        at = @At("HEAD"), cancellable = true)
    private void nitro$inOnePiece(ChannelHandlerContext context, Packet<?> packet, List<Object> out, CallbackInfo callback) {
        if (context.channel() instanceof LocalChannel) {
            out.add(packet);
            callback.cancel();
        }
    }
}

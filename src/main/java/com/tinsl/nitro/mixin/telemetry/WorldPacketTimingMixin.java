package com.tinsl.nitro.mixin.telemetry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.client.StartupTelemetry;
import com.tinsl.nitro.diagnostics.NitroDiagnostics.WorldPhase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
abstract class WorldPacketTimingMixin {
    @WrapMethod(method = "handleUpdateRecipes")
    private void nitro$timeRecipeSync(ClientboundUpdateRecipesPacket packet, Operation<Void> original) {
        if (!Minecraft.getInstance().isSameThread()) {
            original.call(packet);
            return;
        }
        long start = System.nanoTime();
        original.call(packet);
        StartupTelemetry.recordWorldPhase(WorldPhase.RECIPE_SYNC, System.nanoTime() - start);
    }

    @WrapOperation(method = "handleLogin", at = @At(value = "INVOKE", target =
        "Lnet/neoforged/neoforge/client/ClientHooks;firePlayerLogin(Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/network/Connection;)V",
        remap = false))
    private void nitro$timeLogin(MultiPlayerGameMode mode, LocalPlayer player, Connection connection, Operation<Void> original) {
        long start = System.nanoTime();
        original.call(mode, player, connection);
        StartupTelemetry.recordWorldPhase(WorldPhase.LOGIN_CALLBACKS, System.nanoTime() - start);
    }
}

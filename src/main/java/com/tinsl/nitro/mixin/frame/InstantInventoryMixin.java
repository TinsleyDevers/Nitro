package com.tinsl.nitro.mixin.frame;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.tutorial.Tutorial;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opens the inventory on the next frame. Keys are otherwise only read once per tick, up to 50 ms later. */
@Mixin(Minecraft.class)
public abstract class InstantInventoryMixin {
    @Shadow @Final public Options options;
    @Shadow @Nullable public LocalPlayer player;
    @Shadow @Nullable public MultiPlayerGameMode gameMode;
    @Shadow @Nullable public Screen screen;
    @Shadow @Nullable private Overlay overlay;
    @Shadow @Final private Tutorial tutorial;

    @Shadow public abstract void setScreen(@Nullable Screen screen);

    @Inject(method = "runTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/MouseHandler;handleAccumulatedMovement()V", shift = At.Shift.AFTER))
    private void nitro$openInventory(boolean renderLevel, CallbackInfo callback) {
        if (!renderLevel || player == null || gameMode == null || screen != null || overlay != null || !options.keyInventory.consumeClick()) {
            return;
        }
        if (gameMode.isServerControlledInventory()) {
            player.sendOpenInventory();
        } else {
            tutorial.onOpenInventory();
            setScreen(new InventoryScreen(player));
        }
    }
}

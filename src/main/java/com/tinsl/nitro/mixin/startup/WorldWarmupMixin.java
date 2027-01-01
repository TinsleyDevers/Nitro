package com.tinsl.nitro.mixin.startup;

import com.tinsl.nitro.client.WorldWarmup;
import net.minecraft.client.Minecraft;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class WorldWarmupMixin {
    @Inject(method = "doWorldLoad", at = @At("HEAD"))
    private void nitro$begin(LevelStorageSource.LevelStorageAccess storage, PackRepository packs, WorldStem world, boolean newWorld, CallbackInfo callback) {
        WorldWarmup.begin();
    }

    @Inject(method = "doWorldLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/LevelLoadingScreen;tick()V"))
    private void nitro$whileWaiting(LevelStorageSource.LevelStorageAccess storage, PackRepository packs, WorldStem world, boolean newWorld, CallbackInfo callback) {
        WorldWarmup.whileWaiting(world);
    }
}

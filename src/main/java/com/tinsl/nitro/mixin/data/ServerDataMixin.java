package com.tinsl.nitro.mixin.data;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.data.DataAhead;
import net.minecraft.commands.Commands;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(ReloadableServerResources.class)
public abstract class ServerDataMixin {
    /** Also where /reload comes in. */
    @WrapMethod(method = "loadResources")
    private static CompletableFuture<ReloadableServerResources> nitro$readAhead(ResourceManager packs, LayeredRegistryAccess<RegistryLayer> registries,
                                                                                FeatureFlagSet features, Commands.CommandSelection side, int permissions,
                                                                                Executor background, Executor game,
                                                                                Operation<CompletableFuture<ReloadableServerResources>> original) {
        DataAhead.start(packs);
        CompletableFuture<ReloadableServerResources> loaded = original.call(packs, registries, features, side, permissions, background, game);
        loaded.whenComplete((resources, failure) -> DataAhead.done(packs));
        return loaded;
    }
}

package com.tinsl.nitro.mixin.registry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.Util;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A world's biomes, structures and so on load one kind after another, and for each kind the game first looks
 * through all packs. Those searches have nothing to do with one another.
 */
@Mixin(RegistryDataLoader.class)
public abstract class ListTogetherMixin {
    @Unique private static final ThreadLocal<Map<String, CompletableFuture<Map<ResourceLocation, Resource>>>> nitro$files = new ThreadLocal<>();

    @WrapMethod(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)Lnet/minecraft/core/RegistryAccess$Frozen;")
    private static RegistryAccess.Frozen nitro$listTogether(ResourceManager packs, RegistryAccess known, List<RegistryDataLoader.RegistryData<?>> kinds,
                                                            Operation<RegistryAccess.Frozen> original) {
        Map<String, CompletableFuture<Map<ResourceLocation, Resource>>> files = new HashMap<>();
        for (RegistryDataLoader.RegistryData<?> kind : kinds) {
            files.computeIfAbsent(Registries.elementsDirPath(kind.key()), folder ->
                CompletableFuture.supplyAsync(() -> FileToIdConverter.json(folder).listMatchingResources(packs), Util.backgroundExecutor()));
        }
        nitro$files.set(files);
        try {
            return original.call(packs, known, kinds);
        } finally {
            nitro$files.remove();
        }
    }

    @WrapOperation(method = "loadContentsFromManager", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/resources/FileToIdConverter;listMatchingResources(Lnet/minecraft/server/packs/resources/ResourceManager;)Ljava/util/Map;"))
    private static Map<ResourceLocation, Resource> nitro$listed(FileToIdConverter folder, ResourceManager packs, Operation<Map<ResourceLocation, Resource>> original,
                                                                @Local(argsOnly = true) WritableRegistry<?> registry) {
        var files = nitro$files.get();
        var listed = files == null ? null : files.remove(Registries.elementsDirPath(registry.key()));
        return listed == null ? original.call(folder, packs) : listed.join();
    }
}

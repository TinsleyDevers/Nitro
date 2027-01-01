package com.tinsl.nitro.client;

import com.tinsl.nitro.Nitro;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.Util;
import net.minecraft.client.resources.model.ModelResourceLocation;

import java.util.Map;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * The set of every top-level model location of the current resource reload, as computed by
 * ModernFix's model-bake helper (block state variants of every block, "inventory" of every item and
 * item model file, plus every explicitly registered model). Shared so that the second ModernFix
 * helper of the same reload and Puzzles Lib's model passes do not compute it again.
 */
public final class ModelUniverse {
    private static final Object LOCK = new Object();
    private static long generation = -1;
    private static Set<ModelResourceLocation> locations;
    private static Set<String> namespaces;
    private static long puzzlesGeneration = -1;
    private static Set<ModelResourceLocation> puzzlesLocations;

    private static CompletableFuture<ModelLocations> prepared;
    private static ResourceManager itemModelsFrom;
    private static CompletableFuture<Map<ResourceLocation, Resource>> itemModels;

    private ModelUniverse() {}

    /** Starts on the list while the reload is still busy with other things. */
    public static void prepare(ResourceManager resources) {
        CompletableFuture<ModelLocations> work = CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            ModelLocations models = ModelLocations.ofRegistries();
            Nitro.LOGGER.info("Nitro: listed the {} models of all blocks and items in {} ms", models.size(),
                (System.nanoTime() - start) / 1_000_000L);
            return models;
        }, Util.backgroundExecutor());
        CompletableFuture<Map<ResourceLocation, Resource>> items = CompletableFuture.supplyAsync(
            () -> FileToIdConverter.json("models/item").listMatchingResources(resources), Util.backgroundExecutor());
        synchronized (LOCK) {
            prepared = work;
            itemModelsFrom = resources;
            itemModels = items;
        }
    }

    /** @return the files below models/item, null if they have not been looked up in these resources */
    public static Map<ResourceLocation, Resource> takeItemModels(ResourceManager resources) {
        CompletableFuture<Map<ResourceLocation, Resource>> work;
        synchronized (LOCK) {
            work = itemModelsFrom == resources ? itemModels : null;
            itemModels = null;
            itemModelsFrom = null;
        }
        return work == null ? null : work.exceptionally(failure -> null).join();
    }

    /** @return the list for the current reload to add to and publish, null if it could not be made */
    public static ModelLocations takePrepared() {
        CompletableFuture<ModelLocations> work;
        synchronized (LOCK) {
            work = prepared;
            prepared = null;
        }
        if (work == null) {
            return null;
        }
        try {
            return work.join();
        } catch (CompletionException e) {
            Nitro.LOGGER.warn("Nitro: could not list the models ahead of time, ModernFix does it", e.getCause());
            return null;
        }
    }

    public static void publish(Set<ModelResourceLocation> locs, Set<String> ns) {
        synchronized (LOCK) {
            generation = ReloadGeneration.current();
            locations = locs;
            namespaces = ns;
        }
    }

    /** @return the universe computed during the current reload, or null if none yet. */
    public static Set<ModelResourceLocation> currentLocations() {
        synchronized (LOCK) {
            return generation == ReloadGeneration.current() ? locations : null;
        }
    }

    public static Set<String> currentNamespaces() {
        synchronized (LOCK) {
            return generation == ReloadGeneration.current() ? namespaces : null;
        }
    }

    public static Set<ModelResourceLocation> puzzlesLocations() {
        synchronized (LOCK) {
            long current = ReloadGeneration.current();
            if (puzzlesGeneration == current) {
                return puzzlesLocations;
            }
            if (generation != current || locations == null) {
                return null;
            }
            puzzlesGeneration = current;
            puzzlesLocations = new PuzzlesModelView(locations);
            Nitro.LOGGER.info("Nitro: Puzzles Lib model passes iterate ModernFix's model universe ({} entries) instead of rebuilding it",
                locations.size());
            return puzzlesLocations;
        }
    }

    public static Set<ModelResourceLocation> rememberPuzzlesLocations(Set<ModelResourceLocation> computed) {
        synchronized (LOCK) {
            long current = ReloadGeneration.current();
            if (puzzlesGeneration != current) {
                puzzlesGeneration = current;
                puzzlesLocations = Collections.unmodifiableSet(computed);
                Nitro.LOGGER.info("Nitro: cached {} top-level model locations for Puzzles Lib model passes", computed.size());
            }
            return puzzlesLocations;
        }
    }

    public static void release(long completedGeneration) {
        synchronized (LOCK) {
            if (generation == completedGeneration) {
                generation = -1;
                locations = null;
                namespaces = null;
            }
            if (puzzlesGeneration == completedGeneration) {
                puzzlesGeneration = -1;
                puzzlesLocations = null;
                PuzzlesModelView.release();
            }
        }
    }
}

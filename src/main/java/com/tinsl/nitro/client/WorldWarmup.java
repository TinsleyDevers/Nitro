package com.tinsl.nitro.client;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.compat.ModTargets;
import com.tinsl.nitro.shaders.WaitingPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.WorldStem;
import net.minecraft.world.item.CreativeModeTab;

import java.util.Optional;
import java.util.Set;

/**
 * Opening a world leaves the client waiting several seconds for its server, and then keeps the player waiting
 * for things only the client does. This does those in the meantime: the shader pack's programs, and a first
 * round of filling the creative tabs, during which many mods work out things they keep.
 */
public final class WorldWarmup {
    private static final Set<String> VANILLA_DIMENSIONS = Set.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

    private static int frames;
    private static volatile Thread tabs;
    private static volatile boolean enough;

    private WorldWarmup() {}

    public static void begin() {
        frames = 0;
    }

    /** Called for every frame of the loading screen until the server is ready. */
    public static void whileWaiting(WorldStem world) {
        frames++;
        if (frames == 1) {
            fillTabs(world);
        } else if (frames == 3) { // the loading screen is up
            prepareShaders(world);
        }
    }

    private static void fillTabs(WorldStem world) {
        finishTabs();
        CreativeModeTab.ItemDisplayParameters parameters = new CreativeModeTab.ItemDisplayParameters(world.worldData().enabledFeatures(),
            Minecraft.getInstance().options.operatorItemsTab().get(), world.registries().compositeAccess());
        enough = false;
        Thread thread = new Thread(() -> {
            long start = System.nanoTime();
            int filled = 0;
            for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
                if (enough) {
                    break;
                }
                if (tab.getType() == CreativeModeTab.Type.CATEGORY) {
                    try {
                        tab.buildContents(parameters);
                        filled++;
                    } catch (RuntimeException | LinkageError e) {
                        Nitro.LOGGER.debug("Nitro: a creative tab could not be filled ahead of time", e);
                    }
                }
            }
            Nitro.LOGGER.info("Nitro: filled {} creative tabs ahead of time in {} ms", filled, (System.nanoTime() - start) / 1_000_000L);
            tabs = null;
        }, "Nitro creative tabs");
        thread.setDaemon(true);
        tabs = thread;
        thread.start();
    }

    /** Has to be called before anything fills the tabs for real. */
    public static void finishTabs() {
        Thread thread = tabs;
        if (thread == null || thread == Thread.currentThread()) {
            return;
        }
        enough = true;
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void prepareShaders(WorldStem world) {
        if (!ModTargets.check("iris.pipeline", true).active()) {
            return;
        }
        CompoundTag player = world.worldData().getLoadedPlayerTag();
        String dimension = player == null || !player.contains("Dimension") ? "minecraft:overworld" : player.getString("Dimension");
        if (!VANILLA_DIMENSIONS.contains(dimension)) {
            return; // the shader pack decides which of its worlds a modded one looks like, once there is a level
        }
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            if (((Optional<?>) iris.getMethod("getCurrentPack").invoke(null)).isEmpty()) {
                return;
            }
            Class<?> idType = Class.forName("net.irisshaders.iris.shaderpack.materialmap.NamespacedId");
            Object id = idType.getConstructor(String.class).newInstance(dimension);
            Object pipelines = iris.getMethod("getPipelineManager").invoke(null);
            long start = System.nanoTime();
            if (!(pipelines instanceof WaitingPipeline ready)) {
                return;
            }
            if (!ready.nitro$isWaiting()) { // left over from the last world, Iris would replace it as well
                pipelines.getClass().getMethod("destroyPipeline").invoke(pipelines);
            }
            iris.getField("lastDimension").set(null, id);
            pipelines.getClass().getMethod("preparePipeline", idType).invoke(pipelines, id);
            Nitro.LOGGER.info("Nitro: prepared the shader pack for {} in {} ms", dimension, (System.nanoTime() - start) / 1_000_000L);
        } catch (ReflectiveOperationException | LinkageError e) {
            Nitro.LOGGER.warn("Nitro: could not prepare the shader pack ahead of time, Iris does it when the world opens", e);
        }
    }
}

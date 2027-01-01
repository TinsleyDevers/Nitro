package com.tinsl.nitro.recipes;

import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.ComposterBlock;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.lang.ref.WeakReference;
import java.util.concurrent.CompletableFuture;

/**
 * Lets Composter Compatibilities work out what can be composted while the world opens. It works on a copy of
 * the game's list, and the server gets what changed once that is done.
 */
public final class Composting {
    private static final ThreadLocal<Object2FloatMap<ItemLike>> COPY = new ThreadLocal<>();
    private static Work work;
    /** In single-player the client shares the list, and would fill it once more with the same. */
    private static WeakReference<MinecraftServer> shared = new WeakReference<>(null);

    private record Work(Object2FloatOpenHashMap<ItemLike> before, CompletableFuture<Object2FloatMap<ItemLike>> after) {}

    private Composting() {}

    /** @return false when the game's list is not the usual kind, which has to be worked on in place */
    public static synchronized boolean start(MinecraftServer server, Runnable fill) {
        finish();
        if (ComposterBlock.COMPOSTABLES.getClass() != Object2FloatOpenHashMap.class) {
            return false;
        }
        Object2FloatOpenHashMap<ItemLike> before;
        synchronized (ComposterBlock.COMPOSTABLES) {
            before = ((Object2FloatOpenHashMap<ItemLike>) ComposterBlock.COMPOSTABLES).clone();
        }
        Object2FloatOpenHashMap<ItemLike> copy = before.clone(); // also keeps the order
        CompletableFuture<Object2FloatMap<ItemLike>> after = CompletableFuture.supplyAsync(() -> {
            COPY.set(copy);
            try {
                fill.run();
                return copy;
            } finally {
                COPY.remove();
            }
        }, Util.backgroundExecutor());
        work = new Work(before, after);
        shared = new WeakReference<>(server.isSingleplayer() ? server : null);
        after.whenComplete((result, error) -> server.execute(Composting::finish));
        return true;
    }

    /** The list this thread is to work on. */
    public static Object2FloatMap<ItemLike> list(Object2FloatMap<ItemLike> original) {
        Object2FloatMap<ItemLike> copy = COPY.get();
        return copy == null ? original : copy;
    }

    public static boolean isWorking() {
        return COPY.get() != null;
    }

    /** @return true, once per world, when the client gets the tags its own server has worked with already */
    public static synchronized boolean isDoneForClient() {
        MinecraftServer server = shared.get();
        shared.clear();
        return server != null && server == ServerLifecycleHooks.getCurrentServer() && !server.isSameThread();
    }

    /** Waits for the list if it is still being worked on. */
    public static synchronized void finish() {
        Work finished = work;
        if (finished == null) {
            return;
        }
        work = null;
        Object2FloatMap<ItemLike> after = finished.after.join();
        synchronized (ComposterBlock.COMPOSTABLES) {
            putChanges(finished.before, after, ComposterBlock.COMPOSTABLES);
        }
    }

    static <T> void putChanges(Object2FloatMap<T> before, Object2FloatMap<T> after, Object2FloatMap<T> list) {
        for (Object2FloatMap.Entry<T> entry : after.object2FloatEntrySet()) {
            if (!before.containsKey(entry.getKey()) || before.getFloat(entry.getKey()) != entry.getFloatValue()) {
                list.put(entry.getKey(), entry.getFloatValue());
            }
        }
        for (T item : before.keySet()) {
            if (!after.containsKey(item)) {
                list.removeFloat(item);
            }
        }
    }
}

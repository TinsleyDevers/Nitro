package com.tinsl.nitro.resources;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * How Moonlight's generated packs are spread over the processor.
 *
 * Every Compat hands out its work in one large part per core. The parts are far from equal, so most cores
 * were done in a second and then waited three more for the one that got all the big mods. Single tasks from
 * a queue keep all of them busy to the end. The other generated packs no longer wait for Every Compat's.
 */
public final class GenerationPool {
    private static final String LARGEST = "[everycomp:";
    private static volatile boolean queued;

    private static CompletableFuture<Void> largest = CompletableFuture.completedFuture(null);
    private static CompletableFuture<Void> others = CompletableFuture.completedFuture(null);

    private GenerationPool() {}

    public static ExecutorService create() {
        AtomicInteger number = new AtomicInteger(1);
        int threads = Math.max(2, Runtime.getRuntime().availableProcessors());
        ThreadPoolExecutor pool = new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
            Thread thread = new Thread(task, "Pack generation " + number.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
        pool.allowCoreThreadTimeOut(true);
        queued = true;
        return pool;
    }

    /** One task at a time, unless each of them would get a thread of its own. */
    public static int batch(int original) {
        return queued ? 1 : original;
    }

    /** Called one pack after the other from a single thread, as is {@link #await()}. */
    public static void start(String pack, Runnable generate) {
        if (pack.contains(LARGEST)) {
            largest = largest.thenRunAsync(generate, GenerationPool::thread);
        } else {
            others = others.thenRunAsync(generate, GenerationPool::thread);
        }
    }

    public static void await() {
        try {
            CompletableFuture.allOf(largest, others).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw e;
        } finally {
            largest = CompletableFuture.completedFuture(null);
            others = CompletableFuture.completedFuture(null);
        }
    }

    private static void thread(Runnable generate) {
        Thread thread = new Thread(generate, "Pack generation");
        thread.setDaemon(true);
        thread.start();
    }
}

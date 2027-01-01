package com.tinsl.nitro.launch;

import nitro.agent.boot.NitroHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Reads the classes Mixin is about to look at on several threads.
 *
 * Mixin goes through all mixins of all mods before the game starts, and reads and parses thousands of
 * classes for it on one thread. They are the same ones every time, so the names of the last launch are kept.
 * Mixin still asks for each class in its own order, and reads what is not on the list itself.
 */
final class MixinClassPreload implements NitroHooks.ClassNodes {
    private static final Logger LOGGER = LogManager.getLogger("Nitro");
    /** Parsed classes are large. This many may wait for Mixin at once. */
    private static final int AHEAD = 2000;
    /** One class takes a few milliseconds. Waiting for longer than this means something is wrong. */
    private static final int WAIT = 2000;

    private final Path file;
    private final Method read;
    private final Map<String, FutureTask<Object>> reading = new ConcurrentHashMap<>();
    private final Queue<String> used = new ConcurrentLinkedQueue<>();
    private final Semaphore room = new Semaphore(AHEAD);
    private final AtomicInteger taken = new AtomicInteger();
    private List<String> known = List.of();
    private volatile boolean ended;

    MixinClassPreload(Path gameDir, Class<?> plugin) throws ReflectiveOperationException {
        file = gameDir.resolve(".nitro").resolve("mixin-classes.gz");
        read = plugin.getMethod("getClassNode", String.class, boolean.class, int.class);
    }

    /** One of ours. What it asks Mixin for has to be read, not looked up. */
    private static final class Reader extends Thread {
        Reader(Runnable task, int number) {
            super(task, "Nitro mixin reader " + number);
            setDaemon(true);
        }
    }

    @Override
    public void begin(Object plugin) {
        known = load();
        if (known.isEmpty()) {
            return;
        }
        List<FutureTask<Object>> tasks = new ArrayList<>(known.size());
        for (String entry : known) {
            int space = entry.indexOf(' ');
            int flags = Integer.parseInt(entry.substring(0, space));
            String name = entry.substring(space + 1);
            Callable<Object> parse = () -> read.invoke(plugin, name, true, flags);
            FutureTask<Object> task = new FutureTask<>(parse);
            reading.put(entry, task);
            tasks.add(task);
        }
        AtomicInteger next = new AtomicInteger();
        int threads = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 8);
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        for (int i = 1; i <= threads; i++) {
            Reader reader = new Reader(() -> {
                try {
                    for (int at; !ended && (at = next.getAndIncrement()) < tasks.size(); ) {
                        room.acquire();
                        tasks.get(at).run();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, i);
            reader.setContextClassLoader(context);
            reader.start();
        }
    }

    @Override
    public boolean readsAhead() {
        return Thread.currentThread() instanceof Reader;
    }

    @Override
    public Object take(Object plugin, String name, int flags) {
        if (readsAhead()) {
            return null;
        }
        String entry = flags + " " + name;
        used.add(entry);
        FutureTask<Object> task = reading.remove(entry);
        if (task == null) {
            return null;
        }
        room.release();
        // Nobody has started on it: do it here instead of waiting for a turn.
        task.run();
        try {
            Object node = task.get(WAIT, TimeUnit.MILLISECONDS);
            taken.incrementAndGet();
            return node;
        } catch (TimeoutException e) {
            if (!ended) {
                ended = true;
                LOGGER.warn("Nitro: reading {} ahead of time is stuck, Mixin reads the rest itself", name);
                reading.clear();
            }
            return null;
        } catch (ExecutionException e) {
            return null; // Mixin runs into the same problem and knows what to do with it
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    @Override
    public void end() {
        ended = true;
        int left = reading.size();
        reading.clear();
        room.release(AHEAD);
        Set<String> entries = new LinkedHashSet<>(used);
        used.clear();
        LOGGER.info("Nitro: Mixin looked at {} classes, {} of them were read ahead of time ({} were not needed)",
            entries.size(), taken.get(), left);
        if (!entries.isEmpty() && !entries.equals(new HashSet<>(known))) {
            Thread writer = new Thread(() -> save(entries), "Nitro mixin class list");
            writer.setDaemon(true);
            writer.start();
        }
    }

    private List<String> load() {
        if (!Files.isRegularFile(file)) {
            return List.of();
        }
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8))) {
            return in.lines().filter(line -> line.matches("\\d{1,3} \\S+")).toList();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Nitro: could not read the list of mixin classes, making a new one: {}", e.toString());
            return List.of();
        }
    }

    private void save(Set<String> entries) {
        try {
            Files.createDirectories(file.getParent());
            Path written = file.resolveSibling(file.getFileName() + ".tmp");
            try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(written)), StandardCharsets.UTF_8))) {
                for (String entry : entries) {
                    out.write(entry);
                    out.write('\n');
                }
            }
            Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.warn("Nitro: could not save the list of mixin classes: {}", e.toString());
        }
    }
}

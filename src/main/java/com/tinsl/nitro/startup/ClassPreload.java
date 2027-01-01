package com.tinsl.nitro.startup;

import com.tinsl.nitro.Nitro;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Loads the classes the last launch used before the game asks for them.
 *
 * Most of a launch happens on one thread, and much of that is reading classes while the other cores have
 * nothing to do. Loading does not run any code of the class, so the order makes no difference to a mod. What
 * the game used is only looked up once it is in the menu or a world.
 *
 * Whoever loads a class holds its lock, so these threads never wait for anything while they load one: classes
 * with mixins are left to the game, because Mixin works on one class at a time, and a class has to have all
 * the classes it extends loaded before it gets its turn.
 */
public final class ClassPreload {
    private static final String FILE = "class-list.gz";
    private static final int NO_MIXINS = 0;
    private static final int NOT_KNOWN_YET = -1;

    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static volatile String savedFor;
    private static volatile boolean enough;

    private ClassPreload() {}

    /** Called when the mod loader hands over to Minecraft, the first moment all mixins are known. */
    public static void start() {
        if (STARTED.compareAndSet(false, true)) {
            thread("Nitro class list", ClassPreload::loadAll);
        }
    }

    /** The classes of the last launch. What a class extends comes before it. */
    private static final class Known {
        final List<String> names = new ArrayList<>();
        final List<int[]> parents = new ArrayList<>();
        volatile boolean[] loaded;

        void add(String line) {
            String[] parts = line.split(" ");
            int[] above = new int[parts.length - 1];
            for (int i = 0; i < above.length; i++) {
                above[i] = Integer.parseInt(parts[i + 1]);
            }
            names.add(parts[0]);
            parents.add(above);
        }

        /** Each thread may see another's work late. It then asks the class loader, which knows. */
        boolean isLoaded(int at, MethodHandle find) throws Throwable {
            if (!loaded[at]) {
                loaded[at] = (Class<?>) find.invokeExact(names.get(at)) != null;
            }
            return loaded[at];
        }

        /** @param asked the round in which each class was last found missing, so that it is asked for once a round */
        boolean isReady(int at, MethodHandle find, int[] asked, int round) throws Throwable {
            for (int parent : parents.get(at)) {
                if (asked[parent] == round) {
                    return false;
                }
                if (!isLoaded(parent, find)) {
                    asked[parent] = round;
                    return false;
                }
            }
            return true;
        }
    }

    private static void loadAll() {
        Known known = new Known();
        Class<?> hooks;
        MethodHandle mixins;
        MethodHandle find;
        ClassLoader loader = ClassPreload.class.getClassLoader();
        try {
            hooks = Class.forName("nitro.agent.boot.NitroHooks", true, null);
            hooks.getMethod("mixinsKnown").invoke(null);
            if (!hooks.getField("MIXIN_SKIPS").getBoolean(null)) {
                return;
            }
            mixins = MethodHandles.publicLookup().findStatic(hooks, "mixinsOf", MethodType.methodType(int.class, String.class));
            find = MethodHandles.publicLookup().unreflect(loader.getClass().getMethod("getLoadedClass", String.class))
                .bindTo(loader).asType(MethodType.methodType(Class.class, String.class));
            if (Files.isRegularFile(unfinished())) {
                Nitro.LOGGER.warn("Nitro: the last launch ended while classes were being loaded ahead of time, leaving that out this once");
                return;
            }
            if (!Files.isRegularFile(file())) {
                return;
            }
            Files.move(file(), unfinished());
            try (BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(unfinished())), StandardCharsets.UTF_8))) {
                savedFor = in.readLine();
                for (String line; (line = in.readLine()) != null; ) {
                    known.add(line);
                }
            }
            known.loaded = new boolean[known.names.size()];
        } catch (ClassNotFoundException e) {
            return; // no agent, so there is no list either
        } catch (Throwable t) {
            Nitro.LOGGER.warn("Nitro: could not read the classes of the last launch, they load when needed", t);
            return;
        }
        int threads = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 8);
        AtomicInteger loaded = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicInteger running = new AtomicInteger(threads);
        long start = System.nanoTime();
        for (int i = 0; i < threads; i++) {
            int first = i;
            thread("Nitro class loader " + (i + 1), () -> {
                try {
                    hooks.getMethod("loadAheadOfTime").invoke(null);
                    loadPart(known, first, threads, mixins, find, loaded, failed);
                } catch (Throwable t) {
                    Nitro.LOGGER.warn("Nitro: stopped loading classes ahead of time", t);
                }
                if (running.decrementAndGet() == 0) {
                    finished();
                    Nitro.LOGGER.info("Nitro: loaded {} of {} classes ahead of time in {} ms, {} could not be",
                        loaded.get(), known.names.size(), (System.nanoTime() - start) / 1_000_000L, failed.get());
                }
            });
        }
    }

    private static void loadPart(Known known, int first, int step, MethodHandle mixins, MethodHandle find,
                                 AtomicInteger loaded, AtomicInteger failed) throws Throwable {
        ClassLoader loader = ClassPreload.class.getClassLoader();
        List<Integer> waiting = new ArrayList<>();
        for (int i = first; i < known.names.size(); i += step) {
            waiting.add(i);
        }
        waiting = withoutMixins(known, waiting, mixins);
        int[] asked = new int[known.names.size()];
        for (int round = 1; !waiting.isEmpty() && !enough; round++) {
            List<Integer> later = new ArrayList<>();
            for (int at : waiting) {
                if (enough) {
                    return;
                }
                if (known.isLoaded(at, find)) {
                    continue;
                }
                if (!known.isReady(at, find, asked, round)) {
                    later.add(at);
                    continue;
                }
                try {
                    Class.forName(known.names.get(at), false, loader);
                    known.loaded[at] = true;
                    loaded.incrementAndGet();
                } catch (ClassNotFoundException | LinkageError | RuntimeException e) {
                    // If the game still wants it, it loads then, or gets the same error in the right place.
                    failed.incrementAndGet();
                }
            }
            if (later.size() > waiting.size() * 9 / 10) {
                Thread.sleep(50); // the rest extends classes with mixins, which the game has to load first
            }
            waiting = later;
        }
    }

    private static List<Integer> withoutMixins(Known known, List<Integer> classes, MethodHandle mixins) throws Throwable {
        List<Integer> without = new ArrayList<>();
        for (int at : classes) {
            int kind;
            while ((kind = (int) mixins.invokeExact(known.names.get(at))) == NOT_KNOWN_YET && !enough) {
                Thread.sleep(5);
            }
            if (kind == NO_MIXINS) {
                without.add(at);
            }
        }
        return without;
    }

    private static void finished() {
        try {
            if (Files.isRegularFile(file())) {
                Files.delete(unfinished()); // there is a newer one already
            } else {
                Files.move(unfinished(), file());
            }
        } catch (IOException e) {
            Nitro.LOGGER.warn("Nitro: could not put the list of classes back: {}", e.toString());
        }
    }

    /**
     * Keeps the list for the next launch. In the menu that is only needed if the mods are different from last
     * time, a list made in a world also has what joining one takes.
     */
    public static void save(boolean inWorld) {
        enough = true;
        thread("Nitro class list", () -> {
            try {
                String mods = mods();
                String key = mods + (inWorld ? " world" : " menu");
                if (savedFor == null) {
                    Files.deleteIfExists(unfinished()); // from a launch that did not get here
                }
                if (key.equals(savedFor) || !inWorld && (mods + " world").equals(savedFor)) {
                    return;
                }
                List<String> names = loaded();
                if (names.isEmpty()) {
                    return;
                }
                Path file = file();
                Files.createDirectories(file.getParent());
                Path written = file.resolveSibling(FILE + ".tmp");
                try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(written)), StandardCharsets.UTF_8))) {
                    out.write(key);
                    out.write('\n');
                    for (String name : names) {
                        out.write(name);
                        out.write('\n');
                    }
                }
                Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
                savedFor = key;
                Nitro.LOGGER.info("Nitro: remembered {} classes to load ahead of time next launch", names.size());
            } catch (Exception | LinkageError e) {
                Nitro.LOGGER.warn("Nitro: could not save the list of classes to load ahead of time", e);
            }
        });
    }

    /** Roughly in the order they were loaded, each with the lines of the classes it extends. */
    private static List<String> loaded() throws ReflectiveOperationException {
        Object agent;
        try {
            agent = Class.forName("nitro.agent.boot.NitroBoot", true, null).getField("INSTRUMENTATION").get(null);
        } catch (ClassNotFoundException e) {
            return List.of();
        }
        if (!(agent instanceof Instrumentation instrumentation)) {
            return List.of();
        }
        Class<?>[] types = instrumentation.getAllLoadedClasses();
        Map<Class<?>, Integer> lines = new IdentityHashMap<>();
        List<String> list = new ArrayList<>();
        for (int i = types.length - 1; i >= 0; i--) { // the JVM lists the newest first
            add(types[i], lines, list);
        }
        return list;
    }

    private static int add(Class<?> type, Map<Class<?>, Integer> lines, List<String> list) {
        if (type == null || type.getClassLoader() != ClassPreload.class.getClassLoader() || type.isArray() || type.isHidden()
            || type.getName().startsWith("org.spongepowered.asm.synthetic.")) {
            return -1;
        }
        Integer known = lines.get(type);
        if (known != null) {
            return known;
        }
        StringBuilder line = new StringBuilder(type.getName());
        int above = add(type.getSuperclass(), lines, list);
        if (above >= 0) {
            line.append(' ').append(above);
        }
        for (Class<?> each : type.getInterfaces()) {
            above = add(each, lines, list);
            if (above >= 0) {
                line.append(' ').append(above);
            }
        }
        lines.put(type, list.size());
        list.add(line.toString());
        return list.size() - 1;
    }

    private static String mods() {
        List<String> mods = new ArrayList<>();
        LoadingModList.get().getMods().forEach(mod -> mods.add(mod.getModId() + mod.getVersion()));
        Collections.sort(mods);
        return Integer.toHexString(mods.hashCode()) + "-" + mods.size();
    }

    /** What the list is called while its classes are being loaded. */
    private static Path unfinished() {
        return file().resolveSibling(FILE + ".loading");
    }

    private static Path file() {
        return FMLPaths.GAMEDIR.get().resolve(".nitro").resolve(FILE);
    }

    private static void thread(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        thread.start();
    }
}

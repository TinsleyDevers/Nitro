package com.tinsl.nitro.launch;

import cpw.mods.jarhandling.JarContents;
import cpw.mods.jarhandling.JarContentsBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Opens the jars in the mods folder on several threads before FML asks for them.
 *
 * FML opens them one after another. Each one is read from disk (and looked at by antivirus the first
 * time), which on a cold start is about 0.1 s per jar. FML still decides which jars it wants and in
 * what order; it only finds them opened already. This starts before the agent is loaded, which takes a
 * moment too, so nothing in this class may need the agent.
 *
 * FML gets its first jar when the last one is open. Java's file systems for jars (union: and jij:) are
 * kept in plain hash maps that are locked for writing but not for reading, so FML could miss a jar it
 * already has while another one is being added.
 */
final class JarPreload {
    private static final Logger LOGGER = LogManager.getLogger("Nitro");

    /** Seconds. Opening a jar takes milliseconds, so after this something is wrong. */
    private static final int PATIENCE = 20;
    private static final Pattern NESTED_JAR = Pattern.compile("\"path\"\\s*:\\s*\"([^\"]+\\.jar)\"");

    private final Map<Path, CompletableFuture<JarContents>> opening = new ConcurrentHashMap<>();
    /** The jars inside of those jars, by the file system FML sees them in. It asks for each of them twice. */
    private final Map<FileSystem, JarContents> nested = new ConcurrentHashMap<>();
    /** Jars that Connector, which looks for Fabric mods among them, does not need to open. */
    private final Set<Path> noFabricMod = ConcurrentHashMap.newKeySet();
    private final ExecutorService pool;
    private boolean finished;

    private JarPreload(ExecutorService pool) {
        this.pool = pool;
    }

    static JarPreload start(Path gameDir) throws IOException {
        List<Path> jars = new ArrayList<>();
        Path mods = gameDir.resolve("mods");
        if (Files.isDirectory(mods)) {
            try (Stream<Path> files = Files.list(mods)) {
                files.filter(file -> file.getFileName().toString().endsWith(".jar")).forEach(jars::add);
            }
        }
        int threads = Math.clamp(Runtime.getRuntime().availableProcessors() - 1, 1, 8);
        ExecutorService pool = Executors.newFixedThreadPool(threads, task -> {
            Thread thread = new Thread(task, "Nitro jar opener");
            thread.setDaemon(true);
            return thread;
        });
        JarPreload preload = new JarPreload(pool);
        for (Path jar : jars) {
            CompletableFuture<JarContents> opened = new CompletableFuture<>();
            preload.opening.put(key(jar), opened);
            pool.execute(() -> {
                try {
                    opened.complete(preload.openNow(key(jar)));
                } catch (Throwable t) {
                    opened.completeExceptionally(t);
                    return;
                }
                preload.openNested(opened.join());
            });
        }
        pool.shutdown();
        LOGGER.info("Nitro: opening {} mod jars on {} threads", jars.size(), threads);
        return preload;
    }

    private static Path key(Path jar) {
        return jar.toAbsolutePath().normalize();
    }

    /** What JarContents.of does. That method is patched to ask this class, so an opener calling it would wait for itself. */
    private static JarContents contents(Path root) {
        return new JarContentsBuilder().paths(root).build();
    }

    private JarContents openNow(Path jar) {
        JarContents contents = contents(jar);
        // Both lists are kept by the jar once made, and FML asks for them next.
        contents.getPackages();
        contents.getMetaInfServices();
        try {
            Optional<URI> info = contents.findFile("META-INF/neoforge.mods.toml");
            if (info.isPresent() ? !Files.readString(Path.of(info.get())).contains("connector:placeholder")
                : contents.findFile("fabric.mod.json").isEmpty()) {
                noFabricMod.add(jar);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.debug("Nitro: could not tell if {} is a Fabric mod", jar, e);
        }
        return contents;
    }

    private void openNested(JarContents jar) {
        try {
            Optional<URI> list = jar.findFile("META-INF/jarjar/metadata.json");
            if (list.isEmpty()) {
                return;
            }
            Matcher paths = NESTED_JAR.matcher(Files.readString(Path.of(list.get())));
            while (paths.find()) {
                Optional<URI> file = jar.findFile(paths.group(1));
                if (file.isEmpty()) {
                    continue;
                }
                // The same way as FML's JarInJarDependencyLocator, which then gets this file system instead of a new one.
                Path path = Path.of(file.get());
                URI uri = new URI("jij:" + path.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
                FileSystem files = FileSystems.newFileSystem(uri, Map.of("packagePath", path));
                JarContents contents = contents(files.getPath("/"));
                contents.getPackages();
                contents.getMetaInfServices();
                nested.put(files, contents);
                openNested(contents);
            }
        } catch (IOException | URISyntaxException | RuntimeException e) {
            LOGGER.debug("Nitro: could not open the jars inside of {} early, leaving them to FML", jar.getPrimaryPath(), e);
        }
    }

    boolean isNoFabricMod(Object jar) {
        return jar instanceof Path path && noFabricMod.contains(key(path));
    }

    private synchronized void finish() {
        if (finished) {
            return;
        }
        finished = true;
        long start = System.nanoTime();
        try {
            if (pool.awaitTermination(PATIENCE, TimeUnit.SECONDS)) {
                LOGGER.debug("Nitro: waited {} ms for the last mod jars to open", (System.nanoTime() - start) / 1_000_000);
                return;
            }
            LOGGER.warn("Nitro: the mod jars are not open after {} seconds, leaving them to FML", PATIENCE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        opening.clear();
    }

    /** Hands each jar in the mods folder out once. Null makes FML open it itself, which also gives a broken jar its normal error. */
    Object open(Collection<?> paths) {
        if (paths.size() != 1 || !(paths.iterator().next() instanceof Path jar)) {
            return null;
        }
        finish();
        if (jar.getFileSystem() != FileSystems.getDefault()) {
            boolean root = jar.toString().replace("/", "").isEmpty();
            return root ? nested.get(jar.getFileSystem()) : null;
        }
        CompletableFuture<JarContents> contents = opening.remove(key(jar));
        try {
            return contents == null ? null : contents.join();
        } catch (CompletionException e) {
            LOGGER.debug("Nitro: could not open {} early, leaving it to FML", jar, e);
            return null;
        }
    }

    /** Closes jars FML turned out not to want, such as the ones already loaded as services. */
    void closeUnused() {
        finish();
        opening.values().forEach(future -> future.thenAccept(contents -> {
            if (contents instanceof Closeable closeable) {
                try {
                    closeable.close();
                } catch (IOException e) {
                    LOGGER.debug("Nitro: could not close an unused jar", e);
                }
            }
        }));
        opening.clear();
        nested.clear();
    }
}

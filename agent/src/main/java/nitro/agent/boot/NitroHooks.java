package nitro.agent.boot;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Call targets for the loader-level patches Nitro installs through the JVM agent.
 *
 * This class lives on the bootstrap class path so that patched code in <em>any</em> module layer
 * (Mixin, Secure Jar Handler, ...) can call it. Every hook is written so that when nothing has been
 * registered it reproduces the original behaviour exactly.
 */
public final class NitroHooks {
    private NitroHooks() {}

    // ---------------------------------------------------------------------------------------------
    // Mixin: Bytecode.getOpcodeName(int, String, int)
    //
    // Mixin 0.8.7 builds an "activity" description for every single instruction of every mixin
    // method it applies, and the opcode name lookup it uses walks the fields of org.objectweb.asm.Opcodes
    // with reflection on each call. On a 1000-mod pack that is ~5 CPU-seconds of Field.getInt.
    // Same result, computed once per (start field, opcode).
    // ---------------------------------------------------------------------------------------------

    private static final ConcurrentHashMap<String, String[]> OPCODE_TABLES = new ConcurrentHashMap<>();

    public static String opcodeName(int opcode, String start, int min, Class<?> opcodesClass) {
        if (opcode >= min) {
            String[] table = OPCODE_TABLES.get(start);
            if (table == null) {
                table = buildTable(start, opcodesClass);
                OPCODE_TABLES.putIfAbsent(start, table);
            }
            if (opcode >= 0 && opcode < table.length) {
                String name = table[opcode];
                if (name != null) {
                    return name;
                }
            }
        }
        return opcode >= 0 ? String.valueOf(opcode) : "UNKNOWN";
    }

    /**
     * Mirrors Mixin's loop: starting at the field named {@code start}, the first int field whose
     * value equals the opcode wins. Values outside 0..511 are not tabulated (they fall back to the
     * numeric form, exactly like the original does when no field matches).
     */
    private static String[] buildTable(String start, Class<?> opcodesClass) {
        String[] table = new String[512];
        try {
            boolean found = false;
            for (Field f : opcodesClass.getDeclaredFields()) {
                if (!found && !f.getName().equals(start)) {
                    continue;
                }
                found = true;
                if (f.getType() == Integer.TYPE) {
                    int v = f.getInt(null);
                    if (v >= 0 && v < table.length && table[v] == null) {
                        table[v] = f.getName();
                    }
                }
            }
        } catch (Exception ignored) {
            // original swallows exceptions too and falls back to the numeric form
        }
        return table;
    }

    // ---------------------------------------------------------------------------------------------
    // Mixin: MixinProcessor.applyMixins(...) config scan
    //
    // For every class that is loaded Mixin asks every registered config (600+ here) whether the
    // class lies in its mixin package and whether it has mixins for it. A registered indexer
    // answers both questions from a precomputed map and hands back only the configs that can say
    // yes; the original loops then run over that short list. Without an indexer the full list is
    // returned, i.e. original behaviour.
    // ---------------------------------------------------------------------------------------------

    public interface ConfigIndexer {
        /** @return the configs (in original order) that may match {@code className}; null = unknown. */
        java.util.List<?> configsFor(java.util.List<?> configs, String className, long version);

        /** @return 0 when no mixin can change the class, 1 when one might, 2 when it belongs to a mixin itself, -1 when that is not known yet */
        int mixinsOf(String className, long version);
    }

    /** Told once about each part that fails. The game carries on as it does without Nitro, only slower. */
    public static volatile java.util.function.BiConsumer<String, Throwable> PROBLEMS;
    private static final java.util.Set<String> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static void failed(String what, Throwable t) {
        java.util.function.BiConsumer<String, Throwable> problems = PROBLEMS;
        if (problems != null && FAILED.add(what)) {
            problems.accept(what, t);
        }
    }

    public static volatile ConfigIndexer CONFIG_INDEXER;
    private static volatile long mixinConfigVersion;

    /** Called by the patched MixinConfig#prepare at return: a config's target set may have changed. */
    public static void mixinConfigsChanged() {
        mixinConfigVersion++;
    }

    /** See {@link ConfigIndexer#mixinsOf}. 1 as long as the mixins are not known. */
    public static int mixinsOf(String className) {
        ConfigIndexer ix = CONFIG_INDEXER;
        return ix == null || !mixinsKnown ? -1 : ix.mixinsOf(className, mixinConfigVersion);
    }

    /** Whether Mixin asks {@link #withoutMixins}. If it does not, loading classes early could lock up. */
    public static volatile boolean MIXIN_SKIPS;

    private static final ThreadLocal<Boolean> AHEAD_OF_TIME = new ThreadLocal<>();

    /** From now on, loading a class on this thread fails where it would otherwise wait for Mixin. */
    public static void loadAheadOfTime() {
        AHEAD_OF_TIME.set(Boolean.TRUE);
    }

    /** Set when Minecraft starts. Before that, mods still add mixins. */
    private static volatile boolean mixinsKnown;

    /**
     * Mixin has every class parsed, one at a time, to find out that it has nothing to do with most of them.
     * This is also what makes it safe to load classes early: whoever loads a class holds that class's lock,
     * and must not wait for Mixin's while Mixin may be waiting for the class.
     */
    public static boolean withoutMixins(String className, boolean missing, String reason) {
        if (AHEAD_OF_TIME.get() != null) {
            if (!missing && "classloading".equals(reason) && mixinsOf(className) == 0) {
                return true;
            }
            throw new IllegalStateException(className + " can not be loaded ahead of time");
        }
        ClassNodes nodes = CLASS_NODES;
        if (nodes != null && nodes.readsAhead() && !"mixin".equals(reason)) {
            // Needs Mixin itself, and the thread that has it may be waiting for this one.
            throw new IllegalStateException(className + " can not be read ahead of time");
        }
        try {
            return !missing && "classloading".equals(reason) && mixinsOf(className) == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static java.util.List<?> mixinConfigsFor(java.util.List<?> configs, String className) {
        ConfigIndexer ix = CONFIG_INDEXER;
        if (ix == null) {
            return configs;
        }
        try {
            java.util.List<?> r = ix.configsFor(configs, className, mixinConfigVersion);
            return r != null ? r : configs;
        } catch (Throwable t) {
            failed("looking up mixins", t);
            return configs;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // ModLauncher: ClassTransformer.transform(byte[], String, String)
    //
    // Every class the game loads goes through the transformer pipeline (launch plugins, Mixin,
    // coremods, access transformers, frame computation). With the same mods, configs and JVM
    // arguments the result is the same on every launch, so a registered cache can hand back last
    // launch's bytes for an unchanged input. Without a cache the original code runs unchanged.
    // ---------------------------------------------------------------------------------------------

    public interface ClassCache {
        /** @return cached transformed bytes for this exact input, or null to run the pipeline. */
        byte[] lookup(Object transformer, byte[] input, String className, String reason);

        /** Records the pipeline's result for this input. */
        void store(Object transformer, byte[] input, String className, String reason, byte[] result);

        /** The game reached a working state: this launch's cache contents are trustworthy. */
        void markClean();
    }

    public static volatile ClassCache CLASS_CACHE;

    public static byte[] classCacheLookup(Object transformer, byte[] input, String className, String reason) {
        ClassCache c = CLASS_CACHE;
        if (c == null || input == null || className == null) {
            return null;
        }
        try {
            return c.lookup(transformer, input, className, reason);
        } catch (Throwable t) {
            failed("the class cache", t);
            return null;
        }
    }

    public static byte[] classCacheStore(byte[] result, Object transformer, byte[] input, String className, String reason) {
        ClassCache c = CLASS_CACHE;
        if (c != null && result != null && input != null && className != null) {
            try {
                c.store(transformer, input, className, reason, result);
            } catch (Throwable ignored) {
                // caching is best effort; the transformed class is returned regardless
            }
        }
        return result;
    }

    public static void classCacheMarkClean() {
        ClassCache c = CLASS_CACHE;
        if (c != null) {
            try {
                c.markClean();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Secure Jar Handler: ModuleClassLoader.findResourceList(String) slow path
    //
    // When a resource path does not map to a known package (native library folders such as
    // "windows-x86_64", META-INF/services, root files) SJH probes every module's jar file system.
    // A registered filter narrows that to the modules whose jar actually contains the directory.
    // ---------------------------------------------------------------------------------------------

    public interface ResourceFilter {
        /** @return the subset of {@code roots.values()} that may contain {@code name}; never null. */
        Collection<?> candidates(Object loader, Map<String, ?> roots, String name);
    }

    public static volatile ResourceFilter RESOURCE_FILTER;

    /**
     * Replaces {@code resolvedRoots.values()} in the slow path. Signature order matches the operand
     * stack at the patched call site (the map is already on the stack when the patch adds the
     * loader and the resource name).
     */
    public static Collection<?> resourceCandidates(Map<String, ?> roots, Object loader, String name) {
        ResourceFilter f = RESOURCE_FILTER;
        if (f == null) {
            return roots.values();
        }
        try {
            Collection<?> c = f.candidates(loader, roots, name);
            return c != null ? c : roots.values();
        } catch (Throwable t) {
            failed("looking up resources", t);
            return roots.values();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Secure Jar Handler: JarContents.of(Collection), how FML opens every mod jar
    // ---------------------------------------------------------------------------------------------

    public interface JarOpener {
        /** @return the opened jar, or null to have it opened the normal way. */
        Object open(Collection<?> paths);

        /** @return true when the jar is known to be no Fabric mod; false when it is one or nobody has looked */
        default boolean isNoFabricMod(Object jar) {
            return false;
        }
    }

    public static volatile JarOpener JAR_OPENER;

    public static Object openedJar(Collection<?> paths) {
        JarOpener opener = JAR_OPENER;
        try {
            return opener == null ? null : opener.open(paths);
        } catch (Throwable t) {
            failed("opening mod jars early", t);
            return null;
        }
    }

    /** Asked by Connector for every jar, which otherwise opens each of them once more to find out. */
    public static boolean isNoFabricMod(Object jar) {
        JarOpener opener = JAR_OPENER;
        try {
            return opener != null && opener.isNoFabricMod(jar);
        } catch (Throwable t) {
            failed("telling Connector which jars it can skip", t);
            return false;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Mixin: MixinLaunchPluginLegacy.getClassNode(String, boolean, int)
    //
    // Before the first class of the game can load, Mixin reads every mixin and every class one is
    // meant for, one after another.
    // ---------------------------------------------------------------------------------------------

    public interface ClassNodes {
        /** The game's class loader is ready, and Mixin starts next. */
        void begin(Object plugin);

        /** @return the parsed class, or null to have Mixin read it as usual */
        Object take(Object plugin, String name, int flags);

        /** Whether this thread is one of those that read ahead. */
        boolean readsAhead();

        /** Minecraft is starting, all mixins are known. */
        void end();
    }

    public static volatile ClassNodes CLASS_NODES;

    public static void mixinBegins(Object plugin) {
        ClassNodes nodes = CLASS_NODES;
        if (nodes != null) {
            try {
                nodes.begin(plugin);
            } catch (Throwable t) {
                failed("reading classes for Mixin early", t);
                CLASS_NODES = null;
            }
        }
    }

    public static Object classNode(Object plugin, String name, int flags) {
        ClassNodes nodes = CLASS_NODES;
        try {
            return nodes == null ? null : nodes.take(plugin, name, flags);
        } catch (Throwable t) {
            failed("reading classes for Mixin early", t);
            return null;
        }
    }

    public static void mixinsKnown() {
        mixinsKnown = true;
        ClassNodes nodes = CLASS_NODES;
        CLASS_NODES = null;
        if (nodes != null) {
            nodes.end();
        }
    }
}

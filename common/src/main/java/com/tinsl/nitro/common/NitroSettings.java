package com.tinsl.nitro.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/**
 * Nitro configuration. A plain properties file is used (config/nitro.properties) because part of
 * Nitro runs before FML's config infrastructure exists.
 *
 * This class is deliberately dependency free: it is compiled into both the early launcher jar
 * and the embedded mod jar. Keys that are missing from an existing file (older Nitro version) are
 * appended with their documentation and default, so upgrades pick up new features automatically.
 *
 * Any key can also be set on the command line with {@code -Dnitro.config.<key>=<value>}, which wins
 * over the file. That is meant for server operators who want one launch script to override a shared
 * config, and for bisecting a problem without editing the file.
 */
public final class NitroSettings {
    public static final String FILE_NAME = "nitro.properties";
    /** Prefix for the JVM system property form of every key. */
    public static final String OVERRIDE_PREFIX = "nitro.config.";

    /** Mods whose model-bake handlers were verified to only touch their own models; always safe to restrict. */
    public static final Set<String> BUILTIN_MODEL_VISIBILITY = Set.of("dragonlib", "vanillabackport", "goety", "alexsmobs");

    /** Hot-patch java.lang.module.Resolver (JDK 21 O(n^3) module graph bug). */
    public final boolean resolverPatch;
    /** Patch Mixin / SecureJarHandler hot spots through the JVM agent. */
    public final boolean loaderPatches;
    /** Run JEI's multi-minute startup on a background thread instead of the render thread. */
    public final boolean asyncJei;
    /** Thread priority for the JEI startup thread (1..10). */
    public final int asyncJeiPriority;
    /** Load WaterMedia's FFmpeg libraries on a background thread instead of in its mod constructor. */
    public final boolean asyncWaterMedia;
    /** Log a summary of startup / world-load phase timings. */
    public final boolean startupReport;
    public final boolean detailedDiagnostics;
    public final boolean jeiSearchReuse;
    /** Decode recipe JSON in parallel during data pack load. */
    public final boolean parallelRecipes;
    /** Answer resource-pack misses from an in-memory file index instead of probing the file system. */
    public final boolean resourceIndex;
    /** Apply Nitro's built-in list of mods that get restricted model visibility. */
    public final boolean modelVisibilityBuiltin;
    /** User-supplied mod ids whose ModifyBakingResult registry is restricted to their own + dependencies' models. */
    public final Set<String> modelVisibilityRestrict;
    /** Effective set: built-in list (if enabled) plus the user list. */
    public final Set<String> modelVisibility;
    /** Reuse ModernFix's per-reload model-location universe between the two model events of one reload. */
    public final boolean modelLocationCache;
    /** Replace JAOPCA's full model-registry walk with direct lookups. */
    public final boolean jaopcaRemapFix;
    /** Compute MoreCulling's per-block-state culling shapes on first use instead of for all states at reload. */
    public final boolean lazyCullingShapes;
    /** World-load fixes for specific mods' server-start / data-pack work (Sable, Hexerei, Farmer's Delight, Relics, Every Compat, ComputerCraft, Composter Compatibilities). */
    public final boolean worldLoadFixes;
    /** Guard against mods querying mob equipment during entity construction (failed spawns + log spam). */
    public final boolean spawnFixes;
    /** Read directory-backed packs (datapacks folder, KubeJS, Moonlight caches) into memory once per reload. */
    public final boolean directoryPackCache;
    /** Keep a compressed copy of large folder packs on disk and reuse unchanged files from it. */
    public final boolean directoryPackSnapshot;
    /** Open the mods folder's jars on several threads. */
    public final boolean parallelJars;
    /** Load the classes the last launch used on idle cores before the game needs them. */
    public final boolean classPreload;
    /** Switch on ModernFix's on-demand models unless the player chose otherwise. */
    public final boolean lazyModels;
    /** Bake each blockstate model once, look variant states up directly. */
    public final boolean fastModels;
    /** Join voxel shapes a row at a time. */
    public final boolean fastShapes;
    /** Skip leaf faces buried two or more leaves deep. */
    public final boolean leafCulling;
    /** End frames exactly on time when an FPS limit is set. */
    public final boolean preciseLimiter;
    /** FPS while another window has focus; 0 leaves it alone. */
    public final int backgroundFps;
    /** Background threads give way to the render thread. */
    public final boolean workerPriority;
    /** Open the inventory on the next frame instead of the next tick. */
    public final boolean instantInventory;
    /** Draw the HUD a limited number of times per second and reuse it in between. */
    public final boolean hudCache;
    /** HUD redraws per second with hudCache. */
    public final int hudRefreshRate;
    /** How often a shader pack draws its shadows per second at most; 0 for every frame. */
    public final int shadowRefreshRate;
    /** Take screenshots without stopping the game. */
    public final boolean asyncScreenshots;
    /** Particles look up light once per tick and skip collisions in empty air. */
    public final boolean fastParticles;
    /** Do not draw mobs and block entities behind solid blocks. */
    public final boolean hiddenEntities;
    /** Draw the world smaller while the graphics card cannot keep up. */
    public final boolean dynamicResolution;
    /** FPS dynamicResolution aims for. */
    public final int dynamicResolutionFps;
    /** Smallest world size in percent of the window. */
    public final int dynamicResolutionMinimum;
    /** Measure switchable features in the world and turn off the ones that slow this PC down. */
    public final boolean selfCheck;
    /** Keep shader packs in translated form on disk. */
    /** Start with shaders off after a crash while a pack was loading. */
    public final boolean shaderCrashGuard;
    /** Mods register dispenser, fire and item property entries one at a time. */
    public final boolean safeRegistries;
    /** Small load-order / compatibility fixes between specific mods (Create Ore Excavation + KubeJS Create). */
    public final boolean compatFixes;
    /** Experimental: keep transformed class bytes on disk (.nitro/classcache) and reuse them. Off by default; see the config doc. */
    public final boolean classCache;
    /** Cap for Moog's Paths' background path-finding threads; 0 keeps the mod's own max(2, cores/4). */
    public final int pathfindThreads;
    /** Only apply a mod-specific fix when that mod's version is one Nitro was tested against. */
    public final boolean strictVersions;
    /** Sample the loading threads during launch and report where the time went. */
    public final boolean startupProfiler;
    /** Version range of JEI that the asynchronous startup is applied to. */
    public final String jeiVersions;
    /** Attach the embedded agent from a short-lived helper JVM during early startup. */
    public final boolean autoAttachAgent;
    /** Show the main-menu notice when launch patches need setup. */
    public final boolean agentNotice;
    /** Keys found in the config file that Nitro does not know; reported once by the caller. */
    public final List<String> unknownKeys;
    /** Keys whose value came from a -Dnitro.config.* system property instead of the file. */
    public final List<String> overriddenKeys;

    private final List<String> overrides = new ArrayList<>();

    private NitroSettings(Properties p) {
        this.resolverPatch = bool(p, "resolverPatch", true);
        this.loaderPatches = bool(p, "loaderPatches", true);
        this.asyncJei = bool(p, "asyncJei", true);
        this.asyncJeiPriority = clamp(integer(p, "asyncJeiPriority", 3), 1, 10);
        this.asyncWaterMedia = bool(p, "asyncWaterMedia", true);
        this.startupReport = bool(p, "startupReport", true);
        this.detailedDiagnostics = bool(p, "detailedDiagnostics", false);
        this.jeiSearchReuse = bool(p, "experimentalJeiSearchReuse", false);
        this.parallelRecipes = bool(p, "parallelRecipes", false);
        this.resourceIndex = bool(p, "resourceIndex", true);
        this.modelVisibilityBuiltin = bool(p, "modelVisibilityBuiltin", true);
        this.modelVisibilityRestrict = list(p, "modelVisibilityRestrict", "dragonlib");
        Set<String> all = new LinkedHashSet<>();
        if (this.modelVisibilityBuiltin) {
            all.addAll(BUILTIN_MODEL_VISIBILITY);
        }
        all.addAll(this.modelVisibilityRestrict);
        this.modelVisibility = Collections.unmodifiableSet(all);
        this.modelLocationCache = bool(p, "modelLocationCache", true);
        this.jaopcaRemapFix = bool(p, "jaopcaRemapFix", true);
        this.lazyCullingShapes = bool(p, "lazyCullingShapes", true);
        this.worldLoadFixes = bool(p, "worldLoadFixes", true);
        this.spawnFixes = bool(p, "spawnFixes", true);
        this.directoryPackCache = bool(p, "directoryPackCache", true);
        this.directoryPackSnapshot = bool(p, "directoryPackSnapshot", true);
        this.parallelJars = bool(p, "parallelJars", true);
        this.classPreload = bool(p, "classPreload", true);
        this.lazyModels = bool(p, "lazyModels", true);
        this.fastModels = bool(p, "fastModels", true);
        this.fastShapes = bool(p, "fastShapes", true);
        this.leafCulling = bool(p, "leafCulling", true);
        this.preciseLimiter = bool(p, "preciseLimiter", true);
        this.backgroundFps = integer(p, "backgroundFps", 30);
        this.workerPriority = bool(p, "workerPriority", true);
        this.instantInventory = bool(p, "instantInventory", true);
        this.hudCache = bool(p, "hudCache", true);
        this.hudRefreshRate = integer(p, "hudRefreshRate", 60);
        this.shadowRefreshRate = integer(p, "shadowRefreshRate", 90);
        this.asyncScreenshots = bool(p, "asyncScreenshots", true);
        this.fastParticles = bool(p, "fastParticles", true);
        this.hiddenEntities = bool(p, "hiddenEntities", true);
        this.dynamicResolution = bool(p, "dynamicResolution", false);
        this.dynamicResolutionFps = integer(p, "dynamicResolutionFps", 60);
        this.dynamicResolutionMinimum = integer(p, "dynamicResolutionMinimum", 50);
        this.selfCheck = bool(p, "selfCheck", true);
        this.shaderCrashGuard = bool(p, "shaderCrashGuard", true);
        this.safeRegistries = bool(p, "safeRegistries", true);
        this.compatFixes = bool(p, "compatFixes", true);
        this.classCache = bool(p, "experimentalClassCache", false);
        this.pathfindThreads = integer(p, "pathfindThreads", 0);
        this.strictVersions = bool(p, "strictVersions", false);
        this.startupProfiler = bool(p, "startupProfiler", true);
        this.jeiVersions = string(p, "jeiVersions", DEFAULT_JEI_VERSIONS);
        this.autoAttachAgent = bool(p, "autoAttachAgent", true);
        this.agentNotice = bool(p, "agentNotice", true);
        this.overriddenKeys = List.copyOf(overrides);
        this.unknownKeys = unknown(p);
    }

    /** Keys present in the file that no Nitro version in this build knows about. */
    private static List<String> unknown(Properties p) {
        Set<String> known = new LinkedHashSet<>();
        for (String[] e : ENTRIES) {
            known.add(e[0]);
        }
        Set<String> found = new TreeSet<>();
        for (String key : p.stringPropertyNames()) {
            if (!known.contains(key) && !key.equals("openWorldSelectionOnStartup")) {
                found.add(key);
            }
        }
        return List.copyOf(found);
    }

    /**
     * Value of a key, with {@code -Dnitro.config.<key>} winning over the file. Every override is
     * recorded so the caller can say which settings did not come from the file.
     */
    private String raw(Properties p, String key) {
        String override = System.getProperty(OVERRIDE_PREFIX + key);
        if (override != null && !override.isBlank()) {
            overrides.add(key + "=" + override.trim());
            return override.trim();
        }
        return p.getProperty(key);
    }

    private Set<String> list(Properties p, String key, String def) {
        String v = raw(p, key);
        if (v == null) {
            v = def;
        }
        Set<String> out = new LinkedHashSet<>();
        for (String s : v.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return Collections.unmodifiableSet(out);
    }

    private String string(Properties p, String key, String def) {
        String v = raw(p, key);
        return v == null || v.isBlank() ? def : v.trim();
    }

    private static volatile NitroSettings cached;

    /** Default version range for the async JEI startup. Keep the upper bound at the last checked build. */
    public static final String DEFAULT_JEI_VERSIONS = "[19.53,19.70.0.469]";

    /**
     * Defaults an earlier Nitro wrote into the config file and later replaced. A file that still holds
     * one of these was never edited for that key, so it is moved to the current default; a value the
     * player chose is left alone.
     */
    private static final Map<String, List<String>> RETIRED_DEFAULTS = Map.of(
        "jeiVersions", List.of("[19.53,19.54)", "[19.53,19.58)"));

    public static NitroSettings load(Path gameDir) {
        NitroSettings s = cached;
        if (s != null) {
            return s;
        }
        Properties p = new Properties();
        Path file = gameDir.resolve("config").resolve(FILE_NAME);
        try {
            if (Files.isRegularFile(file)) {
                commentOutNotes(file);
                try (InputStream in = Files.newInputStream(file)) {
                    p.load(in);
                }
                appendMissing(file, p);
                upgradeRetiredDefaults(file, p);
            } else {
                writeDefaults(file);
            }
        } catch (IOException ignored) {
            // fall through to defaults
        }
        s = new NitroSettings(p);
        cached = s;
        return s;
    }

    /** key, default, documentation - in file order. */
    private static final List<String[]> ENTRIES = List.of(
        new String[] {"resolverPatch", "true", """
            # Back-port the JDK 25 module-resolver fix into JDK 21 at launch. This removes the multi-minute
            # pause between mod discovery and the first Mixin log line ("Compatibility level set to ...").
            # Needs the Nitro agent in the JVM arguments: -javaagent:<game dir>/.nitro/nitro-agent.jar
            # (Nitro prints the exact line when it is missing). Nitro never loads the agent by itself."""},
        new String[] {"loaderPatches", "true", """
            # Patch two hot spots in the mod-loading toolchain itself through the same JVM agent:
            #  - Mixin 0.8.7 looks opcode names up with reflection for every instruction it processes (~5 CPU-seconds here).
            #  - SecureJarHandler probes all 1000+ jars for resources outside known packages (native libraries,
            #    META-INF/services, ...); a directory index narrows that to the jars that can contain them."""},
        new String[] {"asyncJei", "true", """
            # Move JEI's startup (recipe plugin registration + ingredient search index) off the render
            # thread. Fixes the multi-minute stutter/freeze after joining a world and the first-inventory-open hang."""},
        new String[] {"asyncWaterMedia", "true", """
            # WaterMedia loads its FFmpeg libraries (93 MB of DLLs, about 10 s here) inside its mod constructor, and every
            # other mod waits for the slowest constructor before loading moves on. Load them on a background thread
            # instead; anything that asks WaterMedia for a video player or whether FFmpeg is ready waits for that load,
            # so the answers are the same, only the main menu comes sooner."""},
        new String[] {"asyncJeiPriority", "3", """
            # Java thread priority for the JEI startup thread (1 = lowest, 10 = highest). Lower keeps FPS smooth."""},
        new String[] {"parallelRecipes", "false", """
            # EXPERIMENTAL: decode recipe JSON on all CPU cores during data pack load (world join).
            # Measured no gain on a 140k-recipe pack (codec decoding contends on shared registries), so off by default."""},
        new String[] {"resourceIndex", "true", """
            # Answer resource-pack lookups that would miss (most .mcmeta / metadata / conditional-asset probes)
            # from an in-memory file index instead of probing 1000+ jar file systems. Uses ModernFix's index when present."""},
        new String[] {"directoryPackCache", "true", """
            # Packs that are plain folders on disk (datapacks/, kubejs/, Moonlight's dynamic-*-pack-cache with ~30k Sawmill
            # recipe files here) are opened file by file on every data pack reload, and each open costs milliseconds when
            # antivirus inspects it (70 s of idle reload measured). Read each such pack into memory with all cores instead."""},
        new String[] {"directoryPackSnapshot", "true", """
            # Even read with all cores, Sawmill's ~29k files took 11 to 13 s on most world joins here, because every open
            # still goes past the antivirus. Keep one compressed copy of each large folder pack in .nitro/packs and take a
            # file from it when the file's size and modification time are unchanged; only changed files are opened. That
            # is one file read instead of thousands. Delete .nitro/packs to start over; it is rebuilt on the next load."""},
        new String[] {"modelVisibilityBuiltin", "true", """
            # ModernFix "dynamic resources" load models lazily, but a mod whose model-bake handler walks the whole
            # model registry forces every model to load on one thread. Nitro ships a list of mods whose handlers were
            # verified to only touch their own models (dragonlib, vanillabackport, goety, alexsmobs); with this on they
            # only see their own models and their dependencies' models in that event."""},
        new String[] {"modelVisibilityRestrict", "dragonlib", """
            # Additional mod ids (comma separated) to restrict the same way. Only add a mod if its model handler really
            # only modifies its own models; otherwise its changes to other mods' models would silently stop applying."""},
        new String[] {"modelLocationCache", "true", """
            # ModernFix rebuilds the list of every model location (4+ million here) twice per resource reload, once per
            # model event. Reuse the first result for the second event (saves seconds on the render thread)."""},
        new String[] {"jaopcaRemapFix", "true", """
            # JAOPCA remaps its generated block/item models by walking the entire model registry, which forces every
            # model to load. Look the remap targets up directly instead (same result, ~5 s less per reload)."""},
        new String[] {"lazyCullingShapes", "true", """
            # MoreCulling computes a culling shape for every block state (4+ million) at every resource reload, which
            # loads and bakes most block models on the render thread. Compute them on first use instead (same values)."""},
        new String[] {"parallelJars", "true", """
            # Open the jars in the mods folder on several threads instead of one after another. Helps most on the first
            # launch after a reboot, when every jar still has to come from disk. Part of loaderPatches."""},
        new String[] {"classPreload", "true", """
            # Remember which classes a launch uses, and load them on cores that are idle anyway the next time instead of
            # one by one when the game first needs each. The first launch after changing mods makes a new list. Needs
            # the agent (loaderPatches)."""},
        new String[] {"lazyModels", "true", """
            # Load block and item models when they are first seen instead of all at startup. This is ModernFix's dynamic
            # resources option, which it leaves off, so it needs ModernFix. A value set in modernfix-mixins.properties
            # always wins. Set this to false if a mod's blocks or items show up with missing or wrong models."""},
        new String[] {"fastModels", "true", """
            # Every state of a block is registered as a model of its own, and Minecraft bakes, resolves and matches each
            # one from scratch even though most share the same model (4.7 million of them on a 470-mod pack, 100 s on one
            # thread). Do that work once per distinct model instead. Matters most without ModernFix's dynamic resources."""},
        new String[] {"fastShapes", "true", """
            # Merge block collision and outline shapes 64 voxels at a time. Blocks with detailed shapes register faster."""},
        new String[] {"leafCulling", "true", """
            # Leave out leaf faces that sit behind two or more other leaves, so forests take less work to draw. MoreCulling
            # and Cull Leaves have their own version; Nitro's stays off when either is installed."""},
        new String[] {"preciseLimiter", "true", """
            # End frames exactly on time when an FPS limit is set. Minecraft's own wait is off by up to a few milliseconds,
            # which makes a limited frame rate look less smooth than it is."""},
        new String[] {"backgroundFps", "30", """
            # Highest FPS while another window has focus. 0 leaves it alone. Stays off when Dynamic FPS is installed."""},
        new String[] {"workerPriority", "true", """
            # Let world generation, chunk building and file threads give way to the one that draws the game. ModernFix has its
            # own version; Nitro's stays off when it is installed."""},
        new String[] {"instantInventory", "true", """
            # Open the inventory on the next frame. Minecraft waits for the next tick, up to 50 ms."""},
        new String[] {"hudCache", "true", """
            # Draw the HUD hudRefreshRate times per second and reuse the picture in the frames between. The crosshair and
            # anything else that blends with the world is still drawn every frame."""},
        new String[] {"hudRefreshRate", "60", """
            # See hudCache. Lower is faster; markers that mods attach to things in the world start to lag below about 40."""},
        new String[] {"shadowRefreshRate", "90", """
            # With a shader pack, draw shadows at most this often per second and use them for the frames between as well. Shadows
            # of the ground stay exact; those of things that move are up to one refresh late. 30 to 45 helps where shadows take
            # most of a frame, 0 draws them in every frame. Packs with coloured block light always do."""},
        new String[] {"asyncScreenshots", "true", """
            # Take screenshots without stopping the game until the graphics card has caught up."""},
        new String[] {"fastParticles", "true", """
            # Particles look up their light once per tick instead of once per frame and skip the search for blocks to bump into
            # where there is only air. Stays off when Particle Core is installed."""},
        new String[] {"hiddenEntities", "true", """
            # Do not draw mobs and block entities that are behind solid blocks. Entity Culling does the same; Nitro's version
            # stays off when it is installed."""},
        new String[] {"dynamicResolution", "false", """
            # Draw the world with fewer pixels while the graphics card cannot reach dynamicResolutionFps, and sharpen it back to
            # full size. Hand, HUD and menus stay at full size. Not used with shader packs or Fabulous graphics."""},
        new String[] {"dynamicResolutionFps", "60", """
            # The FPS dynamicResolution aims for."""},
        new String[] {"dynamicResolutionMinimum", "50", """
            # The smallest dynamicResolution may go, in percent of the window's width."""},
        new String[] {"selfCheck", "true", """
            # Measure hudCache, shadowRefreshRate, hiddenEntities and fastParticles on this PC after half a minute of
            # playing. One that makes frames slower is turned off until the next start. The log has the numbers."""},
        new String[] {"shaderCrashGuard", "true", """
            # When the game stopped while a shader pack was loading, start with shaders off once instead of crashing again."""},
        new String[] {"safeRegistries", "true", """
            # Several mods fill Minecraft's dispenser, fire and item property tables at the same moment during loading, which can
            # lose entries or crash. This makes them take turns."""},
        new String[] {"worldLoadFixes", "true", """
            # World-load fixes for mods that redo large work at every server start / data pack load: Sable applies its
            # physics block properties once instead of once per dimension (46 here), Hexerei's woodcutter recipe scan only
            # looks at wood-result crafting recipes, Farmer's Delight tool-ability ingredients resolve once per ability,
            # Relics only scans its own items when creative tabs are built, Every Compat only fills the tab being built,
            # ComputerCraft builds the tabs when a script asks for them, Composter Compatibilities sorts recipes by result once,
            # an unlocked recipe only checks the advancements waiting for it. KubeJS reads recipes on all cores, Sawmill, Field
            # Guide and FramedBlocks go through their lists once, Composter Compatibilities and Zeta work next to the server.
            # Registries are searched for together, single-player packets are not split, and creative tabs and the shader pack
            # are prepared while the world opens. Recipes, loot tables, advancements and tags are read ahead on all cores.
            # Same results, up to a minute less per world join."""},
        new String[] {"spawnFixes", "true", """
            # A mob whose equipment is queried while it is still being constructed (Forbidden Arcanus hook + Spawn's clams
            # here) throws and never spawns; the server retries every tick and logs a stack trace each time. Answer such
            # early queries with an empty stack instead, which is what the mob actually holds at that moment."""},
        new String[] {"experimentalClassCache", "false", """
            # EXPERIMENTAL, off by default. Keeps the output of the class transformer pipeline (Mixin, coremods, access
            # transformers) in .nitro/classcache and reuses it on later launches while mods and configs are unchanged.
            # It is off because it cannot be shown safe in general: mixin plugins decide what to patch while classes go
            # through the pipeline, some keep state between those decisions, and a class served from the cache never
            # goes through it, so the cache cannot vouch for what such a plugin would have done. The time it saves is
            # small, a few seconds. Only turn it on to experiment, and delete
            # .nitro/classcache if anything looks off. (This replaces the old classCache key, which no longer does anything.)"""},
        new String[] {"pathfindThreads", "0", """
            # Moog's Paths computes its paths on max(2, cores/4) background threads that run at full load for minutes after
            # a world opens (each path step samples a full terrain-noise column), competing with chunk generation and the
            # server thread. A positive value caps that pool (paths still generate, later); 0 keeps the mod's default.
            # Suggested on a dedicated server with few cores: 1."""},
        new String[] {"compatFixes", "true", """
            # Load-order fixes between specific mods. Create Ore Excavation decides whether to register its KubeJS wrapper
            # for Create's ProcessingOutput from a flag its mod constructor sets, but KubeJS may run the plugin first
            # (mods construct in parallel), registering the wrapper twice and failing KubeJS ("Wrapper ... already exists").
            # The flag is derived from the mod list right before it is read.
            # Also faster startup scans: Moonlight's generated packs and color sets, Every Compat's name patterns, Resourceful
            # Lib's block outlines, ExtraSounds' sound list, the block models that Easy Anvils, Easy Magic, Visual Workbench and
            # Diagonal Blocks swap, and the Create submarine mod's glowing blocks. Same results."""},
        new String[] {"startupReport", "true", """
            # Print a phase timing summary (main menu, world load, JEI) to the log, plus one table at the end of
            # loading that lists every Nitro fix and whether it is active, with the reason when it is not."""},
        new String[] {"experimentalJeiSearchReuse", "false", """
            # Reuse a bounded set of normalized text during background JEI startup. Tooltip providers
            # and the index still run against the current world. Experimental until benchmarked."""},
        new String[] {"detailedDiagnostics", "false", """
            # Measure resource reload listeners and playable frame intervals. On clients, collect GC
            # pauses and post-GC heap usage using a small local Java Flight Recorder stream when available.
            # Off by default to keep instrumentation out of normal launches. Restart after changing it."""},
        new String[] {"strictVersions", "false", """
            # Every fix that patches another mod is checked twice: the target class must still have the fields and
            # methods the fix needs (a mismatch always skips the fix, which is what keeps Nitro from crashing on a
            # mod version it has not seen), and the mod's version is compared against the range Nitro was tested
            # against. With this off, a version outside that range still gets the fix as long as the class matches,
            # and Nitro logs that it is doing so. Turn it on to only ever run fixes on tested versions."""},
        new String[] {"startupProfiler", "true", """
            # Sample the loading threads a few times a second during launch and report which mods the time went to,
            # including time spent waiting on the network. Costs well under a percent of launch and tells you what is
            # slow that Nitro cannot fix. Reported once when loading completes, alongside the fix table."""},
        new String[] {"autoAttachAgent", "true", """
            # Load the embedded Nitro agent automatically during startup when Java permits dynamic attach.
            # Set false to disable automatic attach. An explicit -javaagent still works."""},
        new String[] {"agentNotice", "true", """
            # Offer agent setup on the main menu when automatic attach is off or Java blocks it.
            # Choosing "Don't show again" turns this notice off."""},
        new String[] {"jeiVersions", DEFAULT_JEI_VERSIONS, """
            # JEI version range the asynchronous startup applies to, as a maven range. The async startup re-implements
            # JEI's own start method, so it is tied to JEI's internals rather than to its public API; the default covers
            # JEI 19.53 through 19.70.0.469. Nitro also checks JEI's layout before taking the startup over.
            # Widening the range opts into versions whose startup behavior may have changed."""}
    );

    private static void upgradeRetiredDefaults(Path file, Properties p) throws IOException {
        for (Map.Entry<String, List<String>> retired : RETIRED_DEFAULTS.entrySet()) {
            String key = retired.getKey();
            String value = p.getProperty(key);
            if (value != null && retired.getValue().contains(value.trim())) {
                String current = defaultOf(key);
                p.setProperty(key, current);
                replaceKey(file, key, current);
            }
        }
    }

    private static String defaultOf(String key) {
        for (String[] e : ENTRIES) {
            if (e[0].equals(key)) {
                return e[1];
            }
        }
        throw new IllegalArgumentException(key);
    }

    /**
     * Changes one key in the config file in place, keeping every other line and comment as it is.
     * The in-memory settings are not reloaded; the change applies from the next launch.
     */
    public static void save(Path gameDir, String key, String value) throws IOException {
        save(gameDir, Map.of(key, value));
    }

    /** Save a group of changes in one write. The active launch keeps its original settings. */
    public static synchronized void save(Path gameDir, Map<String, String> changes) throws IOException {
        if (changes.isEmpty()) {
            return;
        }
        Path file = gameDir.resolve("config").resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) {
            writeDefaults(file);
        }
        List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.ISO_8859_1));
        Set<String> written = new LinkedHashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String trimmed = line.stripLeading();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
                continue;
            }
            int end = i + 1;
            while (end < lines.size() && continued(lines.get(end - 1))) {
                end++;
            }
            Properties entry = new Properties();
            try {
                entry.load(new StringReader(String.join("\n", lines.subList(i, end))));
            } catch (IllegalArgumentException malformed) {
                i = end - 1;
                continue;
            }
            String key = entry.stringPropertyNames().stream().findFirst().orElse(null);
            if (key != null && changes.containsKey(key)) {
                lines.subList(i + 1, end).clear();
                lines.set(i, key + "=" + changes.get(key));
                written.add(key);
            } else {
                i = end - 1;
            }
        }
        changes.forEach((key, value) -> {
            if (!written.contains(key)) {
                lines.add(key + "=" + value);
            }
        });
        Path pending = Files.createTempFile(file.getParent(), "nitro-config-", ".tmp");
        try {
            Files.write(pending, lines, StandardCharsets.ISO_8859_1);
            try {
                Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    private static boolean continued(String line) {
        int i = line.length();
        while (i > 0 && line.charAt(i - 1) == '\\') {
            i--;
        }
        return ((line.length() - i) & 1) != 0;
    }

    /** Read a fresh copy for the config screen so reopened screens show pending changes. */
    public static synchronized Properties readSaved(Path gameDir) throws IOException {
        Properties result = new Properties();
        Path file = gameDir.resolve("config").resolve(FILE_NAME);
        if (Files.isRegularFile(file)) {
            try (InputStream stream = Files.newInputStream(file)) {
                result.load(stream);
            }
        }
        return result;
    }

    private static void replaceKey(Path file, String key, String value) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
        boolean found = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.startsWith(key + "=") || line.startsWith(key + " =")) {
                lines.set(i, key + "=" + value);
                found = true;
            }
        }
        if (!found) {
            lines.add(key + "=" + value);
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    /** Up to 1.5.0 one option's description was written without its #, so that it read as two more options. */
    private static void commentOutNotes(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        String fixed = text.replaceAll("(?m)^(?=Reuse a bounded set of normalized text|and the index still run against)", "# ");
        if (!fixed.equals(text)) {
            Files.writeString(file, fixed, StandardCharsets.UTF_8);
        }
    }

    private static void writeDefaults(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        StringBuilder sb = new StringBuilder();
        sb.append("# Nitro - high mod-count performance fixes.\n");
        sb.append("# Every option is true/false unless stated otherwise. Delete this file to restore defaults.\n");
        for (String[] e : ENTRIES) {
            sb.append('\n').append(e[2]).append('\n').append(e[0]).append('=').append(e[1]).append('\n');
        }
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void appendMissing(Path file, Properties p) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (String[] e : ENTRIES) {
            if (!p.containsKey(e[0])) {
                sb.append('\n').append(e[2]).append('\n').append(e[0]).append('=').append(e[1]).append('\n');
            }
        }
        if (sb.length() > 0) {
            Files.write(file, sb.toString().getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        }
    }

    private boolean bool(Properties p, String key, boolean def) {
        String v = raw(p, key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private int integer(Properties p, String key, int def) {
        String v = raw(p, key);
        if (v == null) {
            return def;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}

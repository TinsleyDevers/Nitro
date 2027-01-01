package com.tinsl.nitro.compat;

import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides whether a fix that patches another mod may be applied, and records why when it may not.
 *
 * Nitro's fixes reach into other mods' private fields and methods. Presence of the mod is not
 * enough: a mod that renames a field Nitro shadows makes the mixin fail to apply, and a failed
 * shadow is a hard error that takes the game down. So every such fix declares the members it needs,
 * and they are checked against the class as it actually sits in the installed jar, before Mixin
 * ever looks at it. A mismatch skips the fix and logs one line; the game still starts, just without
 * that fix.
 *
 * A version range is declared as well, but it is advisory by default: the shape check is what
 * prevents crashes, and refusing to help on a version that is only untested (rather than
 * incompatible) would make Nitro useless on any pack that is not the one it was written on. Fixes
 * whose correctness depends on behaviour rather than on class shape (the JEI startup, which
 * re-implements a method, and MEGA Cells, whose recipe semantics matter) mark their range as hard
 * and are skipped outside it. Setting strictVersions=true makes every range hard.
 */
public final class ModTargets {
    private static final Logger LOGGER = LogManager.getLogger("Nitro");

    /** Outcome of asking whether a fix may be applied. */
    public enum State {
        ACTIVE("active"),
        ACTIVE_UNTESTED("active, untested version"),
        OFF_CONFIG("off in config"),
        OFF_ABSENT("mod not installed"),
        OFF_SHAPE("mod changed, fix does not fit"),
        OFF_VERSION("untested mod version"),
        OFF_CONFLICT("another mod does this");

        public final String label;

        State(String label) {
            this.label = label;
        }
    }

    /** A decision plus the detail that explains it, for the log and the startup table. */
    public record Decision(State state, String detail) {
        public boolean active() {
            return state == State.ACTIVE || state == State.ACTIVE_UNTESTED;
        }
    }

    /**
     * What one fix needs from the mod it patches.
     *
     * @param modId    the mod that owns the class
     * @param className the class the mixin targets
     * @param versions  maven range of versions the fix was tested against
     * @param hardRange true when a version outside the range must skip the fix even in non-strict mode
     * @param fields    field names the fix shadows or accesses
     * @param methods   method names the fix injects into or shadows
     */
    private record Target(String modId, String className, String versions, boolean hardRange,
                          List<String> fields, List<String> methods) {}

    private static Target soft(String modId, String className, String versions, List<String> fields, List<String> methods) {
        return new Target(modId, className, versions, false, fields, methods);
    }

    private static Target hard(String modId, String className, String versions, List<String> fields, List<String> methods) {
        return new Target(modId, className, versions, true, fields, methods);
    }

    private static final List<String> NONE = List.of();

    /** Moonlight's mod version carries the Minecraft version in front of its own ("1.21.1-3.7.0"). */
    private static final String MOONLIGHT = "[1.21.1-3.5,1.21.2)";

    /**
     * Every fix that touches another mod, with the versions it was tested against on a 1017 mod
     * 1.21.1 pack and the members it needs to still exist.
     */
    private static final Map<String, Target> TARGETS = new LinkedHashMap<>();

    static {
        TARGETS.put("jaopca", soft("jaopca", "thelm.jaopca.client.models.ModelHandler", "[5.0,6.0)",
            List.of("BLOCK_MODEL_REMAPS", "ITEM_MODEL_REMAPS", "BLOCK_MODEL_REMAPS_REVERSE", "ITEM_MODEL_REMAPS_REVERSE"),
            List.of("remapModels")));

        TARGETS.put("modernfix.attributes", soft("modernfix", "org.embeddedt.modernfix.entity.AttributeInstanceTemplates$1",
            "[5.20,6.0)", NONE, List.of("hashCode")));
        TARGETS.put("modernfix.modelCache", soft("modernfix", "org.embeddedt.modernfix.neoforge.dynresources.ModelBakeEventHelper",
            "[5.20,6.0)", List.of("topLevelModelLocations", "namespacesWithModels"), List.of("<init>")));
        TARGETS.put("modernfix.variantNames", hard("modernfix",
            "org.embeddedt.modernfix.neoforge.dynresources.ModelLocationBuilder", "[5.27.27+mc1.21.1]",
            NONE, List.of("generateForBlock")));
        TARGETS.put("modernfix.modelVisibility", soft("modernfix", "org.embeddedt.modernfix.neoforge.dynresources.ModelBakeEventHelper",
            "[5.20,6.0)", NONE, List.of("wrapRegistry")));
        TARGETS.put("modernfix.visibilityIndex", soft("modernfix", "org.embeddedt.modernfix.neoforge.dynresources.ModelBakeEventHelper",
            "[5.20,6.0)", NONE, List.of("wrapRegistry", "computeVisibleModIds")));

        TARGETS.put("farmersdelight", soft("farmersdelight", "vectorwing.farmersdelight.common.crafting.ingredient.ItemAbilityIngredient",
            "[1.3,2.0)", List.of("itemAbility", "itemStacks"), List.of("dissolve")));

        TARGETS.put("moonlight.fastSearch", soft("moonlight", "net.mehvahdjukaar.moonlight.api.resources.pack.FastSearchPathPackResources",
            MOONLIGHT, List.of("root", "packType"), List.of("getResource", "listResources")));
        TARGETS.put("moonlight.cachedAccessor", soft("moonlight", "net.mehvahdjukaar.moonlight.api.resources.pack.AbstractCachedEditableResources",
            MOONLIGHT, List.of("path", "packType"), NONE));
        TARGETS.put("moonlight.cacheWrite", soft("moonlight", "net.mehvahdjukaar.moonlight.api.resources.pack.CachePathPackResources",
            MOONLIGHT, NONE, List.of("addResource", "clearAllResources")));

        TARGETS.put("elysium", soft("elysium_api", "net.jadenxgamer.elysium_api.impl.client.conditional_resource.ConditionalAssetsHelper",
            "[2.0,3.0)", NONE, List.of("isAssetHidden")));
        TARGETS.put("hexerei", soft("hexerei", "net.joefoxe.hexerei.data.recipes.WoodcutterRecipes",
            "[0.5,1.0)", NONE, List.of("createRecipes")));
        TARGETS.put("relics", soft("relics", "it.hurts.sskirillss.relics.init.RelicsCreativeTabs",
            "[0.12,1.0)", NONE, List.of("fillCreativeTabs")));
        // The second insertion call in the method is singled out by position, so other versions are left alone.
        TARGETS.put("everycomp.entries", hard("everycomp", "net.mehvahdjukaar.every_compat.api.AbstractSimpleEntrySet",
            "[1.21-2.11,1.21-2.12)", NONE, List.of("registerItemsToExistingTabs", "getTab")));
        TARGETS.put("everycomp.tabs", hard("everycomp", "net.mehvahdjukaar.every_compat.EveryCompat",
            "[1.21-2.11,1.21-2.12)", NONE, List.of("registerItemsToTabs", "forAllModules")));
        TARGETS.put("everycomp.modules", soft("everycomp", "net.mehvahdjukaar.every_compat.api.CompatModule",
            "[1.21-2.11,1.21-2.12)", NONE, List.of("getDedicatedTab")));
        TARGETS.put("moonlight.tabEvent", soft("moonlight",
            "net.mehvahdjukaar.moonlight.api.platform.platform.RegHelperImpl$ItemToTabEventImpl", MOONLIGHT, List.of("event"), NONE));
        TARGETS.put("computercraft.tabs", soft("computercraft", "dan200.computercraft.shared.CommonHooks",
            "[1.113,2.0)", NONE, List.of("onServerStarted")));
        TARGETS.put("computercraft.itemGroups", soft("computercraft", "dan200.computercraft.shared.details.ItemDetails",
            "[1.113,2.0)", NONE, List.of("getItemGroups")));
        TARGETS.put("composter", hard("composter_compat", "com.fdimo.compostercompat.CommonClass",
            "[2.0,2.1)", List.of("COMPOSTER_CACHE"), List.of("populateComposterCache", "getRecipeResult", "isMeatLike", "matchesAnyKeyword",
            "rebuildComposterMap", "getCompostChance", "setCompostChance", "removeCompostChance")));
        TARGETS.put("sawmill.save", hard("sawmill", "net.mehvahdjukaar.sawmill.SawmillRecipeGenerator",
            "[1.21-1.9,1.21-2.0)", NONE, List.of("saveRecipesToPack")));
        TARGETS.put("sawmill.costs", hard("sawmill", "net.mehvahdjukaar.sawmill.SawmillRecipeGenerator",
            "[1.21-1.9,1.21-2.0)", NONE, List.of("createIngredientList", "removeUnNeded", "getIngItems", "getPrimitiveCostRecursive")));
        TARGETS.put("kubejs.recipes", hard("kubejs", "dev.latvian.mods.kubejs.recipe.RecipesKubeEvent",
            "[2101.7,2101.8)", List.of("originalRecipes", "takenIds"), List.of("discoverRecipes", "parseOriginalRecipe", "getRecipeFunction")));
        TARGETS.put("chiselsandbits.blocks", soft("scena",
            "com.communi.suggestu.scena.forge.platform.registry.delegates.ForgeRegistryPlatformDelegate",
            "[21.1,21.2)", List.of("delegate"), List.of("getValues")));
        TARGETS.put("resourcefullib.outlines", soft("resourcefullib", "com.teamresourceful.resourcefullib.client.highlights.HighlightHandler",
            "[3.0,3.1)", List.of("STATE_CACHE", "BOX_CACHE"), List.of("apply", "onBlockHighlight")));
        TARGETS.put("framedblocks.rotators", soft("framedblocks", "xfacthd.framedblocks.common.data.camo.block.rotator.BlockCamoRotators",
            "[10.6,10.7)", List.of("ROTATORS"), List.of("reloadSync", "addIfPropPresent")));
        TARGETS.put("fieldguide.search", hard("fieldguide", "com.evandev.fieldguide.server.ServerFieldGuideManager",
            "[1.23,1.24)", List.of("resolvedCategoryEntries", "canonicalIdCache"), List.of("resolveAllCategories", "findCanonicalEntryId")));
        TARGETS.put("sawmill.order", hard("sawmill", "net.mehvahdjukaar.sawmill.RecipeSorter",
            "[1.21-1.9,1.21-2.0)", NONE, List.of("sendOrderToClient", "refreshIfNeeded", "sort")));
        TARGETS.put("create.recipes", hard("create", "com.simibubi.create.foundation.data.RuntimeDataGenerator",
            "[6.0,6.1)", NONE, List.of("cuttingRecipes")));
        TARGETS.put("zeta.crawl", soft("zeta", "org.violetmoon.zeta.util.handler.RecipeCrawlHandler",
            "[1.1,1.2)", List.of("needsCrawl"), List.of("digest", "clear", "onTick", "fire")));
        TARGETS.put("everycomp.patterns", soft("everycomp", "net.mehvahdjukaar.every_compat.misc.HardcodedBlockType$PendingBlockInfo",
            "[1.21-2.11,1.21-2.12)", NONE, List.of("isForSupportedModId", "isForBlockName")));
        TARGETS.put("moonlight.pool", soft("moonlight", "net.mehvahdjukaar.moonlight.api.resources.pack.DynamicResourcesProvider",
            MOONLIGHT, List.of("EXECUTOR_SERVICE"), List.of("reload", "runGenerationPipeline")));
        TARGETS.put("moonlight.together", soft("moonlight", "net.mehvahdjukaar.moonlight.core.pack.DynamicResourcesInternals",
            MOONLIGHT, NONE, List.of("lambda$init$2")));
        TARGETS.put("moonlight.tags", soft("moonlight", "net.mehvahdjukaar.moonlight.api.resources.pack.ResourceSink",
            MOONLIGHT, List.of("tags"), List.of("addTag", "acceptSinks")));
        TARGETS.put("moonlight.colors", soft("moonlight", "net.mehvahdjukaar.moonlight.core.set.BlocksColorInternal",
            MOONLIGHT, NONE, List.of("scanRegistryAndDetectSets")));
        TARGETS.put("moonlight.text", soft("moonlight", "net.mehvahdjukaar.moonlight.api.resources.BlockTypeResTransformer",
            MOONLIGHT, NONE, List.of("replaceFullGenericType")));
        TARGETS.put("everycomp.generation", hard("everycomp", "net.mehvahdjukaar.every_compat.dynamicpack.ClientDynamicResourcesHandler",
            "[1.21-2.11,1.21-2.12)", NONE, List.of("regenerateDynamicAssets")));
        TARGETS.put("fancymenu.intro", soft("fancymenu", "de.keksuccino.fancymenu.util.resource.ResourceHandler",
            "[3.7,3.10)", List.of("resources"), List.of("releaseAll")));
        TARGETS.put("vortex.glow", hard("create_submarine", "com.maxenonyme.vortexengine.light.GlowDefinitions",
            "[3.4,3.5)", NONE, List.of("apply", "automatic")));
        TARGETS.put("iris.loading", soft("iris", "net.irisshaders.iris.pipeline.transform.TransformPatcher",
            "[1.8,1.9)", NONE, List.of("transform")));
        TARGETS.put("sable", soft("sable", "dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertiesDefinitionLoader",
            "[2.0,3.0)", NONE, List.of("apply", "applyAll", "applyToBlocks")));
        TARGETS.put("sable.packet", soft("sable", "dev.ryanhcode.sable.network.packets.tcp.ClientboundPhysicsPropertyPacket",
            "[2.0,3.0)", NONE, List.of("handle")));
        TARGETS.put("iris.shadows", hard("iris", "net.irisshaders.iris.shadows.ShadowRenderer",
            "[1.8,1.9)", List.of("packHasVoxelization"), List.of("createShadowModelView", "createShadowFrustum", "renderShadows")));
        TARGETS.put("iris.pipeline", hard("iris", "net.irisshaders.iris.pipeline.PipelineManager",
            "[1.8,1.9)", List.of("pipelinesPerDimension"), List.of("preparePipeline", "destroyPipeline")));
        TARGETS.put("extrasounds", soft("extrasounds", "dev.arbor.extrasoundsnext.mapping.SoundPackLoader", "[1.5,2.0)",
            List.of("CACHE_PATH_FILE"), List.of("init")));
        TARGETS.put("moreculling", soft("moreculling", "", "[1.0,2.0)", NONE, NONE));
        TARGETS.put("athena", soft("athena", "earth.terrarium.athena.impl.loading.AthenaResourceLoader", "[4.0,5.0)",
            NONE, List.of("getData", "setGetter", "reload")));
        TARGETS.put("puzzleslib", soft("puzzleslib", "fuzs.puzzleslib.neoforge.impl.client.event.NeoForgeClientEventInvokers",
            "[21.1,21.2)", NONE, List.of("getTopLevelModelLocations")));
        for (String mod : List.of("easyanvils", "easymagic", "visualworkbench")) {
            TARGETS.put(mod + ".models", hard(mod, "fuzs." + mod + ".client.handler.BlockModelHandler", "[21.1,21.2)",
                List.of("MODEL_LOCATIONS"), List.of("onModifyUnbakedModel")));
        }
        TARGETS.put("diagonalblocks.models", hard("diagonalblocks", "fuzs.diagonalblocks.client.handler.DiagonalModelHandler",
            "[21.1,21.2)", List.of("BASE_BLOCKS_BY_DIAGONAL_LOCATION"), List.of("onModifyUnbakedModel")));
        TARGETS.put("snowrealmagic.modelMetadata", hard("snowrealmagic", "snownee.snow.util.ClientProxy",
            "[12.2.5+neoforge]", NONE, List.of("lambda$onInitializeClient$5")));
        TARGETS.put("c2me", soft("c2me_fixes_worldgen_threading_issues",
            "com.ishland.c2me.fixes.worldgen.threading_issues.common.CheckedThreadLocalRandom", "[0.3,1.0)",
            NONE, List.of("handleNotOwner")));
        TARGETS.put("createoreexcavation", soft("createoreexcavation", "com.tom.createores.kubejs.KubeJSExcavation",
            "[1.6,2.0)", NONE, List.of("registerTypeWrappers")));
        TARGETS.put("moogs", soft("moogs_paths", "com.finndog.moogs_paths.world.deferred.PathfindWorker",
            "[1.0,2.0)", NONE, List.of("start")));
        TARGETS.put("watermedia", soft("watermedia", "org.watermedia.api.media.MediaAPI",
            "[3.0,4.0)", NONE, List.of("start", "startFFmpeg", "createPlayer", "ffmpegLoaded", "ffmpegError", "release")));

        TARGETS.put("furnitureMaterials", hard("immersive_furniture",
            "net.conczin.immersive_furniture.client.model.MaterialRegistry", "[0.4.1+1.21.1]",
            List.of("materials"), List.of("sync")));
        TARGETS.put("thrusterModels", hard("createthrusters",
            "com.rieno.gadgetsandgizmos.neoforge.client.CTClientRenderers", "[2.0-pre-release-4]",
            NONE, List.of("modifyBakingResult")));

        TARGETS.put("industrialModels", hard("industrialforegoing",
            "com.buuz135.industrial.module.ModuleTransportStorage", "[1.21-3.6.39]",
            NONE, List.of("modifyBakingResult")));
        TARGETS.put("displayDelightModels", hard("displaydelight", "com.jkvin114.displaydelight.client.renderer.ClientEvents",
            "[1.7.0]", NONE, List.of("onModifyBakingResult")));
        TARGETS.put("trmtModels", hard("trmt", "milkucha.trmt.client.TRMTNeoForgeClient", "[0.5.1-1.21.1-neoforge]",
            NONE, List.of("onModifyBakingResult")));

        // Behaviour-bound, not just shape-bound: the recipe pairing semantics are what is being changed.
        TARGETS.put("megacells", hard("megacells", "gripe._90.megacells.misc.CompressionService", "[4.11,4.12)",
            NONE, List.of("loadRecipes", "isIrreversible")));
        // The async startup re-implements JeiStarter.start(), so it is tied to that method's contents.
        // The range comes from config (jeiVersions) so a user can widen it without a Nitro release.
        // Every field and method the JeiStarter accessor reaches, so a widened jeiVersions can at worst
        // switch async JEI off, never fail a mixin.
        TARGETS.put("jei", hard("jei", "mezz.jei.library.startup.JeiStarter", null,
            List.of("running", "data", "plugins", "vanillaPlugin", "modIdFormatConfig", "colorNameConfig",
                "recipeCategorySortingConfig", "stopCallbacks", "jeiClientConfigs"),
            List.of("start", "stop", "verifyClientRecipes")));
        TARGETS.put("jei.errorUtil", soft("jei", "mezz.jei.common.util.ErrorUtil", null, NONE, List.of("assertMainThread")));
    }

    /** Mods that already do what one of Nitro's optional fixes does; Nitro stands down for them. */
    private static final Map<String, String> CONFLICTS = Map.of(
        "parallelRecipes", "fastsuite",
        // Just Enough Threads cancels JeiStarter.start() and runs its own asynchronous startup, the
        // same takeover Nitro's async JEI does. Two of those on one method cannot both be right.
        "asyncJei", "justenoughthreads");

    private static final Map<String, Decision> DECISIONS = Collections.synchronizedMap(new LinkedHashMap<>());
    private static final Map<String, Set<String>[]> SHAPES = new java.util.HashMap<>();

    private static volatile boolean strictVersions;
    private static volatile String jeiRange = com.tinsl.nitro.common.NitroSettings.DEFAULT_JEI_VERSIONS;

    private ModTargets() {}

    /** Called once from the mixin plugin, before any check. */
    public static void configure(boolean strict, String jeiVersionRange) {
        strictVersions = strict;
        if (jeiVersionRange != null && !jeiVersionRange.isBlank()) {
            jeiRange = jeiVersionRange.trim();
        }
    }

    public static boolean present(String modId) {
        return FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById(modId) != null;
    }

    /** Version of an installed mod, or null when it is not installed or declares no version. */
    public static ArtifactVersion version(String modId) {
        ModFileInfo file = FMLLoader.getLoadingModList() == null ? null : FMLLoader.getLoadingModList().getModFileById(modId);
        if (file == null) {
            return null;
        }
        for (IModInfo mod : file.getMods()) {
            if (mod.getModId().equals(modId)) {
                return mod.getVersion();
            }
        }
        return null;
    }

    /**
     * Whether the fix registered under {@code group} may be applied. Enabled is the caller's own
     * config check, so a group that is off in the config never pays for a class read.
     */
    public static Decision check(String group, boolean enabledInConfig) {
        Decision cached = DECISIONS.get(group);
        if (cached != null) {
            return cached;
        }
        Decision decision = decide(group, enabledInConfig);
        DECISIONS.put(group, decision);
        log(group, decision);
        return decision;
    }

    private static Decision decide(String group, boolean enabledInConfig) {
        Target target = TARGETS.get(group);
        if (target == null) {
            return new Decision(enabledInConfig ? State.ACTIVE : State.OFF_CONFIG, "");
        }
        // Absence is checked first so the report does not say "off in config" about a fix for a mod
        // that is not even installed, which reads as if turning the setting on would do something.
        if (!present(target.modId())) {
            return new Decision(State.OFF_ABSENT, target.modId());
        }
        if (!enabledInConfig) {
            return new Decision(State.OFF_CONFIG, "");
        }
        ArtifactVersion installed = version(target.modId());
        String shown = target.modId() + " " + (installed == null ? "?" : installed);

        if (!target.className().isEmpty()) {
            String missing = missingMembers(target);
            if (missing != null) {
                return new Decision(State.OFF_SHAPE, shown + " has no " + missing);
            }
        }

        String range = "jei".equals(group) ? jeiRange : target.versions();
        if (range == null || installed == null) {
            return new Decision(State.ACTIVE, shown);
        }
        Boolean inRange = inRange(installed, range);
        if (inRange == null) {
            // Unparseable range or version: the shape check already passed, so let it run.
            return new Decision(State.ACTIVE, shown);
        }
        if (inRange) {
            return new Decision(State.ACTIVE, shown);
        }
        if (target.hardRange() || strictVersions) {
            return new Decision(State.OFF_VERSION, shown + ", tested " + range);
        }
        return new Decision(State.ACTIVE_UNTESTED, shown + ", tested " + range);
    }

    /**
     * @return a description of the first member the fix needs and the installed class does not have,
     *         or null when everything is there (or the class could not be read, in which case the
     *         fix is left to Mixin, whose own failure mode is the one this check exists to avoid but
     *         which is still better than switching a fix off because a jar layout was unexpected).
     */
    private static String missingMembers(Target target) {
        Set<String>[] shape = shape(target.modId(), target.className());
        if (shape == null) {
            return null;
        }
        for (String field : target.fields()) {
            if (!shape[0].contains(field)) {
                return "field " + field;
            }
        }
        for (String method : target.methods()) {
            if (!shape[1].contains(method)) {
                return "method " + method;
            }
        }
        return null;
    }

    /** Field names and method names of a class, read straight out of the installed mod jar. */
    @SuppressWarnings("unchecked")
    private static Set<String>[] shape(String modId, String className) {
        String key = modId + "/" + className;
        synchronized (SHAPES) {
            if (SHAPES.containsKey(key)) {
                return SHAPES.get(key);
            }
        }
        Set<String>[] shape = readShape(modId, className);
        synchronized (SHAPES) {
            SHAPES.put(key, shape);
        }
        return shape;
    }

    @SuppressWarnings("unchecked")
    private static Set<String>[] readShape(String modId, String className) {
        try {
            ModFileInfo file = FMLLoader.getLoadingModList().getModFileById(modId);
            if (file == null) {
                return null;
            }
            Path path = file.getFile().findResource(className.replace('.', '/') + ".class");
            if (path == null || !Files.isRegularFile(path)) {
                return null;
            }
            Set<String> fields = new HashSet<>();
            Set<String> methods = new HashSet<>();
            ClassReader reader = new ClassReader(Files.readAllBytes(path));
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    fields.add(name);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    methods.add(name);
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return new Set[] {fields, methods};
        } catch (Throwable t) {
            LOGGER.debug("Nitro: could not read {} from {} to verify it: {}", className, modId, t.toString());
            return null;
        }
    }

    /** @return null when the range or the version cannot be understood. */
    private static Boolean inRange(ArtifactVersion version, String range) {
        try {
            return VersionRange.createFromVersionSpec(range).containsVersion(version);
        } catch (Throwable t) {
            return null;
        }
    }

    /** A mod that makes one of Nitro's optional fixes redundant, or null when there is none. */
    public static String conflictFor(String feature) {
        String other = CONFLICTS.get(feature);
        return other != null && present(other) ? other : null;
    }

    /** Records a decision made outside this class so it shows up in the startup table. */
    public static void record(String feature, State state, String detail) {
        DECISIONS.putIfAbsent(feature, new Decision(state, detail));
    }

    public static Map<String, Decision> decisions() {
        synchronized (DECISIONS) {
            return new LinkedHashMap<>(DECISIONS);
        }
    }

    private static void log(String group, Decision decision) {
        switch (decision.state()) {
            case OFF_SHAPE -> LOGGER.warn("Nitro: {} fix skipped, {}. The mod changed since this Nitro build; "
                + "the game is fine, that one fix is not applied.", group, decision.detail());
            case OFF_VERSION -> {
                if (TARGETS.get(group).hardRange()) {
                    LOGGER.info("Nitro: {} fix skipped ({}). This fix requires a supported mod version.", group, decision.detail());
                } else {
                    LOGGER.info("Nitro: {} fix skipped ({}). Set strictVersions=false in config/nitro.properties "
                        + "to allow untested versions.", group, decision.detail());
                }
            }
            case ACTIVE_UNTESTED -> LOGGER.info("Nitro: {} fix applied to an untested version ({}). "
                + "The class still has everything the fix needs.", group, decision.detail());
            default -> LOGGER.debug("Nitro: {} fix {} {}", group, decision.state().label, decision.detail());
        }
    }
}

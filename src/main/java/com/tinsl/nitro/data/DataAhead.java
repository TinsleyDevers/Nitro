package com.tinsl.nitro.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Reads tags, recipes, advancements and loot tables of a world ahead of time. The game starts on them only after
 * the biomes and structures, each kind on one thread, and looks through all packs once for every folder.
 */
public final class DataAhead {
    private static final List<String> ONE_FILE_EACH = List.of("recipe", "advancement", "loot_table", "predicate", "item_modifier");
    private static final List<String> FILES_OF_ALL_PACKS = List.of("tags", "data_maps");
    private static final Comparator<ResourceLocation> BY_PATH =
        Comparator.comparing(ResourceLocation::getPath).thenComparing(ResourceLocation::getNamespace);
    private static final int AT_ONCE = 64;
    private static final Gson GSON = new Gson();

    private static volatile DataAhead current;

    private final ResourceManager packs;
    private final Map<String, CompletableFuture<NavigableMap<ResourceLocation, Resource>>> files = new HashMap<>();
    private final Map<String, CompletableFuture<NavigableMap<ResourceLocation, List<Resource>>>> stacks = new HashMap<>();
    private final Map<Resource, Parsed> parsed = new ConcurrentHashMap<>();

    private DataAhead(ResourceManager packs) {
        this.packs = packs;
        for (String folder : ONE_FILE_EACH) {
            files.put(folder, CompletableFuture.supplyAsync(() -> {
                NavigableMap<ResourceLocation, Resource> found = sorted(packs.listResources(folder, DataAhead::isJson));
                parse(found.values(), false);
                return found;
            }, Util.backgroundExecutor()));
        }
        for (String folder : FILES_OF_ALL_PACKS) {
            stacks.put(folder, CompletableFuture.supplyAsync(() -> {
                NavigableMap<ResourceLocation, List<Resource>> found = sorted(packs.listResourceStacks(folder, DataAhead::isJson));
                parse(found.values().stream().flatMap(List::stream).collect(Collectors.toList()), true);
                return found;
            }, Util.backgroundExecutor()));
        }
    }

    public static synchronized void start(ResourceManager packs) {
        if (current == null || current.packs != packs) {
            current = new DataAhead(packs);
        }
    }

    public static synchronized void done(ResourceManager packs) {
        if (current != null && current.packs == packs) {
            current = null;
        }
    }

    /** @return what the packs have in a folder, null if nobody looked */
    public static Map<ResourceLocation, Resource> files(ResourceManager packs, String folder) {
        DataAhead ahead = current;
        return ahead == null || ahead.packs != packs ? null : within(ahead.files, folder);
    }

    public static Map<ResourceLocation, List<Resource>> stacks(ResourceManager packs, String folder) {
        DataAhead ahead = current;
        return ahead == null || ahead.packs != packs ? null : within(ahead.stacks, folder);
    }

    /** @return a reader that only {@link #json} can read, null if the file has to be read the usual way */
    public static ParsedReader open(Resource resource) {
        DataAhead ahead = current;
        Parsed file = ahead == null ? null : ahead.parsed.remove(resource);
        JsonElement json = file == null ? null : file.read();
        return json == null ? null : new ParsedReader(json);
    }

    public static JsonElement json(Reader reader) {
        return reader instanceof ParsedReader parsed ? parsed.json : null;
    }

    private static boolean isJson(ResourceLocation file) {
        return file.getPath().endsWith(".json");
    }

    static <T> NavigableMap<ResourceLocation, T> sorted(Map<ResourceLocation, T> found) {
        NavigableMap<ResourceLocation, T> sorted = new TreeMap<>(BY_PATH);
        sorted.putAll(found);
        return sorted;
    }

    private static <T> Map<ResourceLocation, T> within(Map<String, CompletableFuture<NavigableMap<ResourceLocation, T>>> kinds, String folder) {
        int end = folder.indexOf('/');
        CompletableFuture<NavigableMap<ResourceLocation, T>> found = kinds.get(end < 0 ? folder : folder.substring(0, end));
        if (found == null) {
            return null;
        }
        try {
            return below(found.join(), folder);
        } catch (CompletionException e) {
            return null; // the game runs into the same problem and reports it
        }
    }

    static <T> NavigableMap<ResourceLocation, T> below(NavigableMap<ResourceLocation, T> files, String folder) {
        // '0' comes right after '/'
        return sorted(files.subMap(ResourceLocation.withDefaultNamespace(folder + "/"), true,
            ResourceLocation.withDefaultNamespace(folder + "0"), false));
    }

    private void parse(Collection<Resource> resources, boolean lenient) {
        List<Parsed> batch = new ArrayList<>(AT_ONCE);
        List<List<Parsed>> batches = new ArrayList<>();
        for (Resource resource : resources) {
            Parsed file = new Parsed(resource, lenient);
            parsed.put(resource, file);
            batch.add(file);
            if (batch.size() == AT_ONCE) {
                batches.add(batch);
                batch = new ArrayList<>(AT_ONCE);
            }
        }
        batches.add(batch);
        for (List<Parsed> files : batches) {
            Util.backgroundExecutor().execute(() -> files.forEach(Parsed::read));
        }
    }

    /** A file, parsed by whoever gets to it first: a helper or the loader that needs it. */
    private static final class Parsed {
        private final boolean lenient;
        private Resource resource;
        private JsonElement json;

        Parsed(Resource resource, boolean lenient) {
            this.resource = resource;
            this.lenient = lenient;
        }

        /** @return null if the file is broken, which the loader finds out again and reports */
        synchronized JsonElement read() {
            if (resource != null) {
                try (Reader reader = resource.openAsReader()) {
                    json = lenient ? JsonParser.parseReader(reader) : GsonHelper.fromJson(GSON, reader, JsonElement.class);
                } catch (IOException | RuntimeException e) {
                    json = null;
                }
                resource = null;
            }
            return json;
        }
    }
}

package com.tinsl.nitro.data;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DataAheadTest {
    private static final List<String> FILES = List.of("minecraft:tags/item/a.json", "zoo:tags/item/a.json", "a:tags/item/sub/b.json",
        "a:tags/items/old.json", "a:tags/item.json", "a:tags/item-x/c.json", "a:tags/block/a.json", "b:tags/worldgen/biome/d.json", "a:tags/item0/e.json");

    private static NavigableMap<ResourceLocation, String> files() {
        Map<ResourceLocation, String> files = new HashMap<>();
        FILES.forEach(file -> files.put(ResourceLocation.parse(file), file));
        return DataAhead.sorted(files);
    }

    @Test
    void findsWhatAFolderHolds() {
        for (String folder : List.of("tags/item", "tags/block", "tags/worldgen/biome", "tags/worldgen", "tags", "tags/none")) {
            Map<ResourceLocation, String> expected = new TreeMap<>();
            files().forEach((file, name) -> {
                if (file.getPath().startsWith(folder + "/")) {
                    expected.put(file, name);
                }
            });
            assertEquals(new ArrayList<>(expected.values()), new ArrayList<>(DataAhead.below(files(), folder).values()), folder);
        }
        assertEquals(3, DataAhead.below(files(), "tags/item").size());
    }

    @Test
    void otherReadersAreReadAsUsual() {
        assertNull(DataAhead.json(new StringReader("{}")));
    }
}

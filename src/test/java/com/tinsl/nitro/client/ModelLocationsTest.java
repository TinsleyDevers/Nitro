package com.tinsl.nitro.client;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelLocationsTest {
    private static final List<String> FACING = List.of("facing=north", "facing=south", "facing=west", "facing=east");

    private static ModelResourceLocation model(String id, String variant) {
        return new ModelResourceLocation(ResourceLocation.parse(id), variant);
    }

    private static ModelLocations sample() {
        return new ModelLocations(
            List.of(ResourceLocation.parse("a:stone"), ResourceLocation.parse("b:gate")),
            List.of(ModelLocations.variants(List.of()), ModelLocations.variants(List.of(FACING, List.of("open=true", "open=false"), List.of("lit=true", "lit=false")))),
            Set.of(ResourceLocation.parse("a:stone"), ResourceLocation.parse("b:stick")));
    }

    @Test
    void listsEveryStateAndItemOnce() {
        ModelLocations models = sample();
        List<ModelResourceLocation> listed = new ArrayList<>();
        models.iterator().forEachRemaining(listed::add);
        assertEquals(1 + 16 + 2, listed.size());
        assertEquals(listed.size(), models.size());
        assertEquals(listed.size(), new HashSet<>(listed).size());
        assertTrue(listed.contains(model("a:stone", "")));
        assertTrue(listed.contains(model("b:gate", "facing=east,open=false,lit=true")));
        assertTrue(listed.contains(model("b:stick", "inventory")));
        for (ModelResourceLocation model : listed) {
            assertTrue(models.contains(model), model.toString());
        }
    }

    @Test
    void skipsTheOtherStatesOfABlockOnly() {
        ModelLocations.Groups models = sample().registered();
        List<ModelResourceLocation> listed = new ArrayList<>();
        while (models.hasNext()) {
            ModelResourceLocation model = models.next();
            listed.add(model);
            models.skipRestOf(ResourceLocation.parse("c:other"));
            models.skipRestOf(model.id());
        }
        assertEquals(4, listed.size());
        assertEquals(1, listed.stream().filter(model -> model.id().equals(ResourceLocation.parse("b:gate"))).count());
        assertTrue(listed.contains(model("a:stone", "inventory")));
        assertTrue(listed.contains(model("b:stick", "inventory")));
    }

    @Test
    void doesNotKnowOtherModels() {
        ModelLocations models = sample();
        assertFalse(models.contains(model("b:gate", "facing=east")));
        assertFalse(models.contains(model("b:gate", "inventory")));
        assertFalse(models.contains(model("a:stone", "facing=east")));
        assertFalse(models.contains(model("c:stone", "")));
        assertFalse(models.contains("a:stone"));
    }

    @Test
    void keepsWhatIsAdded() {
        ModelLocations models = sample();
        assertFalse(models.add(model("a:stone", "inventory")));
        assertTrue(models.add(model("a:loose", "standalone")));
        assertFalse(models.add(model("a:loose", "standalone")));
        assertEquals(20, models.size());
        assertEquals(Set.of(model("a:stone", ""), model("a:stone", "inventory"), model("a:loose", "standalone")), models.of(Set.of("a")));
        assertEquals(3, models.of(Set.of("a")).size());
        assertFalse(models.of(Set.of("a")).contains(model("b:stick", "inventory")));
    }
}

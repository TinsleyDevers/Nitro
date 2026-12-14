package com.tinsl.nitro.client;

import net.minecraft.client.resources.model.ModelResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ModelUniverseTest {
    @Test
    void completedReloadClearsOnlyItsOwnModelUniverse() {
        long first = ReloadGeneration.next();
        ModelUniverse.publish(new HashSet<>(), Set.of("first"));
        long second = ReloadGeneration.next();
        Set<ModelResourceLocation> locations = new HashSet<>();
        Set<String> namespaces = Set.of("second");
        ModelUniverse.publish(locations, namespaces);
        try {
            ModelUniverse.release(first);
            assertSame(locations, ModelUniverse.currentLocations());
            assertSame(namespaces, ModelUniverse.currentNamespaces());
        } finally {
            ModelUniverse.release(second);
        }
        assertNull(ModelUniverse.currentLocations());
        assertNull(ModelUniverse.currentNamespaces());
    }
}

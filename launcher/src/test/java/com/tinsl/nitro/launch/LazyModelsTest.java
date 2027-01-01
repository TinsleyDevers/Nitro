package com.tinsl.nitro.launch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LazyModelsTest {
    @TempDir Path dir;

    @Test
    void onlyAnUncommentedOptionCountsAsAChoice() throws Exception {
        Path config = dir.resolve("modernfix-mixins.properties");
        assertFalse(LazyModels.chosenByPlayer(config));
        Files.writeString(config, "#  mixin.perf.dynamic_resources=false # (default)\nmixin.perf.dynamic_resources.ctm=true\n");
        assertFalse(LazyModels.chosenByPlayer(config));
        Files.writeString(config, "mixin.perf.dynamic_resources=false\n");
        assertTrue(LazyModels.chosenByPlayer(config));
    }
}

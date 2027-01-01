package com.tinsl.nitro.launch;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Turns on ModernFix's dynamic resources, which bakes a model when it is first shown instead of
 * baking every model in the pack at startup. ModernFix ships it switched off. It reads system
 * properties once, when its mixin plugin loads, so this has to run before the mod layer is built.
 */
final class LazyModels {
    private static final Logger LOGGER = LogManager.getLogger("Nitro");
    private static final String OPTION = "mixin.perf.dynamic_resources";
    private static final String PROPERTY = "modernfix.config." + OPTION;

    private LazyModels() {}

    /** Does nothing when the player has set the option either way. Harmless without ModernFix. */
    static void enable(Path gameDir) {
        if (System.getProperty(PROPERTY) != null || chosenByPlayer(gameDir.resolve("config/modernfix-mixins.properties"))) {
            return;
        }
        System.setProperty(PROPERTY, "true");
        LOGGER.info("Nitro: models load on demand if ModernFix is installed (lazyModels=false turns this off)");
    }

    static boolean chosenByPlayer(Path config) {
        if (!Files.isRegularFile(config)) {
            return false;
        }
        Properties options = new Properties();
        try (Reader reader = Files.newBufferedReader(config)) {
            options.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Nitro: could not read {}, leaving ModernFix's model setting alone", config, e);
            return true;
        }
        return options.containsKey(OPTION);
    }
}

package com.tinsl.nitro.shaders;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A shader pack that crashes the graphics driver does so again on every start, before there is a menu
 * to turn it off in. A small file marks the time between loading a pack and having drawn with it for a
 * while. Finding that file at startup means the last attempt went wrong, and shaders start switched off.
 */
public final class ShaderCrashGuard {
    private static final Logger LOGGER = LogManager.getLogger("Nitro");
    private static final int PROVEN = 300;

    private static Path marker;
    private static volatile boolean loading;
    private static int frames;

    private ShaderCrashGuard() {}

    /** Before Iris reads its config. */
    public static void check(Path game) {
        marker = game.resolve(".nitro").resolve("shaders-loading");
        try {
            if (Files.deleteIfExists(marker) && disable(game.resolve("config").resolve("iris.properties"))) {
                LOGGER.warn("Nitro: the game stopped while a shader pack was loading. Shaders are off for this start, "
                    + "the pack is still selected in the shader pack menu.");
            }
        } catch (IOException failure) {
            LOGGER.debug("Nitro: could not check for a shader crash", failure);
        }
    }

    static boolean disable(Path config) throws IOException {
        if (!Files.isRegularFile(config)) {
            return false;
        }
        List<String> lines = new ArrayList<>(Files.readAllLines(config));
        int setting = lines.indexOf("enableShaders=true");
        if (setting < 0) {
            return false;
        }
        lines.set(setting, "enableShaders=false");
        Files.write(config, lines);
        return true;
    }

    public static void loading() {
        frames = 0;
        if (marker != null && !loading) {
            loading = true;
            try {
                Files.createDirectories(marker.getParent());
                Files.writeString(marker, "");
            } catch (IOException failure) {
                LOGGER.debug("Nitro: could not note that a shader pack is loading", failure);
            }
        }
    }

    public static void drewFrame() {
        if (loading && ++frames > PROVEN) {
            finished();
        }
    }

    /** Also called when the game closes the normal way. */
    public static void finished() {
        if (loading) {
            loading = false;
            try {
                Files.deleteIfExists(marker);
            } catch (IOException failure) {
                LOGGER.debug("Nitro: could not remove the shader marker", failure);
            }
        }
    }
}

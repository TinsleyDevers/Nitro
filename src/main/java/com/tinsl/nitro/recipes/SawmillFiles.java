package com.tinsl.nitro.recipes;

import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** Whether anything needs the recipes Universal Sawmill writes to disk. */
public final class SawmillFiles {
    private SawmillFiles() {}

    /** A KubeJS script can only change these recipes when they are read back from the files. */
    public static boolean needed() {
        if (!ModList.get().isLoaded("kubejs")) {
            return false;
        }
        Path scripts = FMLPaths.GAMEDIR.get().resolve("kubejs/server_scripts");
        if (!Files.isDirectory(scripts)) {
            return false;
        }
        try (Stream<Path> files = Files.walk(scripts)) {
            return files.filter(Files::isRegularFile).anyMatch(SawmillFiles::mentionsSawmill);
        } catch (IOException | RuntimeException e) {
            return true;
        }
    }

    private static boolean mentionsSawmill(Path script) {
        try {
            return new String(Files.readAllBytes(script), StandardCharsets.UTF_8).contains("sawmill");
        } catch (IOException e) {
            return true;
        }
    }
}

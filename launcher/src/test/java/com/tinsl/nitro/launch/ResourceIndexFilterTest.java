package com.tinsl.nitro.launch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResourceIndexFilterTest {
    @TempDir Path dir;

    private void jar(String name, String... files) throws Exception {
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(dir.resolve(name + ".jar")))) {
            for (String file : files) {
                out.putNextEntry(new ZipEntry(file));
                out.closeEntry();
            }
        }
    }

    @Test
    void onlyOffersJarsThatMayHaveTheFile() throws Exception {
        jar("alpha", "alpha.mixins.json", "assets/alpha/icon.png", "META-INF/versions/21/newer.json");
        jar("beta", "beta.mixins.json", "assets/beta/lang/en.json");
        Map<String, ModuleReference> modules = new LinkedHashMap<>();
        for (ModuleReference module : ModuleFinder.of(dir).findAll()) {
            modules.put(module.descriptor().name(), module);
        }
        ResourceIndexFilter index = new ResourceIndexFilter();
        Map<String, Set<String>> expected = Map.of(
            "alpha.mixins.json", Set.of("alpha"), "beta.mixins.json", Set.of("beta"), "gamma.mixins.json", Set.of(),
            "assets", Set.of("alpha", "beta"), "assets/", Set.of("alpha", "beta"), "assets/beta/lang/en.json", Set.of("beta"),
            "newer.json", Set.of("alpha"), "", Set.of("alpha", "beta"), "/alpha.mixins.json", Set.of("alpha", "beta"));
        expected.forEach((name, jars) -> assertEquals(jars, Set.copyOf(List.copyOf(index.candidates(this, modules, name)).stream()
            .map(module -> ((ModuleReference) module).descriptor().name()).toList()), name));
    }
}

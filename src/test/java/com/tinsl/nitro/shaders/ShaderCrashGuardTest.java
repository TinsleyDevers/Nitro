package com.tinsl.nitro.shaders;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShaderCrashGuardTest {
    @Test
    void turnsShadersOffOnceAfterACrash(@TempDir Path game) throws Exception {
        Path config = Files.createDirectories(game.resolve("config")).resolve("iris.properties");
        Files.write(config, List.of("#comment", "enableShaders=true", "shaderPack=Pack.zip"));
        ShaderCrashGuard.check(game);
        assertTrue(Files.readString(config).contains("enableShaders=true"));

        ShaderCrashGuard.loading();
        ShaderCrashGuard.check(game);
        assertEquals(List.of("#comment", "enableShaders=false", "shaderPack=Pack.zip"), Files.readAllLines(config));

        Files.write(config, List.of("enableShaders=true"));
        ShaderCrashGuard.finished();
        ShaderCrashGuard.loading();
        ShaderCrashGuard.finished();
        ShaderCrashGuard.check(game);
        assertEquals(List.of("enableShaders=true"), Files.readAllLines(config));
    }
}

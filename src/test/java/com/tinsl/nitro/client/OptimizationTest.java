package com.tinsl.nitro.client;

import com.tinsl.nitro.common.NitroSettings;
import com.tinsl.nitro.common.LauncherHint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class OptimizationTest {
    @org.junit.jupiter.api.AfterEach
    void resetCache() throws Exception {
        var cached = NitroSettings.class.getDeclaredField("cached");
        cached.setAccessible(true);
        cached.set(null, null);
    }

    @Test void customModrinthRootAndReversibleDefaults(@TempDir Path root) throws Exception {
        Path game = root.resolve("profiles/Custom Pack");
        Files.createDirectories(game.resolve("config"));
        Path db = Files.writeString(root.resolve("app.db"),"unchanged");
        Files.writeString(game.resolve("config/nitro.properties"),"autoAttachAgent=false\nresourceIndex=false\nasyncJei=false\nother=keep\n");
        var settings = NitroSettings.load(game);
        var preview = new Optimization(game, settings);
        assertFalse(preview.canWriteArg);
        assertEquals("the Modrinth App", preview.hint.launcher());
        assertTrue(preview.canAttach);
        assertFalse(preview.backup);
        preview.save(true,true);
        var saved = NitroSettings.readSaved(game);
        assertEquals("true",saved.getProperty("resourceIndex"));
        assertEquals("true",saved.getProperty("autoAttachAgent"));
        NitroSettings.save(game,"other","changed");
        new Optimization(game,settings).restore();
        saved = NitroSettings.readSaved(game);
        assertEquals("false",saved.getProperty("autoAttachAgent"));
        assertEquals("false",saved.getProperty("resourceIndex"));
        assertEquals("changed",saved.getProperty("other"));
        assertEquals("unchanged",Files.readString(db));
    }

    @Test void portalUsesThePrismFormat(@TempDir Path root) throws Exception {
        Path game = root.resolve("PortalLauncher/instances/A/minecraft");
        Files.createDirectories(game);
        Files.createFile(game.getParent().resolve("instance.cfg"));
        Files.createFile(game.getParent().resolve("mmc-pack.json"));
        assertEquals("Portal Launcher",LauncherHint.detect(game,"org.prismlauncher.EntryPoint",null).launcher());
        assertEquals("Portal Launcher",LauncherHint.detect(game,"custom","PortalLauncher").launcher());
    }

    @Test void multiMcIsNotMistakenForPrism(@TempDir Path root) throws Exception {
        Path game = root.resolve("MultiMC/instances/A/.minecraft");
        Files.createDirectories(game);
        Files.createFile(game.getParent().resolve("instance.cfg"));
        Files.createFile(game.getParent().resolve("mmc-pack.json"));
        assertEquals("MultiMC", LauncherHint.detect(game, "org.multimc.EntryPoint", null).launcher());
    }

    @Test void queuedHelperThatDiedReadsAsFailed(@TempDir Path root) throws Exception {
        Path game = root.resolve("game");
        Files.createDirectories(game.resolve(".nitro"));
        var settings = NitroSettings.load(game);
        Files.writeString(game.resolve(".nitro/optimizer.status"), "Queued " + ProcessHandle.current().pid());
        assertEquals("Queued", new Optimization(game, settings).state);
        Files.writeString(game.resolve(".nitro/optimizer.status"), "Queued 999999999");
        assertEquals("Failed", new Optimization(game, settings).state);
        Files.writeString(game.resolve(".nitro/optimizer.status"), "Queued");
        assertEquals("Failed", new Optimization(game, settings).state);
    }
}

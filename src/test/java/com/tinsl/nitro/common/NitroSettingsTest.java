package com.tinsl.nitro.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NitroSettingsTest {
    @AfterEach
    void clearOverridesAndCache() throws Exception {
        System.getProperties().stringPropertyNames().stream()
            .filter(k -> k.startsWith(NitroSettings.OVERRIDE_PREFIX))
            .forEach(System::clearProperty);
        var cached = NitroSettings.class.getDeclaredField("cached");
        cached.setAccessible(true);
        cached.set(null, null);
    }

    private static Path write(Path gameDir, String body) throws IOException {
        Path file = gameDir.resolve("config").resolve(NitroSettings.FILE_NAME);
        Files.createDirectories(file.getParent());
        Files.writeString(file, body);
        return file;
    }

    @Test
    void writesADocumentedFileWhenThereIsNone(@TempDir Path gameDir) throws IOException {
        NitroSettings settings = NitroSettings.load(gameDir);
        String written = Files.readString(gameDir.resolve("config").resolve(NitroSettings.FILE_NAME));
        assertTrue(written.contains("resolverPatch=true"), "defaults are written out");
        assertTrue(written.contains("strictVersions=false"), "new keys are written out");
        assertTrue(written.contains("# "), "every key is documented");
        assertTrue(settings.resolverPatch);
        assertTrue(settings.autoAttachAgent);
        assertTrue(settings.unknownKeys.isEmpty());
        assertTrue(settings.overriddenKeys.isEmpty());
    }

    @Test
    void readsItsOwnFileBack(@TempDir Path gameDir) throws Exception {
        NitroSettings.load(gameDir);
        clearOverridesAndCache();
        assertTrue(NitroSettings.load(gameDir).unknownKeys.isEmpty(), "every line of a description is a comment");
    }

    @Test
    void repairsTheDescriptionThatWasNotAComment(@TempDir Path gameDir) throws IOException {
        Path file = write(gameDir, "Reuse a bounded set of normalized text during background JEI startup. Tooltip providers\n"
            + "and the index still run against the current world. Experimental until benchmarked.\n"
            + "experimentalJeiSearchReuse=true\n");
        NitroSettings settings = NitroSettings.load(gameDir);
        assertTrue(settings.unknownKeys.isEmpty());
        assertTrue(settings.jeiSearchReuse, "the user's value is kept");
        assertTrue(Files.readString(file).startsWith("# Reuse a bounded set"));
    }

    @Test
    void appendsKeysAddedByANewerNitroToAnOlderFile(@TempDir Path gameDir) throws IOException {
        write(gameDir, "resolverPatch=false\n");
        NitroSettings settings = NitroSettings.load(gameDir);
        String written = Files.readString(gameDir.resolve("config").resolve(NitroSettings.FILE_NAME));
        assertFalse(settings.resolverPatch, "the user's value is kept");
        assertTrue(written.contains("startupProfiler=true"), "keys the file lacked are appended");
        assertEquals(1, written.split("resolverPatch=", -1).length - 1, "existing keys are not duplicated");
    }

    @Test
    void systemPropertyBeatsTheFile(@TempDir Path gameDir) throws IOException {
        write(gameDir, "resolverPatch=true\npathfindThreads=0\njeiVersions=[19.53,19.54)\n");
        System.setProperty(NitroSettings.OVERRIDE_PREFIX + "resolverPatch", "false");
        System.setProperty(NitroSettings.OVERRIDE_PREFIX + "pathfindThreads", "3");
        System.setProperty(NitroSettings.OVERRIDE_PREFIX + "jeiVersions", "[19.0,20.0)");

        NitroSettings settings = NitroSettings.load(gameDir);

        assertFalse(settings.resolverPatch);
        assertEquals(3, settings.pathfindThreads);
        assertEquals("[19.0,20.0)", settings.jeiVersions);
        assertEquals(3, settings.overriddenKeys.size(), "every override is reported: " + settings.overriddenKeys);
        assertTrue(settings.overriddenKeys.contains("resolverPatch=false"));
    }

    @Test
    void reportsKeysItDoesNotKnowWithoutTouchingThem(@TempDir Path gameDir) throws IOException {
        Path file = write(gameDir, "resolverPatch=true\nsomeRemovedKey=true\nanotherOne=5\n");
        NitroSettings settings = NitroSettings.load(gameDir);
        assertEquals(java.util.List.of("anotherOne", "someRemovedKey"), settings.unknownKeys);
        assertTrue(Files.readString(file).contains("someRemovedKey=true"), "unknown keys are left in the file");
    }

    @Test
    void badValuesFallBackToDefaultsInsteadOfFailing(@TempDir Path gameDir) throws IOException {
        write(gameDir, "pathfindThreads=notanumber\nasyncJeiPriority=99\n");
        NitroSettings settings = NitroSettings.load(gameDir);
        assertEquals(0, settings.pathfindThreads);
        assertEquals(10, settings.asyncJeiPriority, "priority is clamped to the valid thread range");
    }

    @Test
    void saveChangesOneKeyAndKeepsTheRest(@TempDir Path gameDir) throws IOException {
        NitroSettings.load(gameDir);
        Path file = gameDir.resolve("config").resolve(NitroSettings.FILE_NAME);
        String before = Files.readString(file);
        NitroSettings.save(gameDir, "autoAttachAgent", "true");
        String after = Files.readString(file);
        assertTrue(after.contains("autoAttachAgent=true"));
        assertFalse(after.contains("autoAttachAgent=false"));
        assertEquals(before.lines().count(), after.lines().count(), "no lines added or lost");
        assertTrue(after.contains("# Back-port the JDK 25"), "comments are kept");
    }

    @Test
    void savesSeveralOptionsAndKeepsUnrelatedContinuationLines(@TempDir Path gameDir) throws IOException {
        Path config = write(gameDir, "# a user's comment\n"
            + "custom=keep\\\n"
            + "  asyncJei=literal\n"
            + "autoAttachAgent : true\n"
            + "asyncJei=true\n");

        NitroSettings.save(gameDir, java.util.Map.of("autoAttachAgent", "false", "asyncJei", "false"));

        var saved = NitroSettings.readSaved(gameDir);
        assertEquals("false", saved.getProperty("autoAttachAgent"));
        assertEquals("false", saved.getProperty("asyncJei"));
        assertEquals("keepasyncJei=literal", saved.getProperty("custom"));
        assertTrue(Files.readString(config).contains("# a user's comment"));
    }

    @Test
    void anUntouchedOldDefaultIsUpgraded(@TempDir Path gameDir) throws IOException {
        Path file = write(gameDir, "jeiVersions=[19.53,19.54)\n");
        assertEquals(NitroSettings.DEFAULT_JEI_VERSIONS, NitroSettings.load(gameDir).jeiVersions);
        assertTrue(Files.readString(file).contains("jeiVersions=" + NitroSettings.DEFAULT_JEI_VERSIONS), "written back");
    }

    @Test
    void upgradesThe130JeiRangeOnExistingInstalls(@TempDir Path gameDir) throws IOException {
        Path file = write(gameDir, "asyncJei=false\njeiVersions=[19.53,19.58)\n");
        NitroSettings settings = NitroSettings.load(gameDir);

        assertEquals("[19.53,19.70.0.469]", settings.jeiVersions);
        assertFalse(settings.asyncJei);
        assertTrue(Files.readString(file).contains("jeiVersions=[19.53,19.70.0.469]"));
    }

    @Test
    void aJeiRangeThePlayerChoseIsLeftAlone(@TempDir Path gameDir) throws IOException {
        write(gameDir, "jeiVersions=[19.53,19.56)\n");
        assertEquals("[19.53,19.56)", NitroSettings.load(gameDir).jeiVersions);
    }
}

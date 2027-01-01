package com.tinsl.nitro.launch;

import java.io.IOException;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProfileSetupTest {
    @TempDir Path root;

    @Test void curseRoundTripPreservesMetadataAndQuotedArguments() throws Exception {
        Path game = root.resolve("Instances/Big Pack");
        Files.createDirectories(game.resolve(".nitro"));
        Files.writeString(game.resolve(".nitro/nitro-agent.jar"), "stub");
        Path cfg = game.resolve("minecraftinstance.json");
        String before = "{\"javaArgsOverride\":\"-Dtest=\\\"a b\\\" -Xmx8G\",\"played\":42}";
        Files.writeString(cfg, before);
        ProfileSetup.apply(game,true,"agent","-",false);
        String after = Files.readString(cfg);
        assertTrue(after.contains("-Xmx8G -javaagent:\\\""));
        assertTrue(after.contains("Big Pack/.nitro/nitro-agent.jar\\\""));
        Files.writeString(cfg,after.replace(":42}",":43}"));
        ProfileSetup.apply(game,true,"restore","-",false);
        assertEquals(before.replace(":42}",":43}"),Files.readString(cfg));
    }

    @Test void rejectsDuplicateAndUnsupportedFields() throws Exception {
        String cfg = "{\"javaArgsOverride\":null}";
        String updated = ProfileSetup.append(cfg,"-javaagent:/a/nitro-agent.jar",true);
        assertEquals(cfg,ProfileSetup.restore(updated,cfg,updated,true));
        for (String unsafe : new String[]{updated, "{}",cfg+cfg,"{\"javaArgsOverride\":[]}"})
            assertThrows(IOException.class, () -> ProfileSetup.append(unsafe,"abc",true));
        assertThrows(IOException.class, () -> ProfileSetup.restore(cfg,cfg,updated,true));
    }

    @Test void portalAndPrismPreserveFlagsAndRestoreOnlyChangedKeys() throws Exception {
        String cfg = "[General]\r\nJvmArgs=-Xms1G\r\nOverrideJavaArgs=true\r\nMaxMemAlloc=4096\r\n[UI]\r\nJavaPath=ui\r\n";
        String changed = JavaSetup.withJava(ProfileSetup.append(cfg,"-javaagent:\"a b\"",false),"C:/java25");
        assertTrue(changed.contains("JvmArgs=-Xms1G -javaagent:\\\"a b\\\""));
        assertEquals(cfg.replace("4096","8192"),ProfileSetup.restore(changed.replace("4096","8192"),cfg,changed,false));
        assertThrows(IOException.class, () -> ProfileSetup.restore(changed.replace("C:/java25","D:/new"),cfg,changed,false));
        assertThrows(IOException.class, () -> ProfileSetup.append("[General]\n","x",false));
    }

    @Test void argumentsStayInsideTheLaunchersQuotes() throws Exception {
        String cfg = "[General]\nJvmArgs=\"-Xms1G -Da=b\"\nOverrideJavaArgs=true\n";
        assertTrue(ProfileSetup.append(cfg,"-javaagent:/a b/nitro-agent.jar",false).contains("JvmArgs=\"-Xms1G -Da=b -javaagent:/a b/nitro-agent.jar\"\n"));
        String changed = ProfileSetup.withFasterStart(cfg,null,25,false);
        assertTrue(changed.contains("JvmArgs=\"-Xms1G -Da=b -XX:+IgnoreUnrecognizedVMOptions -XX:+UseCompactObjectHeaders "
            + "-XX:MetaspaceSize=1G -XX:ReservedCodeCacheSize=512M\"\n"), changed);
        assertEquals(changed,ProfileSetup.withFasterStart(changed,null,25,false));
        assertEquals(cfg,ProfileSetup.restore(changed,cfg,changed,false));
        assertThrows(IOException.class, () -> ProfileSetup.append("[General]\nJvmArgs=\"a\" \"b\"\nOverrideJavaArgs=true\n","c",false));
    }

    @Test void valuesThePlayerChoseAreKept() throws Exception {
        String cfg = "[General]\nJvmArgs=\"-XX:-UseCompactObjectHeaders -XX:MaxMetaspaceSize=2G -XX:ReservedCodeCacheSize=1G\"\nOverrideJavaArgs=true\n";
        assertEquals(cfg.replace("=1G\"","=1G -XX:MetaspaceSize=1G\""),ProfileSetup.withFasterStart(cfg,null,25,false));
        assertFalse(ProfileSetup.withFasterStart("[General]\nOverrideJavaArgs=true\n",null,21,false).contains("Compact"));
    }

    @Test void aProfileWithTheLaunchersArgumentsKeepsThem() throws Exception {
        String cfg = "[General]\nOverrideJavaArgs=false\n";
        assertEquals(cfg,ProfileSetup.withFasterStart(cfg,null,25,false));
        Path instance = Files.createDirectories(root.resolve("PortalLauncher/instances/A"));
        assertNull(ProfileSetup.inheritedArguments(instance));
        Files.writeString(root.resolve("PortalLauncher/portallauncher.cfg"),"[General]\nJvmArgs=-Dfrom.launcher\n");
        String changed = ProfileSetup.withFasterStart(cfg,ProfileSetup.inheritedArguments(instance),21,false);
        assertTrue(changed.contains("OverrideJavaArgs=true\n"));
        assertTrue(changed.contains("JvmArgs=\"-Dfrom.launcher -XX:MetaspaceSize=1G"));
        assertEquals(cfg,ProfileSetup.restore(changed,cfg,changed,false));
    }

    @Test void curseForgeOnlyGetsThemNextToItsOwn() throws Exception {
        String none = "{\"javaArgsOverride\":null}", own = "{\"javaArgsOverride\":\"-Da=b\"}";
        assertEquals(none,ProfileSetup.withFasterStart(none,null,25,true));
        String changed = ProfileSetup.withFasterStart(own,null,21,true);
        assertEquals("{\"javaArgsOverride\":\"-Da=b -XX:MetaspaceSize=1G -XX:ReservedCodeCacheSize=512M\"}",changed);
        assertEquals(own,ProfileSetup.restore(changed,own,changed,true));
    }

    @Test void aSecondChangeCanStillBeUndoneCompletely() throws Exception {
        Path game = root.resolve("PortalLauncher/instances/B/minecraft");
        Path dir = Files.createDirectories(game.resolve(".nitro"));
        Files.createFile(game.getParent().resolve("mmc-pack.json"));
        Path cfg = game.getParent().resolve("instance.cfg");
        String original = "[General]\nJavaPath=old\nJvmArgs=-Xms1G\nOverrideJavaArgs=true\n";
        String first = original.replace("old","java25");
        Files.writeString(dir.resolve("instance.cfg.before"),original);
        Files.writeString(dir.resolve("instance.cfg.after"),first);
        Files.writeString(cfg,original.replace("old","other"));
        assertThrows(IOException.class, () -> ProfileSetup.apply(game,false,"args","-",false));
        Files.writeString(cfg,first);
        ProfileSetup.apply(game,false,"args","-",false);
        assertTrue(Files.readString(cfg).contains("MetaspaceSize=1G"));
        ProfileSetup.apply(game,false,"restore","-",false);
        assertEquals(original,Files.readString(cfg));
    }

    @Test void missingAgentLeavesInstanceUntouched() throws Exception {
        Path game = root.resolve("Instances/Pack");
        Files.createDirectories(game.resolve(".nitro"));
        Path cfg = game.resolve("minecraftinstance.json");
        Files.writeString(cfg,"{\"javaArgsOverride\":null}");
        assertThrows(IOException.class, () -> ProfileSetup.apply(game,true,"agent","-",false));
        assertEquals("{\"javaArgsOverride\":null}",Files.readString(cfg));
    }
}

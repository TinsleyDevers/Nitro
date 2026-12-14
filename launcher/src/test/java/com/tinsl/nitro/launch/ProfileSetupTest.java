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
        assertTrue(changed.contains("JvmArgs=-Xms1G -javaagent:\"a b\""));
        assertEquals(cfg.replace("4096","8192"),ProfileSetup.restore(changed.replace("4096","8192"),cfg,changed,false));
        assertThrows(IOException.class, () -> ProfileSetup.restore(changed.replace("C:/java25","D:/new"),cfg,changed,false));
        assertThrows(IOException.class, () -> ProfileSetup.append("[General]\n","x",false));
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

package com.tinsl.nitro.client;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.diagnostics.NitroDiagnostics;
import com.tinsl.nitro.diagnostics.NitroDiagnostics.Milestone;
import com.tinsl.nitro.diagnostics.NitroDiagnostics.WorldPhase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.management.ManagementFactory;

/** Tracks input readiness separately from the earlier network login event. */
public final class StartupTelemetry {
    private static boolean enabled;
    private static boolean detailed;
    private static boolean menuReported;
    private static boolean worldSelectionReported;
    private static boolean playable;
    private static boolean inventoryObserved;
    private static boolean recipeScreenObserved;
    private static boolean terrainObserved;
    private static long worldLoadStart;
    private static Runnable report;

    private StartupTelemetry() {}

    public static void register(boolean startupReport, boolean detailedDiagnostics, Runnable startupReportAction) {
        enabled = startupReport;
        detailed = detailedDiagnostics;
        report = startupReportAction;
        NeoForge.EVENT_BUS.addListener(StartupTelemetry::onClientTick);
        NeoForge.EVENT_BUS.addListener(StartupTelemetry::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(StartupTelemetry::onLoggingOut);
        if (detailed) {
            FrameDiagnostics.register();
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, StartupTelemetry::onLoggingIn);
            NeoForge.EVENT_BUS.addListener(StartupTelemetry::onScreenInitialized);
            NeoForge.EVENT_BUS.addListener(StartupTelemetry::onRenderLevel);
        }
    }

    public static void beginWorldLoad() {
        worldLoadStart = System.nanoTime();
        terrainObserved = false;
        NitroDiagnostics.resetWorld();
    }

    public static void recordWorldPhase(WorldPhase phase, long workNanos) {
        NitroDiagnostics.worldPhase(phase, worldLoadStart, workNanos);
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (!terrainObserved && worldLoadStart != 0 && event.getStage() == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS
            && Minecraft.getInstance().player != null) {
            terrainObserved = true;
            recordWorldPhase(WorldPhase.FIRST_TERRAIN_PASS, -1);
        }
    }
    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.getOverlay() != null) {
            return;
        }
        if (enabled && !menuReported && client.level == null && client.screen instanceof TitleScreen) {
            menuReported = true;
            NitroDiagnostics.mark(Milestone.MAIN_MENU, -1);
            Thread.ofVirtual().name("Nitro startup report").start(report);
        }
        if (enabled && !worldSelectionReported && client.screen instanceof SelectWorldScreen) {
            worldSelectionReported = true;
            Nitro.LOGGER.info("Nitro report: world selection reached at {} ms after JVM start",
                ManagementFactory.getRuntimeMXBean().getUptime());
        }
        if (!playable && client.level != null && client.player != null && client.screen == null) {
            playable = true;
            NitroDiagnostics.mark(Milestone.WORLD_PLAYABLE,
                worldLoadStart == 0 ? -1 : System.nanoTime() - worldLoadStart);
            if (detailed) {
                FrameDiagnostics.enterWorld();
            }
            if (enabled && !menuReported) {
                Thread.ofVirtual().name("Nitro startup report").start(report);
            }
        }
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        var screen = event.getNewScreen();
        if (Minecraft.getInstance().level == null && (screen instanceof TitleScreen
            || screen instanceof SelectWorldScreen || screen instanceof JoinMultiplayerScreen)) {
            worldLoadStart = 0;
        }
    }

    private static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        Nitro.LOGGER.info("Nitro diagnostics: client login");
    }

    private static void onScreenInitialized(ScreenEvent.Init.Post event) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        if (!inventoryObserved && event.getScreen() instanceof AbstractContainerScreen<?>) {
            inventoryObserved = true;
            Nitro.LOGGER.info("Nitro diagnostics: inventory screen initialized");
        }
        if (!recipeScreenObserved && event.getScreen().getClass().getName().startsWith("mezz.jei.gui.recipes.")) {
            recipeScreenObserved = true;
            Nitro.LOGGER.info("Nitro diagnostics: JEI recipe screen initialized");
        }
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        // Minecraft disconnects its empty client from the menu while starting a new session.
        // NeoForge posts LoggingOut in that case too, but the new load timer is already running.
        if (event.getPlayer() == null) {
            return;
        }
        inventoryObserved = false;
        recipeScreenObserved = false;
        worldLoadStart = 0;
        playable = false;
        NitroDiagnostics.resetJei();
        if (detailed) {
            FrameDiagnostics.leaveWorld();
        }
    }
}

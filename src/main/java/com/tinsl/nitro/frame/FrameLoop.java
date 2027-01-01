package com.tinsl.nitro.frame;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.common.NitroSettings;
import com.tinsl.nitro.compat.ModTargets;
import com.tinsl.nitro.culling.HiddenObjects;
import com.tinsl.nitro.shaders.ShaderCrashGuard;
import com.tinsl.nitro.shaders.SharedShadows;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Queue;

/** Measures frames for whoever needs it: the resolution control, the self-check and the benchmark. */
public final class FrameLoop {
    /** Chunks are still loading and code is still warming up right after joining. */
    private static final long QUIET = 30_000_000_000L;

    private static final Queue<Feature> untested = new ArrayDeque<>();
    private static final GpuTimer gpu = new GpuTimer();
    private static boolean scaling;
    private static Feature testing;
    private static Trial trial;
    private static long playingSince;
    private static long started;

    private FrameLoop() {}

    public static void register(NitroSettings settings) {
        scaling = settings.dynamicResolution;
        if (scaling) {
            DynamicResolution.configure(settings.dynamicResolutionFps, settings.dynamicResolutionMinimum);
        }
        HudCache.configure(settings.hudRefreshRate);
        Feature.HUD_CACHE.install(settings.hudCache);
        SharedShadows.configure(settings.shadowRefreshRate);
        Feature.SHADOWS.install(ModTargets.check("iris.shadows", settings.shadowRefreshRate > 0).active());
        Feature.PARTICLES.install(settings.fastParticles && !ModTargets.present("particle_core"));
        Feature.HIDDEN_ENTITIES.install(settings.hiddenEntities && !ModTargets.present("entityculling"));
        if (Feature.HIDDEN_ENTITIES.installed()) {
            HiddenObjects.start();
        }
        if (settings.selfCheck) {
            for (Feature feature : Feature.values()) {
                if (feature.installed()) {
                    untested.add(feature);
                }
            }
        }
        NeoForge.EVENT_BUS.addListener(FrameLoop::before);
        NeoForge.EVENT_BUS.addListener(FrameLoop::after);
        NeoForge.EVENT_BUS.addListener(Benchmark::registerCommand);
        NeoForge.EVENT_BUS.addListener((GameShuttingDownEvent event) -> ShaderCrashGuard.finished());
    }

    private static boolean timesGpu() {
        return (scaling || Benchmark.running()) && GpuTimer.supported();
    }

    private static void before(RenderFrameEvent.Pre event) {
        PendingScreenshot.finishReady();
        ShaderCrashGuard.drewFrame();
        started = System.nanoTime();
        if (timesGpu()) {
            gpu.begin();
        }
        if (!Benchmark.running()) {
            prepareTrial(started);
        }
    }

    private static void after(RenderFrameEvent.Post event) {
        long cpu = System.nanoTime() - started;
        if (timesGpu()) {
            gpu.end();
            if (scaling) {
                DynamicResolution.adjust(gpu.millis());
            }
        }
        if (Benchmark.running()) {
            Benchmark.frame(started, cpu, gpu.millis());
        } else if (trial != null) {
            trial.add(cpu);
            if (trial.done()) {
                finishTrial();
            }
        }
    }

    private static void prepareTrial(long now) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean playing = minecraft.level != null && minecraft.player != null && minecraft.screen == null
            && minecraft.getOverlay() == null && minecraft.isWindowActive();
        if (!playing) {
            // Half a trial says nothing. The feature stays on and is tried again later.
            if (trial != null) {
                testing.enable(true);
                untested.add(testing);
                trial = null;
            }
            playingSince = now;
            return;
        }
        if (trial == null && !untested.isEmpty() && now - playingSince > QUIET) {
            testing = untested.poll();
            trial = new Trial();
        }
        if (trial != null) {
            testing.enable(trial.wantsOn());
        }
    }

    private static void finishTrial() {
        boolean slower = trial.slower();
        testing.enable(true);
        if (slower) {
            testing.reject();
        }
        Nitro.LOGGER.info(String.format(Locale.ROOT, "Nitro: %s measured %.2f ms per frame on, %.2f ms off, %s", testing.key,
            trial.millisOn(), trial.millisOff(), slower ? "turned off until the next start" : "staying on"));
        trial = null;
    }
}

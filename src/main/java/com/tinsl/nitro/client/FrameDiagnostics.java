package com.tinsl.nitro.client;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.diagnostics.FrameSamples;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingStream;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** Opt-in, local diagnostics. Frame intervals include frame pacing and exclude menus or an unfocused window. */
final class FrameDiagnostics {
    private static final int FRAME_LIMIT = 4096;
    private static final FrameSamples frames = new FrameSamples(FRAME_LIMIT);
    private static final Object gcLock = new Object();
    private static Instant worldStart = Instant.MAX;
    private static Instant worldEnd = Instant.MAX;
    private static Instant lastHeapSample = Instant.MIN;
    private static long gcPauses;
    private static long maxPauseNanos;
    private static long heapAfterGc = -1;
    private static String gcStatus = "Off";
    private static Runnable stopRecording;

    private FrameDiagnostics() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(FrameDiagnostics::onFrame);
        NeoForge.EVENT_BUS.addListener(FrameDiagnostics::shutdown);
        try {
            stopRecording = GcRecording.start();
        } catch (RuntimeException | LinkageError failure) {
            gcStatus = "Java Flight Recorder unavailable";
            Nitro.LOGGER.debug("Nitro: GC diagnostics unavailable", failure);
        }
    }

    private static final class GcRecording {
        static Runnable start() {
            RecordingStream recording = new RecordingStream();
            try {
                recording.enable("jdk.GCPhasePause").withoutStackTrace();
                recording.enable("jdk.GCHeapSummary").withoutStackTrace();
                recording.setMaxAge(Duration.ofSeconds(30));
                recording.setMaxSize(4L << 20);
                recording.onEvent("jdk.GCPhasePause", GcRecording::onPause);
                recording.onEvent("jdk.GCHeapSummary", GcRecording::onHeap);
                recording.onError(error -> {
                    synchronized (gcLock) {
                        gcStatus = "Java Flight Recorder stopped";
                    }
                    Nitro.LOGGER.debug("Nitro: GC recording failed", error);
                });
                gcStatus = "Recording";
                recording.startAsync();
                return recording::close;
            } catch (RuntimeException | LinkageError failure) {
                recording.close();
                throw failure;
            }
        }

        private static void onPause(RecordedEvent event) {
            synchronized (gcLock) {
                if (inWorld(event.getStartTime())) {
                    gcPauses++;
                    maxPauseNanos = Math.max(maxPauseNanos, event.getDuration().toNanos());
                }
            }
        }

        private static void onHeap(RecordedEvent event) {
            if (!"After GC".equals(event.getString("when"))) {
                return;
            }
            Instant time = event.getStartTime();
            synchronized (gcLock) {
                if (inWorld(time) && time.isAfter(lastHeapSample)) {
                    heapAfterGc = event.getLong("heapUsed");
                    lastHeapSample = time;
                }
            }
        }
    }

    static void enterWorld() {
        frames.reset();
        synchronized (gcLock) {
            worldStart = Instant.now();
            worldEnd = Instant.MAX;
            lastHeapSample = Instant.MIN;
            gcPauses = 0;
            maxPauseNanos = 0;
            heapAfterGc = -1;
        }
    }

    static void leaveWorld() {
        frames.pause();
        synchronized (gcLock) {
            if (worldStart != Instant.MAX) {
                worldEnd = Instant.now();
            }
        }
    }

    private static void onFrame(RenderFrameEvent.Pre event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.screen != null || client.getOverlay() != null || !client.isWindowActive()) {
            frames.pause();
            return;
        }
        frames.frame(System.nanoTime());
    }

    private static boolean inWorld(Instant time) {
        return !time.isBefore(worldStart) && time.isBefore(worldEnd);
    }

    private static void shutdown(GameShuttingDownEvent event) {
        if (stopRecording != null) {
            stopRecording.run();
        }
    }

    static void appendTo(List<String> lines) {
        FrameSamples.Summary frame = frames.snapshot();
        if (frame.count() > 0) {
            lines.add(String.format(Locale.ROOT, "Frame intervals (last %d playable frames): median %.1f ms, p95 %.1f ms, "
                + "p99 %.1f ms, worst %.1f ms, %d above 50 ms", frame.count(), frame.medianMs(), frame.p95Ms(),
                frame.p99Ms(), frame.worstMs(), frame.over50Ms()));
        }
        synchronized (gcLock) {
            lines.add("GC in latest world (JFR events received): " + gcStatus);
            if (gcPauses > 0) {
                lines.add(String.format(Locale.ROOT, "  %d pauses, longest %.1f ms", gcPauses, maxPauseNanos / 1_000_000.0));
            }
            if (heapAfterGc >= 0) {
                lines.add("  Heap after last reported GC: " + (heapAfterGc >> 20) + " MiB");
            }
        }
    }
}

package com.tinsl.nitro.diagnostics;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.common.NitroSettings;

import java.lang.management.ManagementFactory;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Local, bounded session measurements. Milestones use JVM uptime, and phase durations use nanoTime. */
public final class NitroDiagnostics {
    public enum Milestone {
        MAIN_MENU("Main menu ready"),
        WORLD_PLAYABLE("World ready for input"),
        JEI_READY("JEI ready"),
        SERVER_READY("Dedicated server started");

        final String label;

        Milestone(String label) {
            this.label = label;
        }
    }

    public enum JeiState {
        IDLE("Waiting for JEI"), INDEXING("JEI is indexing"), READY("JEI ready"),
        FALLBACK("JEI is using its normal startup"), FAILED("JEI startup failed");

        public final String label;

        JeiState(String label) {
            this.label = label;
        }
    }

    public enum WorldPhase {
        LOGIN_CALLBACKS("Client login callbacks"),
        RECIPE_SYNC("Client recipe sync"),
        FIRST_TERRAIN_PASS("First terrain render pass");

        final String label;

        WorldPhase(String label) {
            this.label = label;
        }
    }

    private record Timing(long uptime, long elapsedMillis) {}
    public record JeiSearchWork(long filterNanos, long tooltipNanos, long luceneNanos) {
        public static final JeiSearchWork NONE = new JeiSearchWork(0, 0, 0);
    }

    private static final Map<Milestone, Timing> milestones = new EnumMap<>(Milestone.class);
    private static final Map<WorldPhase, Timing> worldPhases = new EnumMap<>(WorldPhase.class);
    private static final Map<ReloadTimings.Kind, ReloadTimings.Result> reloads = new EnumMap<>(ReloadTimings.Kind.class);
    private static volatile boolean enabled;
    private static volatile boolean detailed;
    private static volatile JeiState jei = JeiState.IDLE;
    private static long jeiStart;
    private static long recipeNanos;
    private static long guiNanos;
    private static JeiSearchWork searchWork = JeiSearchWork.NONE;
    private static long modifyBakingNanos;
    private static long bakingCompletedNanos;

    private NitroDiagnostics() {}

    public static void configure(NitroSettings settings) {
        enabled = settings.startupReport;
        detailed = settings.detailedDiagnostics;
    }

    public static boolean detailed() {
        return detailed;
    }

    public static synchronized void mark(Milestone milestone, long elapsedNanos) {
        if (!enabled) {
            return;
        }
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime();
        long elapsed = elapsedNanos < 0 ? -1 : elapsedNanos / 1_000_000;
        milestones.put(milestone, new Timing(uptime, elapsed));
        Nitro.LOGGER.info("Nitro diagnostics: {} at {} ms after JVM start{}", milestone.label, uptime,
            elapsed < 0 ? "" : " (" + elapsed + " ms since phase start)");
    }

    public static synchronized void resetWorld() {
        milestones.remove(Milestone.WORLD_PLAYABLE);
        worldPhases.clear();
        resetJei();
    }

    public static synchronized void worldPhase(WorldPhase phase, long worldStart, long workNanos) {
        if (!detailed || worldStart == 0 || worldPhases.containsKey(phase)) {
            return;
        }
        long sinceStart = (System.nanoTime() - worldStart) / 1_000_000;
        long workMillis = workNanos < 0 ? -1 : workNanos / 1_000_000;
        worldPhases.put(phase, new Timing(sinceStart, workMillis));
        Nitro.LOGGER.info("Nitro diagnostics: {} at {} ms after selecting world{}",
            phase.label, sinceStart, workMillis < 0 ? "" : " (" + workMillis + " ms work)");
    }

    public static synchronized void resetJei() {
        milestones.remove(Milestone.JEI_READY);
        jei = JeiState.IDLE;
        jeiStart = 0;
        recipeNanos = 0;
        guiNanos = 0;
        searchWork = JeiSearchWork.NONE;
    }

    public static synchronized void jeiStarted() {
        resetJei();
        jeiStart = System.nanoTime();
        jei = JeiState.INDEXING;
    }

    public static synchronized void jeiReady(long recipeTime, long guiTime, JeiSearchWork work) {
        recipeNanos = recipeTime;
        guiNanos = guiTime;
        searchWork = work;
        if (work.filterNanos > 0 || work.tooltipNanos > 0 || work.luceneNanos > 0) {
            Nitro.LOGGER.info("Nitro diagnostics: JEI search filter {} ms, tooltip work {} ms, Lucene refresh {} ms",
                milliseconds(work.filterNanos), milliseconds(work.tooltipNanos), milliseconds(work.luceneNanos));
        }
        jei = JeiState.READY;
        mark(Milestone.JEI_READY, jeiStart == 0 ? -1 : System.nanoTime() - jeiStart);
    }

    public static void jeiState(JeiState state) {
        jei = state;
    }

    public static JeiState jeiState() {
        return jei;
    }

    public static synchronized void modelEvent(boolean completed, long elapsedNanos) {
        if (completed) {
            bakingCompletedNanos = elapsedNanos;
        } else {
            modifyBakingNanos = elapsedNanos;
            bakingCompletedNanos = 0;
        }
    }

    static synchronized void reloadCompleted(ReloadTimings.Result result) {
        ReloadTimings.Result previous = reloads.get(result.kind());
        if (previous == null || previous.id() < result.id()) {
            reloads.put(result.kind(), result);
        }
    }

    public static synchronized void appendTo(List<String> lines) {
        lines.add("Milestones");
        if (milestones.isEmpty()) {
            lines.add(enabled ? "  No milestones recorded yet" : "  Startup report disabled");
        }
        milestones.forEach((milestone, timing) -> lines.add("  " + milestone.label + ": "
            + timing.uptime + " ms from JVM start"
            + (timing.elapsedMillis < 0 ? "" : " (" + timing.elapsedMillis + " ms since phase start)")));
        worldPhases.forEach((phase, timing) -> lines.add("  " + phase.label + ": "
            + timing.uptime + " ms into world entry"
            + (timing.elapsedMillis < 0 ? "" : " (" + timing.elapsedMillis + " ms work)")));
        if (jei != JeiState.IDLE) {
            lines.add("  " + jei.label);
        }
        if (recipeNanos > 0 || guiNanos > 0) {
            lines.add("  JEI recipe manager: " + milliseconds(recipeNanos) + " ms; JEI runtime registration: "
                + milliseconds(guiNanos) + " ms");
        }
        if (searchWork.filterNanos > 0 || searchWork.tooltipNanos > 0 || searchWork.luceneNanos > 0) {
            lines.add("  JEI ingredient filter: " + milliseconds(searchWork.filterNanos)
                + " ms, tooltip work: " + milliseconds(searchWork.tooltipNanos)
                + " ms, Lucene refresh: " + milliseconds(searchWork.luceneNanos) + " ms (overlapping)");
        }
        if (!detailed && reloads.isEmpty()) {
            lines.add("  Detailed reload and frame diagnostics are off");
        }
        reloads.values().forEach(result -> result.appendTo(lines));
        if (modifyBakingNanos > 0) {
            lines.add("  Model modifications (latest dispatch): " + milliseconds(modifyBakingNanos) + " ms");
        }
        if (bakingCompletedNanos > 0) {
            lines.add("  Model completion (latest dispatch): " + milliseconds(bakingCompletedNanos) + " ms");
        }
    }

    public static String milliseconds(long nanos) {
        return String.format(Locale.ROOT, "%.1f", nanos / 1_000_000.0);
    }
}

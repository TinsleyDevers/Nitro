package com.tinsl.nitro.diagnostics;

import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BiFunction;

/** Times work on the original executors without changing resource visibility or listener ordering. */
public final class ReloadTimings {
    private static final AtomicLong sequence = new AtomicLong();
    private static final int DISPLAY_LIMIT = 6;

    public enum Kind { CLIENT_RESOURCES, SERVER_DATA, UNKNOWN }

    public interface TypedResources {
        Kind nitro$reloadKind();
    }

    public record Listener(String name, long wall, long dispatch, long prepareWork, long applyWork) {
        long measuredWork() {
            return Math.max(dispatch, prepareWork + applyWork);
        }
    }

    public record Result(long id, Kind kind, long wall, boolean failed, List<Listener> listeners) {
        void appendTo(List<String> lines) {
            lines.add(kind + " reload: " + NitroDiagnostics.milliseconds(wall) + " ms wall"
                + (failed ? " (failed)" : ""));
            for (Listener listener : listeners) {
                lines.add("  " + listener.name + ": " + NitroDiagnostics.milliseconds(listener.dispatch)
                    + " ms dispatch, " + NitroDiagnostics.milliseconds(listener.prepareWork) + " ms prepare work, " + NitroDiagnostics.milliseconds(listener.applyWork)
                    + " ms apply work, " + NitroDiagnostics.milliseconds(listener.wall) + " ms including waits");
            }
        }
    }

    private final long id = sequence.incrementAndGet();
    private final long start = System.nanoTime();
    private final Kind kind;
    private final List<TimedListener> listeners = new ArrayList<>();

    public ReloadTimings(Kind kind) {
        this.kind = kind;
    }

    public CompletableFuture<Void> timeListener(PreparableReloadListener listener, Executor prepare, Executor apply,
                                                BiFunction<Executor, Executor, CompletableFuture<Void>> reload) {
        TimedListener timing = new TimedListener(listener);
        listeners.add(timing);
        long started = System.nanoTime();
        CompletableFuture<Void> future = reload.apply(timed(prepare, timing.prepareWork), timed(apply, timing.applyWork));
        timing.dispatch = System.nanoTime() - started;
        return future.whenComplete((value, failure) -> timing.elapsed = System.nanoTime() - started);
    }

    public void publish(boolean failed) {
        List<Listener> slowest = listeners.stream()
            .map(TimedListener::snapshot)
            .filter(listener -> listener.wall > 0)
            .sorted(Comparator.comparingLong(Listener::measuredWork).reversed())
            .limit(DISPLAY_LIMIT)
            .toList();
        NitroDiagnostics.reloadCompleted(new Result(id, kind, System.nanoTime() - start, failed, slowest));
    }

    private static final class TimedListener {
        private final PreparableReloadListener delegate;
        private final LongAdder prepareWork = new LongAdder();
        private final LongAdder applyWork = new LongAdder();
        private volatile long elapsed;
        private long dispatch;

        private TimedListener(PreparableReloadListener delegate) {
            this.delegate = delegate;
        }

        private Listener snapshot() {
            String name = delegate.getClass().getName();
            int suffix = name.indexOf('/');
            return new Listener(suffix < 0 ? name : name.substring(0, suffix), elapsed, dispatch,
                prepareWork.sum(), applyWork.sum());
        }
    }

    private static Executor timed(Executor executor, LongAdder total) {
        return task -> executor.execute(() -> {
            long started = System.nanoTime();
            try {
                task.run();
            } finally {
                total.add(System.nanoTime() - started);
            }
        });
    }
}

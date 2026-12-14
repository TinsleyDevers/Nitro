package com.tinsl.nitro.diagnostics;

import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReloadTimingsTest {
    @Test
    void preservesSchedulingAndPropagatesTheOriginalFailure() {
        var prepareQueue = new ArrayDeque<Runnable>();
        var applyQueue = new ArrayDeque<Runnable>();
        var order = new ArrayList<String>();
        var failure = new IllegalStateException("listener failed");
        PreparableReloadListener original = (barrier, manager, prep, apply, before, after) ->
            CompletableFuture.runAsync(() -> order.add("prepare"), before).thenRunAsync(() -> {
                order.add("apply");
                throw failure;
            }, after);

        var timing = new ReloadTimings(ReloadTimings.Kind.CLIENT_RESOURCES);
        var result = timing.timeListener(original, prepareQueue::add, applyQueue::add,
            (prepare, apply) -> original.reload(null, null, InactiveProfiler.INSTANCE, InactiveProfiler.INSTANCE,
                prepare, apply));

        assertFalse(result.isDone());
        assertEquals(1, prepareQueue.size());
        assertEquals(0, applyQueue.size());
        prepareQueue.remove().run();
        assertFalse(result.isDone());
        assertEquals(1, applyQueue.size());
        applyQueue.remove().run();

        assertEquals(List.of("prepare", "apply"), order);
        assertSame(failure, assertThrows(CompletionException.class, result::join).getCause());
    }
}

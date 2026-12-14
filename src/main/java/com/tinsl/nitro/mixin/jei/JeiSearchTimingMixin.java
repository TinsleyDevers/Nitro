package com.tinsl.nitro.mixin.jei;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.jei.AsyncJeiStarter;
import mezz.jei.common.util.LoggedTimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Read the existing ingredient-filter timer while Nitro owns the JEI worker. */
@Mixin(value = LoggedTimer.class, remap = false)
abstract class JeiSearchTimingMixin {
    @Unique
    private long nitro$searchStart;

    // Optimized JEI builds can reuse the receiver's local slot inside LoggedTimer.
    // Wrap the call so the receiver remains available even when the original method reuses it.
    @WrapMethod(method = "start(Ljava/lang/String;)V")
    private void nitro$startSearchTimer(String stage, Operation<Void> original) {
        original.call(stage);
        if ("Building ingredient filter".equals(stage) && AsyncJeiStarter.isJeiStartupThread()) {
            nitro$searchStart = System.nanoTime();
        }
    }

    @WrapMethod(method = "stop()V")
    private void nitro$endSearchTimer(Operation<Void> original) {
        long started = nitro$searchStart;
        nitro$searchStart = 0;
        original.call();
        if (started != 0) {
            AsyncJeiStarter.recordSearchIndexTime(System.nanoTime() - started);
        }
    }
}

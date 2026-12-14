package com.tinsl.nitro.mixin.jei;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.jei.AsyncJeiStarter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional because supported older JEI versions may use a different search backend. */
@Pseudo
@Mixin(targets = "mezz.jei.common.search.LuceneSearchStorage", remap = false)
abstract class JeiLuceneTimingMixin {
    @WrapMethod(method = "refresh()V", require = 0)
    private void nitro$timeLuceneRefresh(Operation<Void> original) {
        if (!AsyncJeiStarter.isJeiStartupThread()) {
            original.call();
            return;
        }
        long start = System.nanoTime();
        try {
            original.call();
        } finally {
            AsyncJeiStarter.recordLuceneTime(System.nanoTime() - start);
        }
    }
}

package com.tinsl.nitro.mixin.frame;

import net.minecraft.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.ThreadFactory;

/** World generation, chunk building and file work give way to the thread that draws the frame. */
@Mixin(Util.class)
public abstract class WorkerPriorityMixin {
    @ModifyArg(method = "makeExecutor", at = @At(value = "INVOKE",
        target = "Ljava/util/concurrent/ForkJoinPool;<init>(ILjava/util/concurrent/ForkJoinPool$ForkJoinWorkerThreadFactory;Ljava/lang/Thread$UncaughtExceptionHandler;Z)V"))
    private static ForkJoinPool.ForkJoinWorkerThreadFactory nitro$quietWorkers(ForkJoinPool.ForkJoinWorkerThreadFactory factory) {
        return pool -> {
            ForkJoinWorkerThread thread = factory.newThread(pool);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        };
    }

    @ModifyArg(method = "makeIoExecutor", at = @At(value = "INVOKE",
        target = "Ljava/util/concurrent/Executors;newCachedThreadPool(Ljava/util/concurrent/ThreadFactory;)Ljava/util/concurrent/ExecutorService;"))
    private static ThreadFactory nitro$quietFiles(ThreadFactory factory) {
        return task -> {
            Thread thread = factory.newThread(task);
            thread.setPriority(Thread.NORM_PRIORITY - 2);
            return thread;
        };
    }
}

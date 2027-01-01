package com.tinsl.nitro.shaders;

/** Iris's pipeline manager, asked if it has a shader pack ready that no world has used yet. */
public interface WaitingPipeline {
    boolean nitro$isWaiting();
}

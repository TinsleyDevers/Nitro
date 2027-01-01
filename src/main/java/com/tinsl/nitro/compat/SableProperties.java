package com.tinsl.nitro.compat;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Sable's physics properties on the block states. */
public final class SableProperties {
    /** Whether they match the data packs that are loaded. */
    public static volatile boolean current;

    private static Map<StateDefinition<Block, BlockState>, List<BiConsumer<BlockState, StateDefinition<Block, BlockState>>>> waiting;

    private SableProperties() {}

    /**
     * @param findBlocks goes through the definitions in order and calls {@link #later} for each block of each
     */
    public static void applyOnAllCores(Runnable findBlocks) {
        var found = new IdentityHashMap<StateDefinition<Block, BlockState>, List<BiConsumer<BlockState, StateDefinition<Block, BlockState>>>>();
        waiting = found;
        try {
            findBlocks.run();
        } finally {
            waiting = null;
        }
        // Later definitions replace what earlier ones set, so each block gets them one after another.
        found.entrySet().parallelStream().forEach(block -> {
            for (var definition : block.getValue()) {
                for (BlockState state : block.getKey().getPossibleStates()) {
                    definition.accept(state, block.getKey());
                }
            }
        });
    }

    /** @return false when the block is to be done right away */
    public static boolean later(StateDefinition<Block, BlockState> block, BiConsumer<BlockState, StateDefinition<Block, BlockState>> definition) {
        var found = waiting;
        if (found == null) {
            return false;
        }
        found.computeIfAbsent(block, unused -> new ArrayList<>(2)).add(definition);
        return true;
    }
}

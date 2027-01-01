package com.tinsl.nitro.launch;

import com.tinsl.nitro.launch.mixin.FakeConfigs;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MixinConfigIndexerTest {
    private static final int NONE = 0;
    private static final int TARGET = 1;
    private static final int MIXIN = 2;
    private static final int NOT_KNOWN_YET = -1;

    private final Object blocks = FakeConfigs.config("a.mixin.", "game.Block", "game.Level$Ticker$Entry");
    private final Object items = FakeConfigs.config("a.mixin.items.", "game.Item", "game.Block");
    private final Object loose = FakeConfigs.config("b.mix", "game.Screen");

    @Test
    void findsTheConfigsOfAClassInOrder() throws Exception {
        MixinConfigIndexer index = new MixinConfigIndexer(FakeConfigs.TYPE);
        List<Object> configs = new ArrayList<>(List.of(blocks, items, loose));
        assertEquals(List.of(blocks, items), index.configsFor(configs, "game.Block", 1));
        assertEquals(List.of(items), index.configsFor(configs, "game.Item", 1));
        assertEquals(List.of(), index.configsFor(configs, "game.Level", 1));
        assertEquals(List.of(blocks), index.configsFor(configs, "a.mixin.BlockMixin", 1));
        assertEquals(List.of(blocks, items), index.configsFor(configs, "a.mixin.items.ItemMixin", 1));
        assertEquals(List.of(loose), index.configsFor(configs, "b.mixins.ScreenMixin", 1));
    }

    @Test
    void tellsWhichClassesMixinLeavesAlone() throws Exception {
        MixinConfigIndexer index = new MixinConfigIndexer(FakeConfigs.TYPE);
        List<Object> configs = new ArrayList<>(List.of(blocks, loose));
        assertEquals(NOT_KNOWN_YET, index.mixinsOf("game.World", 1));
        index.configsFor(configs, "game.World", 1);
        assertEquals(NONE, index.mixinsOf("game.World", 1));
        assertEquals(TARGET, index.mixinsOf("game.Screen", 1));
        assertEquals(TARGET, index.mixinsOf("game.Level", 1), "a class nested in it has a mixin");
        assertEquals(TARGET, index.mixinsOf("game.Level$Ticker", 1));
        assertEquals(NONE, index.mixinsOf("game.Level$Other", 1));
        assertEquals(MIXIN, index.mixinsOf("a.mixin.BlockMixin", 1));
        assertEquals(MIXIN, index.mixinsOf("b.mixins.ScreenMixin", 1));
    }

    @Test
    void isOutOfDateWhenConfigsChange() throws Exception {
        MixinConfigIndexer index = new MixinConfigIndexer(FakeConfigs.TYPE);
        List<Object> configs = new ArrayList<>(List.of(blocks));
        index.configsFor(configs, "game.Item", 1);
        assertEquals(NONE, index.mixinsOf("game.Item", 1));
        assertEquals(NOT_KNOWN_YET, index.mixinsOf("game.Item", 2), "a config was prepared");
        configs.add(items);
        assertEquals(NOT_KNOWN_YET, index.mixinsOf("game.Item", 1), "a config was added");
        assertEquals(List.of(items), index.configsFor(configs, "game.Item", 1));
        assertEquals(TARGET, index.mixinsOf("game.Item", 1));
    }
}

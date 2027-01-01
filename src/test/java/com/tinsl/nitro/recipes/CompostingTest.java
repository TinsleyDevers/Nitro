package com.tinsl.nitro.recipes;

import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompostingTest {
    @Test
    void onlyHandsOverWhatChanged() {
        Object2FloatOpenHashMap<String> before = new Object2FloatOpenHashMap<>(Map.of("leaves", 0.3F, "stew", 0.65F, "bread", 0.85F));
        Object2FloatOpenHashMap<String> after = before.clone();
        after.put("leaves", 0.5F);
        after.put("salad", 0.4F);
        after.removeFloat("stew");

        // Another mod changed the list in the meantime.
        Object2FloatOpenHashMap<String> list = before.clone();
        list.put("bread", 1F);
        list.put("moss", 0.2F);

        Composting.putChanges(before, after, list);
        assertEquals(Map.of("leaves", 0.5F, "salad", 0.4F, "bread", 1F, "moss", 0.2F), list);
    }
}

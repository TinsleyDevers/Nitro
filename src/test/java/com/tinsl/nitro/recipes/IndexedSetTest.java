package com.tinsl.nitro.recipes;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class IndexedSetTest {
    private record Listener(int recipe, int criterion) {}

    @Test
    void elementsCanBeRemovedWhileGoingThroughThem() {
        IndexedSet<Integer, Listener> set = new IndexedSet<>(Listener::recipe);
        set.addAll(List.of(new Listener(1, 0), new Listener(1, 1), new Listener(2, 0)));
        assertFalse(set.add(new Listener(1, 0)));
        assertEquals(2, set.with(1).size());

        for (Listener listener : set.with(1)) {
            assertTrue(set.remove(listener));
            assertFalse(set.remove(listener));
        }
        assertEquals(List.of(), set.with(1));
        assertEquals(List.of(new Listener(2, 0)), List.copyOf(set));
    }

    @Test
    void findsTheSameAsASearchThroughTheWholeSet() {
        Random random = new Random(7);
        Set<Listener> plain = new HashSet<>();
        IndexedSet<Integer, Listener> indexed = new IndexedSet<>(Listener::recipe);
        for (int i = 0; i < 20_000; i++) {
            Listener listener = new Listener(random.nextInt(50), random.nextInt(8));
            if (random.nextBoolean()) {
                assertEquals(plain.add(listener), indexed.add(listener));
            } else {
                assertEquals(plain.remove(listener), indexed.remove(listener));
            }
            int recipe = random.nextInt(50);
            Set<Listener> expected = new HashSet<>(plain);
            expected.removeIf(other -> other.recipe() != recipe);
            assertEquals(expected, new HashSet<>(indexed.with(recipe)));
        }
        assertEquals(plain, indexed);
    }
}

package com.tinsl.nitro.recipes;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReachableTest {
    private record Recipe(String makes, List<Set<String>> needs) {}

    private static Set<Recipe> keep(Set<String> known, Recipe... recipes) {
        Set<Recipe> left = new HashSet<>(List.of(recipes));
        Reachable.keep(known, left, Recipe::needs, Recipe::makes);
        return left;
    }

    @Test
    void followsChains() {
        Recipe planks = new Recipe("planks", List.of(Set.of("log")));
        Recipe chest = new Recipe("chest", List.of(Set.of("planks"), Set.of("planks", "iron")));
        Recipe hopper = new Recipe("hopper", List.of(Set.of("chest"), Set.of("iron")));
        assertEquals(Set.of(planks, chest), keep(Set.of("log"), planks, chest, hopper));
    }

    @Test
    void aCircleIsNotAStart() {
        Recipe block = new Recipe("block", List.of(Set.of("ingot")));
        Recipe ingot = new Recipe("ingot", List.of(Set.of("block")));
        assertEquals(Set.of(), keep(Set.of("log"), block, ingot));
        assertEquals(Set.of(block, ingot), keep(Set.of("ingot"), block, ingot));
    }

    @Test
    void nothingNeededIsAlwaysPossible() {
        Recipe free = new Recipe("free", List.of());
        Recipe from = new Recipe("from", List.of(Set.of("free")));
        Recipe never = new Recipe("never", List.of(Set.of()));
        assertEquals(Set.of(free, from), keep(Set.of(), free, from, never));
    }

    /** Against trying every recipe again and again until nothing changes. */
    @Test
    void sameAsTheSlowWay() {
        Random random = new Random(5);
        for (int round = 0; round < 200; round++) {
            Set<Recipe> recipes = new HashSet<>();
            for (int i = 0; i < 60; i++) {
                List<Set<String>> needs = new java.util.ArrayList<>();
                for (int n = random.nextInt(4); n > 0; n--) {
                    Set<String> choices = new HashSet<>();
                    for (int c = random.nextInt(3); c >= 0; c--) {
                        choices.add("i" + random.nextInt(50));
                    }
                    needs.add(choices);
                }
                recipes.add(new Recipe("i" + random.nextInt(50), needs));
            }
            Set<String> have = new HashSet<>(Set.of("i1", "i2", "i3"));
            Set<Recipe> possible = new HashSet<>();
            boolean more = true;
            while (more) {
                more = false;
                for (Recipe r : recipes) {
                    if (!possible.contains(r) && r.needs.stream().allMatch(c -> c.stream().anyMatch(have::contains))) {
                        possible.add(r);
                        have.add(r.makes);
                        more = true;
                    }
                }
            }
            Reachable.keep(Set.of("i1", "i2", "i3"), recipes, Recipe::needs, Recipe::makes);
            assertEquals(possible, recipes);
        }
    }
}

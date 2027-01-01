package com.tinsl.nitro.recipes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Which recipes can be made at all, starting from a set of known items. */
public final class Reachable {
    private Reachable() {}

    private static final class Open<R> {
        final R recipe;
        int unmet;

        Open(R recipe) {
            this.recipe = recipe;
        }
    }

    private static final class Need<R> {
        final Open<R> of;
        boolean met;

        Need(Open<R> of) {
            this.of = of;
        }
    }

    /**
     * Removes the recipes that need something which neither is known nor can be made from what is.
     *
     * @param needs  for each ingredient, the items that will do
     * @param result the item a recipe makes
     */
    public static <R, I> void keep(Collection<I> known, Set<R> recipes, Function<R, ? extends List<? extends Collection<I>>> needs, Function<R, I> result) {
        Map<I, List<Need<R>>> waiting = new HashMap<>();
        Map<R, Open<R>> open = new IdentityHashMap<>();
        Set<I> reached = new HashSet<>(known);
        Deque<I> next = new ArrayDeque<>(reached);
        for (R recipe : recipes) {
            Open<R> entry = new Open<>(recipe);
            for (Collection<I> choices : needs.apply(recipe)) {
                Need<R> need = new Need<>(entry);
                entry.unmet++;
                for (I item : choices) {
                    waiting.computeIfAbsent(item, k -> new ArrayList<>()).add(need);
                }
            }
            open.put(recipe, entry);
            if (entry.unmet == 0 && reached.add(result.apply(recipe))) {
                next.add(result.apply(recipe));
            }
        }
        for (I item = next.poll(); item != null; item = next.poll()) {
            List<Need<R>> needing = waiting.remove(item);
            if (needing == null) {
                continue;
            }
            for (Need<R> need : needing) {
                if (need.met) {
                    continue;
                }
                need.met = true;
                if (--need.of.unmet == 0) {
                    I made = result.apply(need.of.recipe);
                    if (reached.add(made)) {
                        next.add(made);
                    }
                }
            }
        }
        recipes.removeIf(recipe -> open.get(recipe).unmet > 0);
    }
}

package com.tinsl.nitro.compat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Field Guide's entries by every name they can be asked for. The guide goes through all entries for each
 * lookup and puts each one's name together again to compare it, for thousands of lookups.
 *
 * @param <I> an id
 */
public final class GuideIds<I> {
    /** What an entry is called: its own id, and for entries of a data pack the one they are saved under. */
    public record Names<I>(I id, I saved, I shown) {}

    private final Map<I, I> byId = new HashMap<>();
    private final Map<I, I> byRawId = new HashMap<>();
    private final Function<I, I> raw;

    public GuideIds(Collection<? extends Collection<?>> categories, Function<Object, Names<I>> names, Function<I, I> raw) {
        this.raw = raw;
        for (Collection<?> entries : categories) {
            for (Object entry : entries) {
                Names<I> each = names.apply(entry);
                add(byId, each.id, each.id);
                add(byId, each.saved, each.saved);
                add(byRawId, each.id == null ? null : raw.apply(each.id), each.id);
                if (each.saved != null) {
                    add(byRawId, each.shown == null ? null : raw.apply(each.shown), each.saved);
                    add(byRawId, raw.apply(each.saved), each.saved);
                }
            }
        }
    }

    private static <I> void add(Map<I, I> map, I key, I value) {
        if (key != null) {
            map.putIfAbsent(key, value);
        }
    }

    /**
     * @param others the same id written in other ways, in the order they are to be tried
     * @return the entry's name, or null if there is no such entry
     */
    public I find(I id, List<I> others) {
        List<I> order = new ArrayList<>(others);
        order.add(0, id);
        for (I each : order) {
            I found = byId.get(each);
            if (found != null) {
                return found;
            }
        }
        I rawId = raw.apply(id);
        return rawId == null ? null : byRawId.get(rawId);
    }
}

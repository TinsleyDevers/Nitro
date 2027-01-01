package com.tinsl.nitro.recipes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** A set whose elements can also be found by a key that several of them may share. */
public class IndexedSet<K, V> extends HashSet<V> {
    private final transient Function<V, K> key;
    private final transient Map<K, List<V>> byKey = new HashMap<>();

    public IndexedSet(Function<V, K> key) {
        this.key = key;
    }

    @Override
    public boolean add(V value) {
        if (!super.add(value)) {
            return false;
        }
        byKey.computeIfAbsent(key.apply(value), unused -> new ArrayList<>(1)).add(value);
        return true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean remove(Object value) {
        if (!super.remove(value)) {
            return false;
        }
        K itsKey = key.apply((V) value);
        List<V> sharing = byKey.get(itsKey);
        sharing.remove(value);
        if (sharing.isEmpty()) {
            byKey.remove(itsKey);
        }
        return true;
    }

    @Override
    public void clear() {
        super.clear();
        byKey.clear();
    }

    /** A copy, so that elements may be removed while going through it. */
    public List<V> with(K wanted) {
        return List.copyOf(byKey.getOrDefault(wanted, List.of()));
    }
}

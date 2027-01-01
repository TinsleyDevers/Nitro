package com.tinsl.nitro.client;

import com.google.common.collect.Iterators;
import com.google.common.collect.Lists;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The location of the model of every block state and item, close to five million in a big pack.
 *
 * ModernFix collects them in a hash set. Filling it takes seconds, and every mod that walks the models
 * then jumps all over memory. Here they lie in one array per block, which is quick to make on several
 * threads and quick to go through, and a look-up only needs the block and its few variant names.
 */
public final class ModelLocations extends AbstractSet<ModelResourceLocation> {
    private static final String INVENTORY = "inventory";
    private static final ResourceLocation ANY = ResourceLocation.withDefaultNamespace("block");

    /** The variant names of all blocks with the same properties. */
    static final class Variants {
        final String[] names;
        private volatile Set<String> lookup;

        Variants(String[] names) {
            this.names = names;
        }

        boolean contains(String variant) {
            if (names.length < 9) {
                for (String name : names) {
                    if (name.equals(variant)) {
                        return true;
                    }
                }
                return false;
            }
            Set<String> set = lookup;
            if (set == null) {
                lookup = set = new HashSet<>(Arrays.asList(names));
            }
            return set.contains(variant);
        }
    }

    private final Map<ResourceLocation, Variants> blocks;
    private final Map<String, List<ModelResourceLocation[]>> byNamespace = new HashMap<>();
    private final ModelResourceLocation[][] groups;
    private final Set<ResourceLocation> items;
    /** Models that belong to no block or item: whatever is in the registry, and loose item model files. */
    private final Set<ModelResourceLocation> others = new LinkedHashSet<>();
    private final int registered;

    /** @param items ids that have an "inventory" model */
    ModelLocations(List<ResourceLocation> ids, List<Variants> variants, Set<ResourceLocation> items) {
        this.blocks = new HashMap<>(ids.size() * 4 / 3 + 1);
        this.items = items;
        Map<String, List<ResourceLocation>> itemsByNamespace = new HashMap<>();
        for (ResourceLocation item : items) {
            itemsByNamespace.computeIfAbsent(item.getNamespace(), unused -> new ArrayList<>()).add(item);
        }
        List<List<ResourceLocation>> itemGroups = new ArrayList<>(itemsByNamespace.values());

        groups = new ModelResourceLocation[ids.size() + itemGroups.size()][];
        IntStream.range(0, groups.length).parallel().forEach(i -> groups[i] = i < ids.size()
            ? states(ids.get(i), variants.get(i)) : inventory(itemGroups.get(i - ids.size())));

        int count = 0;
        for (int i = 0; i < groups.length; i++) {
            count += groups[i].length;
            if (i < ids.size()) {
                blocks.put(ids.get(i), variants.get(i));
            }
            if (groups[i].length > 0) {
                byNamespace.computeIfAbsent(groups[i][0].id().getNamespace(), unused -> new ArrayList<>()).add(groups[i]);
            }
        }
        registered = count;
    }

    /** All blocks and items there are. The registries have to be frozen. */
    public static ModelLocations ofRegistries() {
        List<ResourceLocation> ids = new ArrayList<>(BuiltInRegistries.BLOCK.size());
        List<Variants> variants = new ArrayList<>(BuiltInRegistries.BLOCK.size());
        Map<Property<?>, List<String>> options = new HashMap<>();
        Map<List<List<String>>, Variants> known = new HashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            List<List<String>> properties = new ArrayList<>();
            for (Property<?> property : block.defaultBlockState().getValues().keySet()) {
                properties.add(options.computeIfAbsent(property, ModelLocations::options));
            }
            ids.add(BuiltInRegistries.BLOCK.getKey(block));
            variants.add(known.computeIfAbsent(properties, ModelLocations::variants));
        }
        return new ModelLocations(ids, variants, new HashSet<>(BuiltInRegistries.ITEM.keySet()));
    }

    private static <T extends Comparable<T>> List<String> options(Property<T> property) {
        List<String> options = new ArrayList<>();
        for (T value : property.getPossibleValues()) {
            options.add(property.getName() + "=" + property.getName(value));
        }
        return options;
    }

    static Variants variants(List<List<String>> properties) {
        List<List<String>> combinations = Lists.cartesianProduct(properties);
        String[] names = new String[combinations.size()];
        for (int i = 0; i < names.length; i++) {
            // the names are the same strings the locations end up with, FerriteCore swaps in its own
            names[i] = new ModelResourceLocation(ANY, String.join(",", combinations.get(i))).variant();
        }
        return new Variants(names);
    }

    private static ModelResourceLocation[] states(ResourceLocation id, Variants variants) {
        ModelResourceLocation[] states = new ModelResourceLocation[variants.names.length];
        for (int i = 0; i < states.length; i++) {
            states[i] = new ModelResourceLocation(id, variants.names[i]);
        }
        return states;
    }

    private static ModelResourceLocation[] inventory(List<ResourceLocation> items) {
        ModelResourceLocation[] models = new ModelResourceLocation[items.size()];
        for (int i = 0; i < models.length; i++) {
            models[i] = new ModelResourceLocation(items.get(i), INVENTORY);
        }
        return models;
    }

    private boolean registered(ModelResourceLocation model) {
        if (INVENTORY.equals(model.variant()) && items.contains(model.id())) {
            return true;
        }
        Variants variants = blocks.get(model.id());
        return variants != null && variants.contains(model.variant());
    }

    @Override
    public boolean contains(Object o) {
        return o instanceof ModelResourceLocation model && (registered(model) || others.contains(model));
    }

    @Override
    public boolean add(ModelResourceLocation model) {
        return !registered(model) && others.add(model);
    }

    @Override
    public boolean addAll(Collection<? extends ModelResourceLocation> models) {
        boolean changed = false;
        for (ModelResourceLocation model : models) {
            changed |= add(model);
        }
        return changed;
    }

    @Override
    public Iterator<ModelResourceLocation> iterator() {
        return Iterators.concat(registered(), others.iterator());
    }

    /** The models of blocks and items only. */
    Groups registered() {
        return new Groups(List.of(groups));
    }

    Set<ModelResourceLocation> others() {
        return others;
    }

    @Override
    public int size() {
        return registered + others.size();
    }

    int registeredSize() {
        return registered;
    }

    /** The models of some mods, without going through those of all the others. */
    Set<ModelResourceLocation> of(Set<String> namespaces) {
        List<ModelResourceLocation[]> found = new ArrayList<>();
        int count = 0;
        for (String namespace : namespaces) {
            for (ModelResourceLocation[] group : byNamespace.getOrDefault(namespace, List.of())) {
                found.add(group);
                count += group.length;
            }
        }
        List<ModelResourceLocation> loose = new ArrayList<>();
        for (ModelResourceLocation model : others) {
            if (namespaces.contains(model.id().getNamespace())) {
                loose.add(model);
            }
        }
        int size = count + loose.size();
        return new AbstractSet<>() {
            @Override
            public Iterator<ModelResourceLocation> iterator() {
                return Iterators.concat(new Groups(found), loose.iterator());
            }

            @Override
            public boolean contains(Object o) {
                return o instanceof ModelResourceLocation model && namespaces.contains(model.id().getNamespace())
                    && ModelLocations.this.contains(model);
            }

            @Override
            public int size() {
                return size;
            }
        };
    }

    static final class Groups implements Iterator<ModelResourceLocation> {
        private final List<ModelResourceLocation[]> groups;
        private ModelResourceLocation[] group = {};
        private int next;
        private int at;

        Groups(List<ModelResourceLocation[]> groups) {
            this.groups = groups;
        }

        /** Leaves out the other states of a block, if the last model was one of its states. */
        void skipRestOf(ResourceLocation block) {
            if (at > 0 && group[0].id().equals(block) && group[group.length - 1].id().equals(block)) {
                at = group.length;
            }
        }

        @Override
        public boolean hasNext() {
            while (at == group.length) {
                if (next == groups.size()) {
                    return false;
                }
                group = groups.get(next++);
                at = 0;
            }
            return true;
        }

        @Override
        public ModelResourceLocation next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            return group[at++];
        }
    }
}

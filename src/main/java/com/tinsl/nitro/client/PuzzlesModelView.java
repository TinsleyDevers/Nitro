package com.tinsl.nitro.client;

import com.google.common.collect.Iterators;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Read-only view of ModernFix's model universe filtered down to what Puzzles Lib's own
 * {@code getTopLevelModelLocations} would contain: block-state variants of registered blocks,
 * "inventory" variants of registered items, plus the three fixed entries Puzzles adds itself.
 *
 * The first iteration snapshots the filtered result into a flat list (one pass over the 4-million
 * entry linked hash set, ~0.8 s); the four Puzzles passes then iterate the array, which is an order
 * of magnitude cheaper than walking the hash set each time. Only iteration is used by Puzzles Lib.
 */
public final class PuzzlesModelView extends AbstractSet<ModelResourceLocation> {
    private static final List<ModelResourceLocation> EXTRAS = List.of(
        ModelBakery.MISSING_MODEL_VARIANT, ItemRenderer.TRIDENT_IN_HAND_MODEL, ItemRenderer.SPYGLASS_IN_HAND_MODEL);
    private record Pass(Thread thread, ModelLocations.Groups models) {}

    /** The last pass that was started. */
    private static volatile Pass pass;
    private final Set<ModelResourceLocation> universe;
    private volatile List<ModelResourceLocation> snapshot;

    public PuzzlesModelView(Set<ModelResourceLocation> universe) {
        this.universe = universe;
    }

    static boolean accept(ModelResourceLocation loc) {
        String variant = loc.variant();
        if ("inventory".equals(variant)) {
            return BuiltInRegistries.ITEM.containsKey(loc.id());
        }
        if ("standalone".equals(variant)) {
            return false;
        }
        return BuiltInRegistries.BLOCK.containsKey(loc.id());
    }

    private List<ModelResourceLocation> items() {
        List<ModelResourceLocation> s = snapshot;
        if (s != null) {
            return s;
        }
        synchronized (this) {
            if (snapshot != null) {
                return snapshot;
            }
            List<ModelResourceLocation> out = new ArrayList<>(universe.size() + EXTRAS.size());
            // consecutive entries share their block id object (all states of one block), so the
            // registry lookup happens once per run of equal ids instead of once per state
            ResourceLocation lastId = null;
            boolean lastAccepted = false;
            for (ModelResourceLocation l : universe) {
                String variant = l.variant();
                boolean ok;
                if ("inventory".equals(variant) || "standalone".equals(variant)) {
                    ok = accept(l);
                } else if (l.id() == lastId) {
                    ok = lastAccepted;
                } else {
                    ok = accept(l);
                    lastId = l.id();
                    lastAccepted = ok;
                }
                if (ok) {
                    out.add(l);
                }
            }
            for (ModelResourceLocation extra : EXTRAS) {
                if (!(accept(extra) && universe.contains(extra))) {
                    out.add(extra);
                }
            }
            snapshot = Collections.unmodifiableList(out);
            return snapshot;
        }
    }

    @Override
    public Iterator<ModelResourceLocation> iterator() {
        if (universe instanceof ModelLocations models) {
            ModelLocations.Groups registered = models.registered();
            pass = new Pass(Thread.currentThread(), registered);
            return Iterators.concat(registered, loose(models).iterator());
        }
        return items().iterator();
    }

    /**
     * Lets the mod that is going through the models skip the other states of the block it was just asked about.
     * Every pass is for one listener of one mod.
     */
    public static void skipRestOf(ResourceLocation block) {
        Pass running = pass;
        if (running != null && running.thread == Thread.currentThread()) {
            running.models.skipRestOf(block);
        }
    }

    static void release() {
        pass = null;
    }

    /** What is not listed with its block or item already. */
    private List<ModelResourceLocation> loose(ModelLocations models) {
        List<ModelResourceLocation> loose = snapshot;
        if (loose == null) {
            loose = new ArrayList<>();
            for (ModelResourceLocation model : models.others()) {
                if (accept(model)) {
                    loose.add(model);
                }
            }
            for (ModelResourceLocation extra : EXTRAS) {
                if (!(accept(extra) && universe.contains(extra))) {
                    loose.add(extra);
                }
            }
            snapshot = loose;
        }
        return loose;
    }

    @Override
    public boolean contains(Object o) {
        return o instanceof ModelResourceLocation l && ((accept(l) && universe.contains(l)) || EXTRAS.contains(l));
    }

    @Override
    public int size() {
        if (universe instanceof ModelLocations models) {
            return models.registeredSize() + loose(models).size();
        }
        return items().size();
    }
}

package com.tinsl.nitro.client.model;

import com.tinsl.nitro.Nitro;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.multipart.MultiPart;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.UnbakedModel;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Baked results of the shared blockstate models during one bakeModels() pass. All states of a fence
 * point at one MultiPart object and get equal models out of it, so it is baked once.
 *
 * Only vanilla's two blockstate types are kept: their output depends on nothing but the object
 * itself. A mod's own model type may look at the name it is baked for.
 */
public final class BakeMemo {
    public interface Holder {
        /** @return null outside bakeModels() */
        BakeMemo nitro$bakes();
    }

    private final Thread owner = Thread.currentThread();
    private final Map<UnbakedModel, BakedModel> baked = new IdentityHashMap<>();
    private int reused;

    public boolean covers(UnbakedModel model) {
        return Thread.currentThread() == owner && (model.getClass() == MultiVariant.class || model.getClass() == MultiPart.class);
    }

    public BakedModel find(UnbakedModel model) {
        BakedModel found = baked.get(model);
        if (found != null) {
            reused++;
        }
        return found;
    }

    public void keep(UnbakedModel model, BakedModel result) {
        if (result != null) {
            baked.put(model, result);
        }
    }

    public void report() {
        Nitro.LOGGER.info("Nitro: baked {} blockstate models once and reused them {} times", baked.size(), reused);
    }
}

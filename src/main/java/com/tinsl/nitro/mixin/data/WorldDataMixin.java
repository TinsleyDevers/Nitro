package com.tinsl.nitro.mixin.data;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.data.DataAhead;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(WorldLoader.class)
public abstract class WorldDataMixin {
    /** The first thing that happens once the packs are complete: KubeJS and Moonlight have added theirs. */
    @WrapMethod(method = "loadAndReplaceLayer")
    private static LayeredRegistryAccess<RegistryLayer> nitro$readAhead(ResourceManager packs, LayeredRegistryAccess<RegistryLayer> known, RegistryLayer layer,
                                                                        List<RegistryDataLoader.RegistryData<?>> kinds,
                                                                        Operation<LayeredRegistryAccess<RegistryLayer>> original) {
        DataAhead.start(packs);
        try {
            return original.call(packs, known, layer, kinds);
        } catch (RuntimeException | Error e) {
            DataAhead.done(packs);
            throw e;
        }
    }
}

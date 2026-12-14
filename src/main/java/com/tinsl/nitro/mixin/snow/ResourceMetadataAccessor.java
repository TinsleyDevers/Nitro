package com.tinsl.nitro.mixin.snow;

import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Resource.class)
public interface ResourceMetadataAccessor {
    @Accessor("metadataSupplier")
    IoSupplier<ResourceMetadata> nitro$metadataSupplier();
}

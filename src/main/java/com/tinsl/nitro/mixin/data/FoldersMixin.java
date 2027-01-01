package com.tinsl.nitro.mixin.data;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.data.DataAhead;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;
import java.util.Map;

@Mixin(FileToIdConverter.class)
public abstract class FoldersMixin {
    @Shadow @Final private String prefix;
    @Shadow @Final private String extension;

    @WrapMethod(method = "listMatchingResources")
    private Map<ResourceLocation, Resource> nitro$files(ResourceManager packs, Operation<Map<ResourceLocation, Resource>> original) {
        Map<ResourceLocation, Resource> known = extension.equals(".json") ? DataAhead.files(packs, prefix) : null;
        return known != null ? known : original.call(packs);
    }

    @WrapMethod(method = "listMatchingResourceStacks")
    private Map<ResourceLocation, List<Resource>> nitro$stacks(ResourceManager packs, Operation<Map<ResourceLocation, List<Resource>>> original) {
        Map<ResourceLocation, List<Resource>> known = extension.equals(".json") ? DataAhead.stacks(packs, prefix) : null;
        return known != null ? known : original.call(packs);
    }
}

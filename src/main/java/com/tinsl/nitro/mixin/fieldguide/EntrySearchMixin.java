package com.tinsl.nitro.mixin.fieldguide;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.compat.GuideIds;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** See {@link GuideIds}. The index lives from one round of sorting entries into categories to the next. */
@Mixin(targets = "com.evandev.fieldguide.server.ServerFieldGuideManager", remap = false)
public abstract class EntrySearchMixin {
    @Unique private volatile GuideIds<ResourceLocation> nitro$ids;
    @Unique private volatile boolean nitro$sorted;

    @Inject(method = "resolveAllCategories", at = @At("HEAD"))
    private void nitro$sorting(CallbackInfo callback) {
        nitro$sorted = false;
        nitro$ids = null;
    }

    @Inject(method = "resolveAllCategories", at = @At("RETURN"))
    private void nitro$sorted(CallbackInfo callback) {
        nitro$sorted = true;
    }

    @WrapOperation(method = "lambda$findCanonicalEntryId$0", at = @At(value = "INVOKE",
        target = "Lcom/evandev/fieldguide/entry/EntryResolver;findCanonicalEntryId(Ljava/util/Map;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation nitro$lookUp(Map<ResourceLocation, List<Object>> categories, ResourceLocation id, Operation<ResourceLocation> original) {
        if (!nitro$sorted) {
            return original.call(categories, id);
        }
        GuideIds<ResourceLocation> ids = nitro$ids;
        if (ids == null) {
            Function<Object, GuideIds.Names<ResourceLocation>> names = entry -> {
                GuideEntryAccess saved = entry instanceof GuideEntryAccess guide ? guide : null;
                return new GuideIds.Names<>(EntryNames.getEntryId(entry, true), saved == null ? null : saved.nitro$id(), saved == null ? null : saved.nitro$displayId());
            };
            ids = new GuideIds<>(categories.values(), names, EntryNames::getRawId);
            nitro$ids = ids;
        }
        return ids.find(id, nitro$otherWays(id));
    }

    @Unique
    private static List<ResourceLocation> nitro$otherWays(ResourceLocation id) {
        List<ResourceLocation> ways = new ArrayList<>();
        String path = id.getPath();
        for (String type : List.of("entity", "item", "block")) {
            if (path.startsWith(type + "/")) {
                ways.add(ResourceLocation.fromNamespaceAndPath(type, id.getNamespace() + "/" + path.substring(type.length() + 1)));
            }
        }
        ResourceLocation raw = EntryNames.getRawId(id);
        if (raw != null) {
            String name = raw.getNamespace() + "/" + raw.getPath();
            for (String type : List.of("entity", "block", "item")) {
                if (id.getNamespace().equals(type) || path.startsWith(type + "/")) {
                    ways.add(ResourceLocation.fromNamespaceAndPath(type, name));
                    break;
                }
            }
            for (String type : List.of("entity", "block", "item")) {
                ways.add(ResourceLocation.fromNamespaceAndPath(type, name));
            }
        }
        return ways;
    }
}

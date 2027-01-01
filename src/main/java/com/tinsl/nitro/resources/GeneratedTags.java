package com.tinsl.nitro.resources;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagBuilder;
import net.minecraft.tags.TagEntry;
import org.apache.logging.log4j.LogManager;

/** See {@link com.tinsl.nitro.mixin.moonlight.SeparateTagsMixin}. */
public final class GeneratedTags {
    private GeneratedTags() {}

    /** Another builder of the same kind with the same entries, or the same builder if it can't be copied. */
    public static TagBuilder copy(TagBuilder original, ResourceLocation id) {
        TagBuilder copy;
        try {
            copy = (TagBuilder) original.getClass().getMethod("of", ResourceLocation.class).invoke(null, id);
        } catch (ReflectiveOperationException | ClassCastException e) {
            LogManager.getLogger("Nitro").debug("Nitro: could not copy the generated tag {}", id, e);
            return original;
        }
        for (TagEntry entry : original.build()) {
            copy.add(entry);
        }
        return copy;
    }
}

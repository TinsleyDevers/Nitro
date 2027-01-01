package com.tinsl.nitro.resources;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class GeneratedTagsTest {
    private static final ResourceLocation PLANKS = ResourceLocation.parse("minecraft:planks");

    /** Made the way Moonlight's is. */
    public static class NamedTag extends TagBuilder {
        final ResourceLocation id;

        NamedTag(ResourceLocation id) {
            this.id = id;
        }

        public static NamedTag of(ResourceLocation id) {
            return new NamedTag(id);
        }
    }

    @Test
    void whatIsAddedToTheCopyStaysThere() {
        TagBuilder blocks = NamedTag.of(PLANKS).addElement(ResourceLocation.parse("a:planks")).addOptionalTag(ResourceLocation.parse("b:all"));
        TagBuilder items = GeneratedTags.copy(blocks, PLANKS);
        assertNotSame(blocks, items);
        assertEquals(PLANKS, ((NamedTag) items).id);
        assertEquals(blocks.build().toString(), items.build().toString());

        items.addElement(ResourceLocation.parse("c:beam"));
        assertEquals(2, blocks.build().size());
        assertEquals(3, items.build().size());
    }

    @Test
    void anUnknownKindIsLeftAlone() {
        TagBuilder plain = TagBuilder.create();
        assertSame(plain, GeneratedTags.copy(plain, PLANKS));
    }
}

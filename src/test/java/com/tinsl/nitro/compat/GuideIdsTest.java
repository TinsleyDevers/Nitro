package com.tinsl.nitro.compat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuideIdsTest {
    private static final String[] KINDS = {"entity:", "item:", "block:", ""};

    private static String raw(String id) {
        return id == null ? null : id.substring(id.indexOf(':') + 1);
    }

    private static String name(Random random) {
        return KINDS[random.nextInt(4)] + random.nextInt(12);
    }

    /** Against going through all entries for each name, the way the guide does. */
    @Test
    @SuppressWarnings("unchecked")
    void findsTheFirstMatch() {
        Random random = new Random(3);
        for (int round = 0; round < 300; round++) {
            List<List<GuideIds.Names<String>>> categories = new ArrayList<>();
            for (int c = 0; c < 3; c++) {
                List<GuideIds.Names<String>> entries = new ArrayList<>();
                for (int e = 0; e < 8; e++) {
                    boolean saved = random.nextInt(3) == 0;
                    entries.add(new GuideIds.Names<>(random.nextInt(8) == 0 ? null : name(random), saved ? name(random) : null,
                        saved && random.nextBoolean() ? name(random) : null));
                }
                categories.add(entries);
            }
            GuideIds<String> ids = new GuideIds<>(categories, entry -> (GuideIds.Names<String>) entry, GuideIdsTest::raw);
            for (int i = 0; i < 12; i++) {
                for (String kind : KINDS) {
                    List<String> others = List.of("item:" + i, "block:" + i);
                    assertEquals(slow(categories, kind + i, others), ids.find(kind + i, others));
                }
            }
        }
    }

    private static String slow(List<List<GuideIds.Names<String>>> categories, String id, List<String> others) {
        List<String> order = new ArrayList<>(others);
        order.add(0, id);
        for (String each : order) {
            for (List<GuideIds.Names<String>> entries : categories) {
                for (GuideIds.Names<String> entry : entries) {
                    if (each.equals(entry.id()) || each.equals(entry.saved())) {
                        return each;
                    }
                }
            }
        }
        for (List<GuideIds.Names<String>> entries : categories) {
            for (GuideIds.Names<String> entry : entries) {
                if (Objects.equals(raw(id), raw(entry.id()))) {
                    return entry.id();
                }
                if (entry.saved() != null && (raw(id).equals(raw(entry.shown())) || raw(id).equals(raw(entry.saved())))) {
                    return entry.saved();
                }
            }
        }
        return null;
    }
}

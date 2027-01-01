package com.tinsl.nitro.recipes;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeywordsTest {
    private static final String[] PARTS = {"oak", "stripped", "_", "_log", "_wood", "wood", "_stem", "_hyphae", "_block",
        "bioshroom", "/", "2", "tea", "steak", "meat", "crop", "crops", "seed", "c:", "chicken", "block", "-", "A"};

    @Test
    void findsTheSameWordsAsThePattern() {
        Random random = new Random(7);
        for (int i = 0; i < 200_000; i++) {
            String text = random(random);
            for (String word : List.of("tea", "meat", "crop", "seed", "oak")) {
                boolean expected = Pattern.compile("(?<![a-zA-Z])" + Pattern.quote(word) + "(?![a-zA-Z])").matcher(text).find();
                assertEquals(expected, Keywords.has(text, word), () -> word + " in " + text);
            }
        }
    }

    @Test
    void looksThroughTheTagsToo() {
        assertTrue(Keywords.any("mug", List.of("c:drinks/tea"), "milk", "tea"));
        assertFalse(Keywords.any("steak", List.of("c:steaks"), "tea"));
        assertFalse(Keywords.any("teatea", List.of(), "tea"));
    }

    /** The patterns of Create 6.0.10. */
    @Test
    void neverSkipsWoodCreateWouldFind() {
        Pattern[] create = {
            Pattern.compile("(\\w*)??stripped_(\\w*)(_log|_wood|_stem|_hyphae|_block|(?<!_)wood)()$"),
            Pattern.compile("(\\w*)(_log|_wood|_stem|_hyphae|_block|(?<!_)wood)(\\w*)_stripped(\\w*)"),
            Pattern.compile("^(?!stripped_)([a-z_]+)(_log|_wood|_stem|_hyphae|(?<!bioshroom)_block)(([a-z_]+)(?<!_stripped))?$")};
        Random random = new Random(11);
        int found = 0;
        for (int i = 0; i < 200_000; i++) {
            String path = random(random);
            for (Pattern pattern : create) {
                if (pattern.matcher(path).find()) {
                    found++;
                    assertTrue(Keywords.maybeWood(path), path);
                }
            }
        }
        assertTrue(found > 10_000, "only " + found + " matches, the test checks too little");
    }

    private static String random(Random random) {
        StringBuilder text = new StringBuilder();
        for (int i = 1 + random.nextInt(6); i > 0; i--) {
            text.append(PARTS[random.nextInt(PARTS.length)]);
        }
        return text.toString();
    }
}

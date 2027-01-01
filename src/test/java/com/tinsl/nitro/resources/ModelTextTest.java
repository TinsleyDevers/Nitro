package com.tinsl.nitro.resources;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelTextTest {
    private static final String[] PARTS = {"{", "}", "\"", "\"parent\":", " ", "\n", "\r\n", "\t", "\u000b", "\u0085", "a:block/b", ",", "x"};

    @Test
    void agreesWithThePattern() {
        Pattern pattern = Pattern.compile(ModelText.ONLY_PARENT);
        Random random = new Random(3);
        int yes = 0;
        for (int i = 0; i < 300_000; i++) {
            StringBuilder text = new StringBuilder(random.nextInt(4) > 0 ? "{\"parent\":" : "");
            for (int part = random.nextInt(7); part > 0; part--) {
                text.append(PARTS[random.nextInt(PARTS.length)]);
            }
            if (random.nextInt(4) > 0) {
                text.append("\"}");
            }
            boolean expected = pattern.matcher(text).matches();
            yes += expected ? 1 : 0;
            assertEquals(expected, ModelText.onlyParent(text.toString()), text.toString());
        }
        assertTrue(yes > 1000, "only " + yes);
    }
}

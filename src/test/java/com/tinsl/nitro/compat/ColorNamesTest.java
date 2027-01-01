package com.tinsl.nitro.compat;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorNamesTest {
    private static final List<String> COLORS = List.of("red", "blue", "light_blue", "gray", "");

    @Test
    void agreesWithTryingEveryColor() {
        ColorNames names = new ColorNames(COLORS);
        for (String name : List.of("red_wool", "wool_red", "light_blue_bed", "bed_light_blue", "redstone_lamp", "infrared", "red", "stone",
            "blue", "_wool", "wool_", "bored_gray_x", "x_gray_y", "gray_", "_gray", "very_light_blue_thing", "a__b", "red_")) {
            boolean expected = COLORS.stream().anyMatch(color -> name.startsWith(color + "_") || name.endsWith("_" + color));
            assertEquals(expected, names.isAtAnEndOf(name), name);
        }
    }
}

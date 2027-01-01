package com.tinsl.nitro.compat;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** Finds names like {@code light_blue_wool} or {@code wool_red}. */
public final class ColorNames {
    private final Set<String> colors;
    private final int longest;

    public ColorNames(Collection<String> colors) {
        this.colors = new HashSet<>(colors);
        this.longest = colors.stream().mapToInt(String::length).max().orElse(0);
    }

    public boolean isAtAnEndOf(String name) {
        for (int i = name.indexOf('_'); i >= 0; i = name.indexOf('_', i + 1)) {
            if (i <= longest && colors.contains(name.substring(0, i))
                || name.length() - i - 1 <= longest && colors.contains(name.substring(i + 1))) {
                return true;
            }
        }
        return false;
    }
}

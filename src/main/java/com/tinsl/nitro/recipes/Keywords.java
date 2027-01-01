package com.tinsl.nitro.recipes;

import java.util.List;

/** Whole-word search in ids and tags, for mods that run a regular expression for every word on every item. */
public final class Keywords {
    private Keywords() {}

    /** @return whether one of the words is in the name or a tag with no letter right before or after it */
    public static boolean any(String name, List<String> tags, String... words) {
        for (String word : words) {
            if (has(name, word)) {
                return true;
            }
            for (int i = 0, size = tags.size(); i < size; i++) {
                if (has(tags.get(i), word)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean has(String text, String word) {
        for (int at = text.indexOf(word); at >= 0; at = text.indexOf(word, at + 1)) {
            int end = at + word.length();
            if ((at == 0 || !letter(text.charAt(at - 1))) && (end == text.length() || !letter(text.charAt(end)))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether one of the three patterns Create finds logs and wood with could match. All of them need one
     * of these words, and the one for wood that is not stripped takes nothing but small letters and "_".
     */
    public static boolean maybeWood(String path) {
        if (!path.contains("wood") && !path.contains("_log") && !path.contains("_stem") && !path.contains("_hyphae")
            && !path.contains("_block")) {
            return false;
        }
        return path.contains("stripped") || plain(path);
    }

    private static boolean plain(String path) {
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c != '_' && (c < 'a' || c > 'z')) {
                return false;
            }
        }
        return true;
    }

    private static boolean letter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }
}

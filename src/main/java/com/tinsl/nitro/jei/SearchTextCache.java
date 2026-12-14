package com.tinsl.nitro.jei;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.function.Supplier;

/** Bounded worker-only reuse of JEI's pure text conversion, keyed by the exact text and locale. */
public final class SearchTextCache {
    private static final int MAX_ENTRIES = 4096;
    private static final int MAX_LENGTH = 192;
    private final LinkedHashMap<String, String> values = new LinkedHashMap<>(128, 0.75f, true);
    private Locale locale;

    public String lowercase(String text, Locale currentLocale, Supplier<String> original) {
        if (currentLocale == null || text == null || text.length() > MAX_LENGTH) {
            return original.get();
        }
        if (!currentLocale.equals(locale)) {
            values.clear();
            locale = currentLocale;
        }
        String cached = values.get(text);
        if (cached != null) {
            return cached;
        }
        String result = original.get();
        if (result != null && result.length() <= MAX_LENGTH) {
            values.put(text, result);
            if (values.size() > MAX_ENTRIES) {
                values.pollFirstEntry();
            }
        }
        return result;
    }
}

package com.tinsl.nitro.jei;

import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SearchTextCacheTest {
    @Test
    void reusesExactInputAndRecomputesAfterLocaleChange() {
        var cache = new SearchTextCache();
        var calls = new AtomicInteger();
        Locale turkish = Locale.forLanguageTag("tr");

        assertEquals("i", lower(cache, calls, "I", Locale.ENGLISH));
        assertEquals("i", lower(cache, calls, new String(new char[] {'I'}), Locale.ENGLISH));
        assertEquals("ı", lower(cache, calls, "I", turkish));
        assertEquals("i", lower(cache, calls, "i", turkish));
        assertEquals(3, calls.get());
    }

    @Test
    void evictsOldTermsAndBypassesLongText() {
        var cache = new SearchTextCache();
        var calls = new AtomicInteger();
        lower(cache, calls, "first", Locale.ROOT);
        for (int i = 0; i < 4096; i++) {
            lower(cache, calls, "Term " + i, Locale.ROOT);
        }
        lower(cache, calls, "first", Locale.ROOT);
        lower(cache, calls, "A".repeat(193), Locale.ROOT);
        lower(cache, calls, "A".repeat(193), Locale.ROOT);
        assertEquals(4100, calls.get());
    }

    private static String lower(SearchTextCache cache, AtomicInteger calls, String input, Locale locale) {
        return cache.lowercase(input, locale, () -> {
            calls.incrementAndGet();
            return input.toLowerCase(locale);
        });
    }
}

package com.tinsl.nitro.data;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.stream.IntStream;

/** Loot tables turned from JSON into objects on all cores. Events and registration still go one by one, in order. */
public final class LootAhead {
    private static final int WORTH_IT = 256;
    private static final ThreadLocal<Map<JsonElement, DataResult<?>>> DECODED = new ThreadLocal<>();

    private LootAhead() {}

    public static void decode(Codec<?> codec, DynamicOps<JsonElement> ops, Collection<JsonElement> tables) {
        if (tables.size() < WORTH_IT) {
            return;
        }
        JsonElement[] json = tables.toArray(JsonElement[]::new);
        DataResult<?>[] results = new DataResult<?>[json.length];
        IntStream.range(0, json.length).parallel().forEach(i -> {
            try {
                results[i] = codec.parse(ops, json[i]);
            } catch (RuntimeException e) {
                results[i] = null; // happens again where it can be reported
            }
        });
        Map<JsonElement, DataResult<?>> decoded = new IdentityHashMap<>(json.length);
        for (int i = 0; i < json.length; i++) {
            if (results[i] != null) {
                decoded.put(json[i], results[i]);
            }
        }
        DECODED.set(decoded);
    }

    public static DataResult<?> take(Object json) {
        Map<JsonElement, DataResult<?>> decoded = DECODED.get();
        return decoded == null ? null : decoded.remove(json);
    }

    public static void done() {
        DECODED.remove();
    }
}

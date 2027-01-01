package com.tinsl.nitro.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.Util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/** ExtraSounds keeps a sound for every item in one large JSON file. It is parsed while the blocks are registered. */
public final class SoundsAhead {
    private record Sounds(String text, JsonObject json) {}

    private static CompletableFuture<Sounds> sounds;

    private SoundsAhead() {}

    public static synchronized void start(Path cache) {
        if (sounds == null) {
            sounds = CompletableFuture.supplyAsync(() -> read(cache), Util.backgroundExecutor());
        }
    }

    /** @return the parsed file if it still says the same, otherwise null */
    public static JsonObject take(CharSequence text) {
        CompletableFuture<Sounds> reading;
        synchronized (SoundsAhead.class) {
            reading = sounds;
            sounds = CompletableFuture.completedFuture(null);
        }
        Sounds read = reading == null ? null : reading.join();
        return read != null && read.text.contentEquals(text) ? read.json : null;
    }

    static Sounds read(Path cache) {
        try {
            String text = String.join("", Files.readAllLines(cache));
            return new Sounds(text, JsonParser.parseString(text).getAsJsonObject());
        } catch (IOException | RuntimeException e) {
            return null; // no cache yet, or a broken one: ExtraSounds deals with that
        }
    }
}

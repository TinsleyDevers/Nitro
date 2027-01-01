package com.tinsl.nitro.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tinsl.nitro.Nitro;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * KubeJS reads every recipe into its own form before the scripts run, one after the other. Nothing in that
 * depends on another recipe, and KubeJS writes them back on many threads itself, so they are read on many
 * threads as well. A recipe that does not go through cleanly is left to KubeJS, which then reports it the
 * way it always does.
 */
public final class KubeRecipes {
    private static final int CHUNK = 128;

    public record Waiting(JsonObject json, ResourceLocation id) {}

    private record Access(Method function, Field schemaType, Field schema, Method read, Method check, Constructor<?> errors, Object noLine) {
        static Access find(Class<?> event) throws ReflectiveOperationException {
            ClassLoader loader = event.getClassLoader();
            Method function = event.getMethod("getRecipeFunction", String.class);
            Field schemaType = function.getReturnType().getField("schemaType");
            Field schema = schemaType.getType().getField("schema");
            Class<?> line = Class.forName("dev.latvian.mods.kubejs.script.SourceLine", true, loader);
            Class<?> errors = Class.forName("dev.latvian.mods.kubejs.util.ErrorStack", true, loader);
            Method read = schema.getType().getMethod("deserialize", line, function.getReturnType(), ResourceLocation.class, JsonObject.class);
            return new Access(function, schemaType, schema, read, read.getReturnType().getMethod("afterLoaded", errors),
                errors.getConstructor(), line.getField("UNKNOWN").get(null));
        }

        Object recipe(Object event, Waiting entry) throws ReflectiveOperationException {
            JsonElement type = entry.json.get("type");
            Object function = type == null || !type.isJsonPrimitive() ? null : this.function.invoke(event, type.getAsString());
            if (function == null) {
                return null;
            }
            Object recipe = read.invoke(schema.get(schemaType.get(function)), noLine, function, entry.id, entry.json);
            check.invoke(recipe, errors.newInstance());
            return recipe;
        }
    }

    private KubeRecipes() {}

    /** @return the recipes that KubeJS has to read itself */
    public static List<Waiting> read(Object event, List<Waiting> recipes, Map<ResourceLocation, Object> into) {
        Access access;
        try {
            Class<?> console = Class.forName("dev.latvian.mods.kubejs.script.ConsoleJS", true, event.getClass().getClassLoader());
            if ((boolean) console.getMethod("shouldPrintDebug").invoke(console.getField("SERVER").get(null))) {
                return recipes; // it then prints each recipe as it goes
            }
            access = Access.find(event.getClass());
        } catch (ReflectiveOperationException | LinkageError e) {
            Nitro.LOGGER.warn("Nitro: this KubeJS reads recipes in a different way, leaving it to that", e);
            return recipes;
        }
        long start = System.nanoTime();
        Object[] read = new Object[recipes.size()];
        List<CompletableFuture<Void>> parts = new ArrayList<>();
        for (int from = 0; from < read.length; from += CHUNK) {
            int first = from;
            int end = Math.min(read.length, from + CHUNK);
            parts.add(CompletableFuture.runAsync(() -> {
                for (int i = first; i < end; i++) {
                    try {
                        read[i] = access.recipe(event, recipes.get(i));
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                        read[i] = null;
                    }
                }
            }, Util.backgroundExecutor()));
        }
        CompletableFuture.allOf(parts.toArray(CompletableFuture[]::new)).join();
        List<Waiting> left = new ArrayList<>();
        for (int i = 0; i < read.length; i++) {
            if (read[i] == null) {
                left.add(recipes.get(i));
            } else {
                into.put(recipes.get(i).id, read[i]);
            }
        }
        Nitro.LOGGER.info("Nitro: read {} recipes for KubeJS in {} ms, {} left to KubeJS", read.length - left.size(),
            (System.nanoTime() - start) / 1_000_000L, left.size());
        return left;
    }
}

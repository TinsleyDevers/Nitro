package com.tinsl.nitro.mixin.data;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.data.DataAhead;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.BufferedReader;
import java.io.Reader;

@Mixin(TagLoader.class)
public abstract class TagFilesMixin {
    @WrapOperation(method = "load", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/packs/resources/Resource;openAsReader()Ljava/io/BufferedReader;"))
    private BufferedReader nitro$open(Resource file, Operation<BufferedReader> original) {
        BufferedReader parsed = DataAhead.open(file);
        return parsed != null ? parsed : original.call(file);
    }

    @WrapOperation(method = "load", at = @At(value = "INVOKE",
        target = "Lcom/google/gson/JsonParser;parseReader(Ljava/io/Reader;)Lcom/google/gson/JsonElement;"))
    private JsonElement nitro$parsed(Reader reader, Operation<JsonElement> original) {
        JsonElement json = DataAhead.json(reader);
        return json != null ? json : original.call(reader);
    }
}

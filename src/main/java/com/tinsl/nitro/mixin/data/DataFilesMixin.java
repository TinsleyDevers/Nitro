package com.tinsl.nitro.mixin.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.data.DataAhead;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.BufferedReader;
import java.io.Reader;

@Mixin(SimpleJsonResourceReloadListener.class)
public abstract class DataFilesMixin {
    @WrapOperation(method = "scanDirectory", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/packs/resources/Resource;openAsReader()Ljava/io/BufferedReader;"))
    private static BufferedReader nitro$open(Resource file, Operation<BufferedReader> original) {
        BufferedReader parsed = DataAhead.open(file);
        return parsed != null ? parsed : original.call(file);
    }

    @WrapOperation(method = "scanDirectory", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/GsonHelper;fromJson(Lcom/google/gson/Gson;Ljava/io/Reader;Ljava/lang/Class;)Ljava/lang/Object;"))
    private static Object nitro$parsed(Gson gson, Reader reader, Class<?> type, Operation<Object> original) {
        JsonElement json = DataAhead.json(reader);
        return json != null ? json : original.call(gson, reader, type);
    }
}

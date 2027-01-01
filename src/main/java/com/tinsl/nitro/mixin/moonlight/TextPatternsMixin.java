package com.tinsl.nitro.mixin.moonlight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.resources.ModelText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Turns the oak version of a file into that of every other wood, tens of thousands of times with a few hundred patterns. */
@Mixin(targets = "net.mehvahdjukaar.moonlight.api.resources.BlockTypeResTransformer", remap = false)
public abstract class TextPatternsMixin {
    @Unique private static final Map<String, Pattern> nitro$patterns = new ConcurrentHashMap<>();

    @WrapOperation(
        method = "replaceFullGenericType(Ljava/lang/String;Lnet/mehvahdjukaar/moonlight/api/set/BlockType;Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        at = @At(value = "INVOKE", target = "Ljava/util/regex/Pattern;compile(Ljava/lang/String;)Ljava/util/regex/Pattern;"))
    private static Pattern nitro$compileOnce(String pattern, Operation<Pattern> original) {
        return nitro$patterns.computeIfAbsent(pattern, Pattern::compile);
    }

    /** Asks if a model only names its parent, once for each texture it might replace. */
    @WrapOperation(method = "lambda$replaceWithTextureFromChild$10", at = @At(value = "INVOKE",
        target = "Ljava/lang/String;matches(Ljava/lang/String;)Z"))
    private boolean nitro$onlyParent(String model, String pattern, Operation<Boolean> original) {
        return pattern.equals(ModelText.ONLY_PARENT) ? ModelText.onlyParent(model) : original.call(model, pattern);
    }
}

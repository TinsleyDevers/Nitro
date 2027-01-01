package com.tinsl.nitro.mixin.everycomp;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Every block Every Compat adds is held against some forty patterns, and each was compiled anew every time. */
@Mixin(targets = "net.mehvahdjukaar.every_compat.misc.HardcodedBlockType$PendingBlockInfo", remap = false)
public abstract class BlockPatternsMixin {
    @Unique private static final Map<String, Pattern> nitro$patterns = new ConcurrentHashMap<>();

    @WrapOperation(method = {"isForSupportedModId", "isForWoodTypeNamespace", "isForWoodTypeFullId", "isForBlockName"},
        at = @At(value = "INVOKE", target = "Ljava/lang/String;matches(Ljava/lang/String;)Z"))
    private boolean nitro$compiled(String text, String pattern, Operation<Boolean> original) {
        return nitro$patterns.computeIfAbsent(pattern, Pattern::compile).matcher(text).matches();
    }
}

package com.tinsl.nitro.mixin.moonlight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.tinsl.nitro.compat.ColorNames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Moonlight looks for blocks and items that come in all colors by trying every color at both ends of every
 * name. Names without a color can be told apart first.
 */
@Mixin(targets = "net.mehvahdjukaar.moonlight.core.set.BlocksColorInternal", remap = false)
public abstract class ColorNamesMixin {
    @WrapOperation(method = "scanRegistryAndDetectSets", at = @At(value = "INVOKE", ordinal = 0,
        target = "Ljava/lang/String;contains(Ljava/lang/CharSequence;)Z"))
    private static boolean nitro$onlyWithColor(String name, CharSequence underscore, Operation<Boolean> original,
                                               @Local(argsOnly = true) List<String> colors, @Share("names") LocalRef<ColorNames> names) {
        ColorNames known = names.get();
        if (known == null) {
            known = new ColorNames(colors);
            names.set(known);
        }
        return known.isAtAnEndOf(name);
    }
}

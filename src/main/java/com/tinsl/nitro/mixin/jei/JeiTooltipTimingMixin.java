package com.tinsl.nitro.mixin.jei;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.jei.AsyncJeiStarter;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.common.config.IIngredientFilterConfig;
import mezz.jei.gui.ingredients.ListElementInfo;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Set;

@Mixin(value = ListElementInfo.class, remap = false)
abstract class JeiTooltipTimingMixin {
    @WrapMethod(method = "getTooltipStrings", require = 0)
    private Set<String> nitro$timeTooltip(IIngredientFilterConfig config, IIngredientManager ingredients,
                                         Operation<Set<String>> original) {
        if (!AsyncJeiStarter.isJeiStartupThread()) {
            return original.call(config, ingredients);
        }
        long start = System.nanoTime();
        try {
            return original.call(config, ingredients);
        } finally {
            AsyncJeiStarter.recordTooltipTime(System.nanoTime() - start);
        }
    }
}

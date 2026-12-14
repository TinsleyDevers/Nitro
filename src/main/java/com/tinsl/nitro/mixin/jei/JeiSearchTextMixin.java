package com.tinsl.nitro.mixin.jei;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.jei.AsyncJeiStarter;
import com.tinsl.nitro.jei.SearchTextCache;
import mezz.jei.common.util.Translator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Locale;

@Mixin(value = Translator.class, remap = false)
abstract class JeiSearchTextMixin {
    @Unique private static final SearchTextCache NITRO_SEARCH_TEXT = new SearchTextCache();

    @WrapOperation(method = "toLowercaseWithLocale", at = @At(value = "INVOKE",
        target = "Ljava/lang/String;toLowerCase(Ljava/util/Locale;)Ljava/lang/String;"), require = 0)
    private static String nitro$reuseLowercase(String text, Locale locale, Operation<String> original) {
        if (!AsyncJeiStarter.isJeiStartupThread()) {
            return original.call(text, locale);
        }
        return NITRO_SEARCH_TEXT.lowercase(text, locale, () -> original.call(text, locale));
    }
}

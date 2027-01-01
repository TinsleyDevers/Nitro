package com.tinsl.nitro.mixin.fancymenu;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tinsl.nitro.startup.IntroPreload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;

/** See {@link IntroPreload}. */
@Mixin(targets = "de.keksuccino.fancymenu.util.resource.ResourceHandler", remap = false)
public abstract class KeepIntroMixin {
    @Shadow protected Map<String, Object> resources;

    @WrapMethod(method = "releaseAll")
    private void nitro$keepIntro(Operation<Void> original) {
        String name = IntroPreload.keep(resources);
        Object intro = name == null ? null : resources.remove(name);
        original.call();
        if (intro != null) {
            resources.put(name, intro);
        }
    }
}

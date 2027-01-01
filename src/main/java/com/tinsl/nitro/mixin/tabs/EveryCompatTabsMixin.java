package com.tinsl.nitro.mixin.tabs;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.compat.TabFilling;
import com.tinsl.nitro.compat.TabOwner;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Every Compat gathers all of its items for its own tab again whenever any other tab is filled. */
@Mixin(targets = "net.mehvahdjukaar.every_compat.EveryCompat", remap = false)
public abstract class EveryCompatTabsMixin {
    @Unique private static volatile Set<ResourceKey<CreativeModeTab>> nitro$ownTabs;

    @Shadow
    public static void forAllModules(Consumer<?> action) {
        throw new AssertionError();
    }

    @WrapOperation(method = "registerItemsToTabs", at = @At(value = "INVOKE", target = "Ljava/util/function/Supplier;get()Ljava/lang/Object;", ordinal = 0))
    private static Object nitro$onlyForOwnTabs(Supplier<?> setting, Operation<Object> original, @Coerce Object filling) {
        Object enabled = original.call(setting);
        if (Boolean.TRUE.equals(enabled) && filling instanceof TabFilling tab && !nitro$ownTabs().contains(tab.nitro$event().getTabKey())) {
            return false;
        }
        return enabled;
    }

    @Unique
    private static Set<ResourceKey<CreativeModeTab>> nitro$ownTabs() {
        Set<ResourceKey<CreativeModeTab>> tabs = nitro$ownTabs;
        if (tabs == null) {
            Set<ResourceKey<CreativeModeTab>> found = new HashSet<>();
            forAllModules(module -> found.add(((TabOwner) module).getDedicatedTab()));
            nitro$ownTabs = tabs = found;
        }
        return tabs;
    }
}

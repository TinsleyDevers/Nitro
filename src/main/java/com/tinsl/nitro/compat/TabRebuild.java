package com.tinsl.nitro.compat;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;

import java.lang.ref.WeakReference;

/**
 * A creative tab rebuild that waits until something looks at the tabs. On the client JEI or the
 * creative inventory has usually filled them by then and there is nothing left to do.
 */
public final class TabRebuild {
    private static volatile TabRebuild pending;

    private final FeatureFlagSet features;
    private final boolean permissions;
    private final WeakReference<HolderLookup.Provider> registries;

    private TabRebuild(FeatureFlagSet features, boolean permissions, HolderLookup.Provider registries) {
        this.features = features;
        this.permissions = permissions;
        this.registries = new WeakReference<>(registries);
    }

    public static void postpone(FeatureFlagSet features, boolean permissions, HolderLookup.Provider registries) {
        pending = new TabRebuild(features, permissions, registries);
    }

    public static void finish() {
        TabRebuild rebuild = pending;
        if (rebuild == null) {
            return;
        }
        pending = null;
        HolderLookup.Provider registries = rebuild.registries.get();
        if (registries != null && CreativeModeTabs.allTabs().stream().noneMatch(TabRebuild::filled)) {
            CreativeModeTabs.tryRebuildTabContents(rebuild.features, rebuild.permissions, registries);
        }
    }

    private static boolean filled(CreativeModeTab tab) {
        return tab.getType() == CreativeModeTab.Type.CATEGORY && !tab.getDisplayItems().isEmpty();
    }
}

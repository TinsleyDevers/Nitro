package com.tinsl.nitro.client;

import com.tinsl.nitro.startup.ClassPreload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Watches for the moments a launch has loaded everything it is going to: the menu, and the first world. */
public final class LaunchEnd {
    private static boolean menu;
    private static boolean world;

    private LaunchEnd() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LaunchEnd::onTick);
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (world || client.getOverlay() != null || client.screen == null && client.level == null) {
            return;
        }
        if (client.level == null) {
            if (!menu) {
                menu = true;
                ClassPreload.save(false);
            }
        } else if (client.screen == null) {
            world = true;
            ClassPreload.save(true);
        }
    }
}

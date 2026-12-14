package com.tinsl.nitro.client;

import com.tinsl.nitro.common.NitroSettings;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;


/** Offers agent setup when the early startup agent was unavailable. */
public final class AgentNotice {
    private static boolean shown;

    private AgentNotice() {}

    public static void register(NitroSettings settings) {
        if (!settings.agentNotice) {
            return;
        }
        // Lowest priority so the startup timing sees the real title screen before this swaps it out.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ScreenEvent.Opening event) -> {
            if (shown || !(event.getNewScreen() instanceof TitleScreen title)) {
                return;
            }
            shown = true;
            String argument = System.getProperty("nitro.agentArgument");
            // Java 24 and later already have the resolver fix, so there is nothing worth interrupting the menu for.
            if (argument == null || Boolean.getBoolean("nitro.agentLoaded") || Runtime.version().feature() >= 24) {
                return;
            }
            event.setNewScreen(new OptimizerScreen(title, settings));
        });
    }
}

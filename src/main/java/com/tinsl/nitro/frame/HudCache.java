package com.tinsl.nitro.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.tinsl.nitro.Nitro;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.GuiLayerManager;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Draws the HUD into an image a set number of times per second and puts that image on screen in the
 * frames between. With dozens of mods adding bars, maps and tooltips the HUD can cost more than the
 * world, and hardly any of it changes from one frame to the next.
 *
 * Layers that blend with the world behind them are still drawn every frame. The crosshair and the
 * camera overlays are known to; others are noticed the first time they do it.
 */
public final class HudCache {
    private enum Pass { NONE, STORED, LIVE }

    private static final Set<ResourceLocation> live = new HashSet<>(Set.of(VanillaGuiLayers.CAMERA_OVERLAYS, VanillaGuiLayers.CROSSHAIR));

    private static Pass pass = Pass.NONE;
    private static ResourceLocation layer;
    private static RenderTarget image;
    private static long drawn;
    private static long previousFrame;
    private static long frameTime;
    private static long interval;
    private static List<GuiLayerManager.NamedLayer> layers = List.of();

    private HudCache() {}

    public static void configure(int refreshesPerSecond) {
        interval = 1_000_000_000L / Math.clamp(refreshesPerSecond, 5, 240);
    }

    /** @param original draws the whole HUD through {@link GuiLayerManager} */
    public static void render(GuiGraphics graphics, DeltaTracker time, Runnable original) {
        long now = System.nanoTime();
        // On average, or every frame that had a game tick in it would count as slow.
        frameTime += (Math.min(now - previousFrame, 1_000_000_000L) - frameTime) / 16;
        previousFrame = now;
        // Below the refresh rate every frame would redraw the image anyway.
        if (!Feature.HUD_CACHE.on() || frameTime * 4 > interval * 3 || TargetSwap.current() != null) {
            original.run();
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (now - drawn >= interval || image == null || image.width != main.width || image.height != main.height) {
            store(graphics, main, original);
            drawn = now;
        }
        // Not through the original method: whatever mods add to its end is in the image already.
        pass = Pass.LIVE;
        try {
            RenderSystem.enableDepthTest();
            draw(graphics, time);
            graphics.flush();
        } finally {
            pass = Pass.NONE;
        }
        show(main);
    }

    private static void store(GuiGraphics graphics, RenderTarget main, Runnable original) {
        graphics.flush();
        if (image == null) {
            image = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            image.setClearColor(0, 0, 0, 0);
        } else if (image.width != main.width || image.height != main.height) {
            image.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        if (main.isStencilEnabled()) {
            image.enableStencil();
        }
        image.clear(Minecraft.ON_OSX);
        image.bindWrite(true);
        TargetSwap.begin(image);
        pass = Pass.STORED;
        try {
            RenderSystem.defaultBlendFunc();
            original.run();
            graphics.flush();
        } finally {
            pass = Pass.NONE;
            layer = null;
            TargetSwap.end();
            main.bindWrite(true);
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void show(RenderTarget main) {
        RenderSystem.enableBlend();
        // The image already has its colours multiplied by alpha.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        image.blitToScreen(main.width, main.height, false);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** @return true if the layers were drawn here, false to draw them the usual way */
    public static boolean drawLayers(List<GuiLayerManager.NamedLayer> all, GuiGraphics graphics, DeltaTracker time) {
        if (pass != Pass.STORED) {
            return false;
        }
        layers = all;
        draw(graphics, time);
        return true;
    }

    private static void draw(GuiGraphics graphics, DeltaTracker time) {
        boolean wantLive = pass == Pass.LIVE;
        graphics.pose().pushPose();
        for (GuiLayerManager.NamedLayer named : layers) {
            if (live.contains(named.name()) == wantLive) {
                layer = named.name();
                if (!NeoForge.EVENT_BUS.post(new RenderGuiLayerEvent.Pre(graphics, time, named.name(), named.layer())).isCanceled()) {
                    named.layer().render(graphics, time);
                    NeoForge.EVENT_BUS.post(new RenderGuiLayerEvent.Post(graphics, time, named.name(), named.layer()));
                }
                layer = null;
            }
            graphics.pose().translate(0, 0, GuiLayerManager.Z_SEPARATION);
        }
        graphics.pose().popPose();
    }

    public static boolean storing() {
        return pass == Pass.STORED;
    }

    static void sawBlend(int source, int destination) {
        if (layer != null && HudBlend.needsWorld(source, destination) && live.add(layer)) {
            Nitro.LOGGER.debug("Nitro: HUD layer {} blends with the world, drawing it every frame", layer);
            drawn = 0;
        }
    }

    public static int sourceAlpha(int source, int destination) {
        sawBlend(source, destination);
        return HudBlend.sourceAlpha(destination);
    }

    public static int destinationAlpha(int destination) {
        return HudBlend.destinationAlpha(destination);
    }
}

package com.tinsl.nitro.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.compat.Shaders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * Draws the world with fewer pixels when the graphics card cannot reach the wanted FPS and enlarges the
 * result with a sharpening filter. The hand, HUD and menus are always drawn at full size.
 */
public final class DynamicResolution {
    private static final long SETTLE = 500_000_000L;

    private static ShaderInstance upscale;
    private static RenderTarget world;
    private static double scale = 1;
    private static double smallest = 0.5;
    private static double budget;
    private static long changed;
    private static boolean resizing;

    private DynamicResolution() {}

    public static void configure(int fps, int smallestPercent) {
        budget = 1000.0 / Math.clamp(fps, 20, 500);
        smallest = Math.clamp(smallestPercent, 25, 100) / 100.0;
    }

    public static void registerShader(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Nitro.MOD_ID, "upscale"), DefaultVertexFormat.BLIT_SCREEN), shader -> upscale = shader);
        } catch (IOException e) {
            Nitro.LOGGER.warn("Nitro: could not load the upscaling shader, dynamic resolution stays off", e);
        }
    }

    static double scale() {
        return scale;
    }

    static void adjust(double gpuMillis) {
        long now = System.nanoTime();
        if (budget > 0 && now - changed > SETTLE) {
            double next = Resolution.next(scale, gpuMillis, budget, smallest);
            if (next != scale) {
                scale = next;
                changed = now;
            }
        }
    }

    /** Shader packs size their own buffers, and Fabulous graphics keeps several in step with the window. */
    private static boolean usable() {
        return budget > 0 && upscale != null && scale < 0.99 && !Minecraft.useShaderTransparency() && !Shaders.active()
            && !Minecraft.getInstance().gameRenderer.isPanoramicMode() && TargetSwap.current() == null;
    }

    /** While true, buffers of different sizes are in use and each switch has to set the viewport too. */
    public static boolean resizing() {
        return resizing;
    }

    public static void renderWorld(Runnable level) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (!usable()) {
            level.run();
            return;
        }
        int width = Math.max(1, (int) Math.round(main.width * scale));
        int height = Math.max(1, (int) Math.round(main.height * scale));
        if (world == null) {
            world = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        } else if (world.width != width || world.height != height) {
            world.resize(width, height, Minecraft.ON_OSX);
        }
        if (main.isStencilEnabled()) {
            world.enableStencil();
        }
        world.setFilterMode(GL11.GL_LINEAR);
        world.bindWrite(true);
        TargetSwap.begin(world);
        resizing = true;
        try {
            level.run();
        } finally {
            resizing = false;
            TargetSwap.end();
            // Mods draw into the finished world after this and compare against its depth.
            main.copyDepthFrom(world);
            main.bindWrite(true);
        }
        enlarge(main);
    }

    private static void enlarge(RenderTarget main) {
        GlStateManager._disableDepthTest();
        GlStateManager._depthMask(false);
        GlStateManager._disableBlend();
        GlStateManager._colorMask(true, true, true, false);
        upscale.setSampler("DiffuseSampler", world.getColorTextureId());
        upscale.safeGetUniform("InSize").set((float) world.width, (float) world.height);
        upscale.apply();
        BufferBuilder quad = RenderSystem.renderThreadTesselator().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN);
        quad.addVertex(0, 0, 0);
        quad.addVertex(1, 0, 0);
        quad.addVertex(1, 1, 0);
        quad.addVertex(0, 1, 0);
        BufferUploader.draw(quad.buildOrThrow());
        upscale.clear();
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._depthMask(true);
        GlStateManager._enableDepthTest();
        main.bindWrite(true);
    }
}

package com.tinsl.nitro.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.tinsl.nitro.Nitro;
import net.minecraft.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Copies the picture without waiting for it. Asking for the pixels right away makes the game stand
 * still until the graphics card has caught up. Here the card copies them into a buffer when it gets
 * there, and they are read a frame or two later.
 */
public final class PendingScreenshot {
    private static final List<PendingScreenshot> waiting = new ArrayList<>();

    private final int width;
    private final int height;
    private final int buffer;
    private final long fence;
    private final Consumer<NativeImage> done;
    private boolean copying;
    @Nullable private volatile NativeImage image;
    private volatile boolean failed;

    private PendingScreenshot(RenderTarget target, Consumer<NativeImage> done) {
        this.width = target.width;
        this.height = target.height;
        this.done = done;
        int framebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        buffer = GL15.glGenBuffers();
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
        GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, (long) width * height * 4, GL15.GL_STREAM_READ);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
        GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    }

    /** @param done gets the picture on the render thread */
    public static void take(RenderTarget target, Consumer<NativeImage> done) {
        waiting.add(new PendingScreenshot(target, done));
    }

    static void finishReady() {
        if (!waiting.isEmpty()) {
            List.copyOf(waiting).forEach(PendingScreenshot::advance);
        }
    }

    private void advance() {
        if (!copying) {
            if (GL32.glClientWaitSync(fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 0) != GL32.GL_TIMEOUT_EXPIRED) {
                startCopy();
            }
        } else if (image != null || failed) {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
            GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
            release();
            if (image != null) {
                done.accept(image);
            }
        }
    }

    private void startCopy() {
        copying = true;
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
        long pixels = GL15.nglMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        if (pixels == 0) {
            Nitro.LOGGER.warn("Nitro: the graphics driver did not hand over the screenshot");
            release();
            return;
        }
        Util.ioPool().execute(() -> {
            try {
                image = copy(pixels);
            } catch (Throwable failure) {
                Nitro.LOGGER.warn("Nitro: could not copy the screenshot", failure);
                failed = true;
            }
        });
    }

    /** OpenGL counts rows from the bottom. */
    private NativeImage copy(long pixels) {
        NativeImage picture = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            long row = pixels + (long) (height - 1 - y) * width * 4;
            for (int x = 0; x < width; x++) {
                picture.setPixelRGBA(x, y, MemoryUtil.memGetInt(row + x * 4L) | 0xFF000000);
            }
        }
        return picture;
    }

    private void release() {
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        GL15.glDeleteBuffers(buffer);
        GL32.glDeleteSync(fence);
        waiting.remove(this);
    }
}

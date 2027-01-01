package com.tinsl.nitro.shaders;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.frame.Feature;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Collection;

/**
 * For shadows a shader pack draws the world, and everyone in it, a second time from the sun. Above shadowRefreshRate
 * frames per second that picture is used for more than one frame.
 *
 * <p>Shaders find a point in it with a matrix that is relative to the camera. While the picture is reused, that
 * matrix is the one it was drawn with plus the way the camera has moved since, so shadows stay where they are.
 */
public final class SharedShadows {
    /** How far the camera may get away from where the picture was drawn: in blocks, and as the cosine of 2 degrees. */
    private static final double MOVED = 0.5;
    private static final float TURNED = 0.99939F;
    /** Iris leaves out what throws no shadow into view. This keeps 3 degrees around the view for a turning camera. */
    private static final float MARGIN = 0.9F;

    private static long interval;
    private static WeakReference<Object> pipeline = new WeakReference<>(null);
    private static boolean shareable;
    private static boolean frequent;
    private static boolean reusing;
    private static boolean drawn;
    private static long drawnAt;
    private static long previousFrame;
    private static Vec3 position = Vec3.ZERO;
    private static final Vector3f direction = new Vector3f();
    private static float sun;

    private SharedShadows() {}

    public static void configure(int refreshesPerSecond) {
        interval = refreshesPerSecond <= 0 ? 0 : 1_000_000_000L / refreshesPerSecond;
    }

    /** @return true when this frame keeps the shadows of an earlier one */
    public static boolean beginFrame(Object current) {
        long now = System.nanoTime();
        long frame = now - previousFrame;
        previousFrame = now;
        if (pipeline.get() != current) {
            pipeline = new WeakReference<>(current);
            shareable = shareable(current);
            drawn = false;
        }
        frequent = shareable && Feature.SHADOWS.on() && frame + frame / 2 < interval;
        Camera camera = camera();
        reusing = frequent && drawn && now - drawnAt + frame / 2 < interval
            && camera.getPosition().distanceToSqr(position) < MOVED * MOVED && camera.getLookVector().dot(direction) > TURNED;
        if (!reusing) {
            drawn = false;
        }
        return reusing;
    }

    public static boolean reusing() {
        return reusing;
    }

    public static void drew() {
        drawn = true;
        drawnAt = previousFrame;
        position = camera().getPosition();
        direction.set(camera().getLookVector());
    }

    public static float sunAngle(float now) {
        if (!reusing) {
            sun = now;
        }
        return sun;
    }

    public static Vector3d cameraPosition(Vector3d now) {
        return reusing ? new Vector3d(position.x, position.y, position.z) : now;
    }

    public static void follow(PoseStack shadowView) {
        if (reusing) {
            Vec3 way = camera().getPosition().subtract(position);
            moveWith(shadowView.last().pose(), way.x, way.y, way.z);
        }
    }

    static void moveWith(Matrix4f shadowView, double x, double y, double z) {
        shadowView.translate((float) x, (float) y, (float) z);
    }

    public static Matrix4fc widen(Matrix4fc projection) {
        return frequent ? withMargin(projection) : projection;
    }

    static Matrix4fc withMargin(Matrix4fc projection) {
        return new Matrix4f(projection).scaleLocal(MARGIN, MARGIN, 1);
    }

    private static Camera camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    /**
     * Some packs also collect the blocks around the camera while they draw shadows, and let coloured light spread
     * through them a step per frame. They need every frame.
     */
    private static boolean shareable(Object pipeline) {
        try {
            Object renderer = read(pipeline, "shadowRenderer");
            boolean keepsData = renderer == null || (boolean) read(renderer, "packHasVoxelization")
                || !((Collection<?>) read(pipeline, "customImages")).isEmpty() || read(pipeline, "shaderStorageBufferHolder") != null;
            Nitro.LOGGER.debug("Nitro: this shader pack {}", keepsData ? "needs its shadow pass in every frame" : "can share shadows between frames");
            return !keepsData;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Nitro.LOGGER.warn("Nitro: shadows are drawn in every frame, this version of Iris is different", e);
            return false;
        }
    }

    private static Object read(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }
}

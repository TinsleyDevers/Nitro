package com.tinsl.nitro.shaders;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedShadowsTest {
    private static final Matrix4f SUN = new Matrix4f().translate(0, 0, -100).rotateX(1.1F).rotateZ(0.4F);

    /** A block has to be found where it was drawn, wherever the camera is by now. */
    @Test
    void shadowsStayInPlaceWhenTheCameraMoves() {
        Vector3f block = new Vector3f(12, 70, -5);
        Vector3f before = new Vector3f(3, 72, 8);
        Vector3f after = new Vector3f(3.3F, 72.1F, 7.8F);
        Vector3f drawn = SUN.transformPosition(new Vector3f(block).sub(before));
        Matrix4f view = new Matrix4f(SUN);
        SharedShadows.moveWith(view, after.x - before.x, after.y - before.y, after.z - before.z);
        Vector3f found = view.transformPosition(new Vector3f(block).sub(after));
        assertEquals(0, drawn.distance(found), 1e-4);
    }

    @Test
    void casterJustOutsideTheViewIsKept() {
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9F, 0.05F, 512);
        Matrix4f wider = new Matrix4f(SharedShadows.withMargin(projection));
        float justOutside = (float) Math.tan(Math.toRadians(37)) * 20;
        assertTrue(above(projection, justOutside) > 1);
        assertTrue(above(wider, justOutside) < 1);
    }

    private static float above(Matrix4f projection, float height) {
        Vector4f point = projection.transform(new Vector4f(0, height, -20, 1));
        return point.y / point.w;
    }
}

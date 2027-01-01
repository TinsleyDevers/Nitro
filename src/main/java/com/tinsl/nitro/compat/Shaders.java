package com.tinsl.nitro.compat;

import com.tinsl.nitro.Nitro;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Asks Iris, when it is installed, what its shader pack is doing. */
public final class Shaders {
    private static final MethodHandle IN_USE = find("isShaderPackInUse");
    private static final MethodHandle SHADOWS = find("isRenderingShadowPass");

    private Shaders() {}

    private static MethodHandle find(String method) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Object instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            return lookup.findVirtual(api, method, MethodType.methodType(boolean.class)).bindTo(instance);
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (Throwable changed) {
            Nitro.LOGGER.debug("Nitro: Iris has no usable {}", method, changed);
            return null;
        }
    }

    private static boolean ask(MethodHandle question) {
        try {
            return question != null && (boolean) question.invokeExact();
        } catch (Throwable failure) {
            return false;
        }
    }

    public static boolean active() {
        return ask(IN_USE);
    }

    public static boolean drawingShadows() {
        return ask(SHADOWS);
    }
}

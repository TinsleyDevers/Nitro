package com.tinsl.nitro.startup;

import com.tinsl.nitro.Nitro;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * FancyMenu starts to decode its intro when everything else has loaded, and shows nothing until that is
 * done. The file is the same at the start of loading, so it is decoded while the game loads. FancyMenu then
 * throws away all of its images because resources were reloaded, this one is kept.
 */
public final class IntroPreload {
    private static final String INTRO = "de.keksuccino.fancymenu.customization.gameintro.GameIntroHandler";
    private static final String LOCAL_FILE = "[source:local]";

    private static boolean started;
    private static Object intro;

    private IntroPreload() {}

    /** Once per launch, on the render thread. */
    public static void start() {
        if (started) {
            return;
        }
        started = true;
        try {
            Method get = Class.forName(INTRO).getMethod("getIntro");
            intro = get.invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            Nitro.LOGGER.debug("Nitro: could not decode FancyMenu's intro early", e);
        }
    }

    /** @return the name of the intro when it is one of these images and comes from a file on disk, otherwise null */
    public static String keep(Map<String, ?> images) {
        if (intro == null) {
            return null;
        }
        for (Map.Entry<String, ?> image : images.entrySet()) {
            if (image.getValue() == intro) {
                intro = null;
                return image.getKey().startsWith(LOCAL_FILE) ? image.getKey() : null;
            }
        }
        return null;
    }
}

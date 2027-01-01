package com.tinsl.nitro.common;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Java arguments that let a big pack start faster, and how Prism and Portal write arguments down. */
public final class JavaArguments {
    /**
     * Java stops to collect garbage each time the loaded classes or the compiled code outgrow a limit, and both
     * limits start far below what a few hundred mods need. With 470 mods these saved a second of loading and
     * the freeze of a quarter second that came soon after joining a world. Neither takes memory up front.
     */
    private static final List<String> ROOM_TO_LOAD = List.of("-XX:MetaspaceSize=1G", "-XX:ReservedCodeCacheSize=512M");
    private static final Pattern BARE_QUOTE = Pattern.compile("(?<!\\\\)\"");

    private JavaArguments() {}

    /** @return the arguments that {@code present} has no value for yet, in one line, or an empty string */
    public static String missing(String present, int java) {
        List<String> missing = new ArrayList<>();
        if (java >= 25 && !present.contains("CompactObjectHeaders")) {
            // Every object gets a shorter header, about a tenth less memory. The first argument lets the
            // profile still start when its Java is changed back later.
            missing.add("-XX:+IgnoreUnrecognizedVMOptions");
            missing.add("-XX:+UseCompactObjectHeaders");
        }
        for (String argument : ROOM_TO_LOAD) {
            if (!present.contains(argument.substring(1, argument.indexOf('=')))) {
                missing.add(argument);
            }
        }
        return String.join(" ", missing);
    }

    /**
     * Adds arguments to a value from instance.cfg. The launcher puts quotes around the whole value once it has
     * an equals sign, a comma or a semicolon in it, and loses the spaces behind the closing one.
     */
    static String append(String value, String arguments) throws IOException {
        boolean quoted = value.length() > 1 && value.startsWith("\"") && value.endsWith("\"");
        String inside = quoted ? value.substring(1, value.length() - 1) : value;
        if (BARE_QUOTE.matcher(inside).find()) {
            throw new IOException("Java arguments in an unknown format");
        }
        String all = inside + (inside.isBlank() ? "" : " ") + arguments.replace("\\", "\\\\").replace("\"", "\\\"");
        return quoted || all.contains("=") || all.contains(",") || all.contains(";") ? '"' + all + '"' : all;
    }
}

package com.tinsl.nitro.resources;

/** Looks at the text of a model file without reading it as JSON. */
public final class ModelText {
    /** What Moonlight checks with a regular expression. */
    public static final String ONLY_PARENT = "\\{\\s*\"parent\":\\s*\".*\"\\s*\\}";
    private static final String KEY = "\"parent\":";

    private ModelText() {}

    /** The same answer as {@link #ONLY_PARENT}, which reads long models to the end and back before it says no. */
    public static boolean onlyParent(String text) {
        int end = text.length() - 1;
        if (end < 0 || text.charAt(0) != '{' || text.charAt(end) != '}') {
            return false;
        }
        int from = skipSpace(text, 1);
        if (!text.startsWith(KEY, from)) {
            return false;
        }
        from = skipSpace(text, from + KEY.length());
        do {
            end--;
        } while (end > from && space(text.charAt(end)));
        if (end <= from || text.charAt(from) != '"' || text.charAt(end) != '"') {
            return false;
        }
        for (int i = from + 1; i < end; i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r' || c == '\u0085' || c == '\u2028' || c == '\u2029') {
                return false;
            }
        }
        return true;
    }

    private static int skipSpace(String text, int at) {
        while (at < text.length() && space(text.charAt(at))) {
            at++;
        }
        return at;
    }

    private static boolean space(char c) {
        return c == ' ' || c >= '\t' && c <= '\r';
    }
}

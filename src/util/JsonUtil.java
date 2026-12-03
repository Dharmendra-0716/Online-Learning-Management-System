package util;

/**
 * Small shared JSON helpers (L7, M15).
 *
 * escape() also escapes {@code <}, {@code >} and {@code &} (as
 * {@code \u003c} etc.), so a value embedded in a JSON string can
 * never break out into markup if a page ever injects it with
 * innerHTML. Plain JSON parsers decode the escapes back to the
 * original characters, so API clients see no change.
 */
public final class JsonUtil {

    private JsonUtil() {}

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");
    }

    /** Parses a ?limit= param: default 50, clamped to 1..100 (M15). */
    public static int parseLimit(String raw, int defaultValue) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            int limit = Integer.parseInt(raw.trim());
            if (limit < 1) {
                return 1;
            }
            return Math.min(limit, 100);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** Parses a ?offset= param: default 0, never negative (M15). */
    public static int parseOffset(String raw) {
        if (raw == null || raw.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

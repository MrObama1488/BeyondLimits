package dev.beyondlimits.integration.resources;

import java.util.Objects;
import java.util.regex.Pattern;

/** Strict, traversal-safe validator for namespaced Minecraft resource identifiers. */
public final class ResourceKeyValidator {
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9/._-]+");

    private ResourceKeyValidator() {}

    public static boolean isValid(String value) {
        if (value == null || value.length() > 256) return false;
        int separator = value.indexOf(':');
        if (separator <= 0 || separator != value.lastIndexOf(':') || separator == value.length() - 1) {
            return false;
        }

        String namespace = value.substring(0, separator);
        String path = value.substring(separator + 1);
        if (!NAMESPACE.matcher(namespace).matches() || !PATH.matcher(path).matches()
                || path.startsWith("/") || path.endsWith("/") || path.contains("//")) {
            return false;
        }
        for (String segment : path.split("/")) {
            if (segment.equals(".") || segment.equals("..")) return false;
        }
        return true;
    }

    public static String requireValid(String value) {
        Objects.requireNonNull(value, "value");
        if (!isValid(value)) {
            throw new IllegalArgumentException("Invalid resource identifier: " + value);
        }
        return value;
    }
}

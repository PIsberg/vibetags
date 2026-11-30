package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

import javax.annotation.processing.Messager;
import javax.tools.Diagnostic;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * How the processor reads its {@code -A} option values. Each reader turns a value it cannot use
 * into a warning and a safe fallback rather than an exception: these run in {@code init()}, inside
 * every consumer's javac, where an escaping exception fails their build over an advisory tool.
 * {@code ProcessorOptionsTest} pins each value and each warning's exact text.
 */
public final class ProcessorOptions {

    private ProcessorOptions() {
    }

    /**
     * A path-valued option, or {@code null} when it is absent, blank, or not a path this
     * filesystem can represent. The last case used to throw InvalidPathException out of
     * the processor's {@code init}, which nothing catches: process() guards generation, init() guarded nothing,
     * and one illegal character in {@code -Avibetags.manifest.dir} failed the whole compilation
     * with an uncaught-exception diagnostic. The reason is reported, the raw value is not: it can
     * hold the very byte a terminal cannot print.
     */
    public static @Nullable Path path(Map<String, String> options, String key, Messager messager) {
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Paths.get(value.strip());
        } catch (InvalidPathException rejected) {
            // Windows puts the offending character inside the reason ("Illegal char <?>"), so
            // the reason is filtered the same way the value is withheld.
            String reason = rejected.getReason().codePoints().filter(c -> c >= 0x20)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
            messager.printMessage(Diagnostic.Kind.WARNING,
                "VibeTags: -A" + key + " is not a valid path on this filesystem ("
                    + reason + "); option ignored.");
            return null;
        }
    }

    /**
     * A boolean option. A bare {@code -Akey} is true, {@code true}/{@code false} in any case are
     * themselves, and anything else warns and keeps the default. Until this existed each option
     * read its own literal ({@code check} only "true", {@code cache} only "false") and every other
     * spelling was silently the default: a CI gate written {@code -Avibetags.check=yes} generated
     * instead of checking and was green forever.
     */
    public static boolean bool(Map<String, String> options, String key, boolean defaultValue,
                               Messager messager) {
        if (!options.containsKey(key)) {
            return defaultValue;
        }
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            return true; // javac hands a bare -Akey over with no value
        }
        String normalised = value.strip();
        if ("true".equalsIgnoreCase(normalised)) {
            return true;
        }
        if ("false".equalsIgnoreCase(normalised)) {
            return false;
        }
        messager.printMessage(Diagnostic.Kind.WARNING,
            "VibeTags: -A" + key + "=" + value + " is not true or false; using the default ("
                + defaultValue + ").");
        return defaultValue;
    }

    /**
     * A non-negative integer option, where 0 means "no limit": absent, blank or negative is 0, and
     * anything that is not an int warns and is 0. A mistyped cap must not fail somebody's compile
     * over an advisory feature.
     */
    public static int nonNegativeInt(Map<String, String> options, String key, Messager messager) {
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            int parsed = Integer.parseInt(value.strip());
            return Math.max(parsed, 0);
        } catch (NumberFormatException e) {
            messager.printMessage(Diagnostic.Kind.WARNING,
                "VibeTags: -A" + key + " is not a number ('" + value + "'); no limit applied.");
            return 0;
        }
    }
}

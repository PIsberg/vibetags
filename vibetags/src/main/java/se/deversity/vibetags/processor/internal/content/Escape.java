package se.deversity.vibetags.processor.internal.content;

import se.deversity.vibetags.annotations.AISecure;

/**
 * Escapes interpolated values for the structured output formats VibeTags generates, so a value
 * containing format metacharacters (from a method signature with generics, or from a hostile
 * annotation attribute) cannot break out of the document structure or forge additional entries.
 *
 * <p>Markdown / plain-text platforms (e.g. {@code .cursorrules}) intentionally do <em>not</em> use
 * these — their content is free text and there is no structure to break.
 *
 * <p>These four methods are declared as taint sanitizers in
 * {@code vibetags/findsecbugs-taint-config.txt}, which is what keeps Find Security Bugs reporting
 * an <em>unescaped</em> interpolation instead of all of them. Renaming or moving one means editing
 * that file in the same change — its entries are matched by fully qualified name and signature.
 */
@AISecure(aspect = "Output encoding for the generated instruction files. Every interpolated value reaches an aggregate through here, including annotation attributes copied verbatim out of third-party dependency JARs; a weakened method lets that text close a tag and forge its own <locked_files> or <rule> entries in a file the agent loads on every session.")
public final class Escape {

    private Escape() {}

    /**
     * Escapes a value for inclusion in XML text content or a double-quoted attribute (used by the
     * {@code CLAUDE.md} XML format). Escapes {@code & < > " '}.
     */
    public static String xml(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Escapes a value for a JSON string literal (the caller supplies the surrounding quotes). Used
     * by the JSON outputs ({@code greptile.json}, {@code .greptile/config.json}, {@code .vibetags-locks}). Escapes {@code " \}, the standard control shorthands, and any
     * other control character as {@code \\uXXXX}.
     */
    public static String json(String s) {
        return quoted(s, false);
    }

    /**
     * Escapes a value for a YAML double-quoted scalar (the caller supplies the surrounding quotes).
     * Used by the granular rule files' front matter, whose description and globs come from the
     * user's {@code .vibetags-roles}: an unescaped {@code "} ended the scalar early and an unescaped
     * {@code \} started an escape YAML does not define, so the header did not parse and the rule
     * never attached (#1251). Escapes {@code " \} and the control shorthands {@code \n \r \t \b \f}
     * exactly as {@link #json} does, and as {@code \\uXXXX} every other character YAML 1.2 does not allow raw in a scalar or reads
     * as a line break: C0 controls, DEL, the C1 range (NEL included), U+2028, U+2029 and the byte
     * order mark. A value with none of them comes back unchanged.
     */
    public static String yaml(String s) {
        return quoted(s, true);
    }

    /**
     * The escaping {@link #json} and {@link #yaml} share: a YAML double-quoted scalar accepts every
     * escape a JSON string uses. {@code yaml} also escapes what YAML does not allow raw.
     */
    private static String quoted(String s, boolean yaml) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20 || (yaml && yamlNonPrintable(c))) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /** DEL, the C1 range (NEL included), the two Unicode line separators and the byte order mark. */
    private static boolean yamlNonPrintable(char c) {
        return (c >= 0x7f && c <= 0x9f) || c == 0x2028 || c == 0x2029 || c == 0xfeff;
    }

    /**
     * Escapes a value for a TOML multi-line basic string (the caller supplies the surrounding
     * {@code """} delimiters). Used by {@code .pr_agent.toml}. Escapes {@code \} and {@code "} —
     * every quote, not just runs of three, so no {@code """} can survive to close the string
     * early. Newlines and tabs are left literal (the format permits them and the body is
     * multi-line prose); every other control character becomes {@code \\uXXXX}, which a raw
     * TOML basic string forbids.
     */
    public static String tomlMultiline(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"':  sb.append("\\\""); break;
                case '\n': sb.append('\n'); break;
                case '\t': sb.append('\t'); break;
                case '\r': sb.append("\\r"); break;
                default:
                    if (c < 0x20 || c == 0x7f) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }
}

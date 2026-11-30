package se.deversity.vibetags.processor.internal;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Glob lists rewritten for a header whose reader may separate globs with commas. Pure functions;
 * {@code CommaFreeGlobsTest} pins each rule.
 */
final class CommaFreeGlobs {

    private CommaFreeGlobs() {
    }

    /**
     * {@code globs} rewritten so none contains a comma, for a header whose reader may separate globs
     * with commas: Devin Desktop and Windsurf (#685), and Cursor, Trae and Copilot (#696).
     *
     * <p>A {@code .vibetags-roles} glob may use brace alternation, {@code **}{@code /*.{java,kt}},
     * and a reader splitting the value on commas would cut it into two patterns that match neither
     * file type. Each brace group is expanded into one glob per alternative, nested groups included,
     * which matches the same files. A comma no balanced group explains, possible only in a
     * {@code .vibetags-mirror} glob line, becomes {@code ?}, which still matches the comma and keeps
     * the pattern whole. Duplicates are dropped, first occurrence kept. A glob with no comma and no
     * brace comes back unchanged, so single-glob headers are byte-identical to before.
     */
    static List<String> of(List<String> globs) {
        Set<String> out = new LinkedHashSet<>();
        for (String glob : globs) {
            for (String expanded : expandBraces(glob)) {
                out.add(expanded.replace(',', '?'));
            }
        }
        return List.copyOf(out);
    }

    /**
     * Every alternative of {@code glob}'s brace groups, left to right. A glob whose first brace has
     * no matching close is returned as it is.
     */
    private static List<String> expandBraces(String glob) {
        int open = glob.indexOf('{');
        if (open < 0) {
            return List.of(glob);
        }
        int close = matchingBrace(glob, open);
        if (close < 0) {
            return List.of(glob);
        }
        String prefix = glob.substring(0, open);
        String suffix = glob.substring(close + 1);
        List<String> expanded = new ArrayList<>();
        for (String alternative : topLevelAlternatives(glob.substring(open + 1, close))) {
            expanded.addAll(expandBraces(prefix + alternative + suffix));
        }
        return expanded;
    }

    /** Index of the brace closing the one at {@code open}, or {@code -1} when it is never closed. */
    private static int matchingBrace(String glob, int open) {
        int depth = 0;
        for (int i = open; i < glob.length(); i++) {
            char c = glob.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** {@code body} split on the commas that are not inside a nested brace group. */
    private static List<String> topLevelAlternatives(String body) {
        List<String> alternatives = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                alternatives.add(body.substring(start, i));
                start = i + 1;
            }
        }
        alternatives.add(body.substring(start));
        return alternatives;
    }
}

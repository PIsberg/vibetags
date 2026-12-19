package se.deversity.vibetags.cli;

import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the guardrails groovyc drops from one Groovy source: its Java stubs carry the class, its
 * constructors, methods and parameters, and no fields at all
 * (<a href="https://github.com/PIsberg/vibetags/issues/494">issue #494</a>).
 *
 * <p>The scan is a line heuristic, not a parser: a {@code @AI*} annotation whose annotated
 * declaration has no parameter list before any {@code =} is read as a field. Only annotations
 * that both exist in {@code GuardrailAnnotations.ALL} and target {@code FIELD} count, so a
 * method-level {@code @AILocked} or somebody else's {@code @Autowired} never trips it.
 */
final class GroovyFieldScan {

    private static final Pattern FIELD_GUARDRAIL = Pattern.compile(
        "@(?:se\\.deversity\\.vibetags\\.annotations\\.)?("
            + String.join("|", GuardrailTargets.namesFor(ElementType.FIELD)) + ")\\b");

    private GroovyFieldScan() {
    }

    /** One finding per field-level guardrail in {@code text}, the source printed as {@code name}. */
    static List<String> dropped(String name, String text) {
        List<String> dropped = new ArrayList<>();
        List<String> lines = text.lines().toList();
        for (int i = 0; i < lines.size(); i++) {
            if (isComment(lines.get(i).strip())) {
                continue;   // an annotation in a comment binds nothing
            }
            Matcher m = FIELD_GUARDRAIL.matcher(lines.get(i));
            while (m.find()) {
                Optional<String> declaration = declarationAfter(lines, i, m.end());
                if (declaration.isPresent() && looksLikeField(declaration.get())) {
                    dropped.add(name + ":" + (i + 1) + " @" + m.group(1) + " on field '"
                        + fieldName(declaration.get()) + "' — groovyc's Java stubs carry no fields, so this "
                        + "guardrail is dropped before any processor sees it. Move it to the class or "
                        + "an accessor, or see USAGE.md's Groovy section");
                }
            }
        }
        return dropped;
    }

    /**
     * The declaration the annotation at {@code (line, col)} binds: the rest of its own line if
     * non-blank, else the next line that is not blank, a comment, or another annotation. Empty
     * when the file ends first.
     */
    private static Optional<String> declarationAfter(List<String> lines, int line, int col) {
        String rest = lines.get(line).substring(col)
            .replaceFirst("^\\s*\\([^)]*\\)", "")   // the annotation's own argument list
            .strip();
        if (!rest.isEmpty() && !rest.startsWith("@")) {
            return Optional.of(rest);
        }
        Optional<String> declaration = Optional.empty();
        for (int i = line + 1; i < lines.size() && declaration.isEmpty(); i++) {
            String candidate = lines.get(i).strip();
            if (!skippableBeforeDeclaration(candidate)) {
                declaration = Optional.of(candidate);
            }
        }
        return declaration;
    }

    /** Blank lines, further annotations and comments sit between an annotation and its target. */
    private static boolean skippableBeforeDeclaration(String candidate) {
        return candidate.isEmpty() || candidate.startsWith("@") || isComment(candidate);
    }

    private static boolean isComment(String stripped) {
        return stripped.startsWith("//") || stripped.startsWith("*") || stripped.startsWith("/*");
    }

    /**
     * A field declaration has no parameter list before any initializer: {@code String email} and
     * {@code def token = make()} are fields, {@code def charge(amount)} and
     * {@code class Customer} are not.
     */
    private static boolean looksLikeField(String declaration) {
        String beforeInitializer = declaration.split("=", 2)[0];
        if (beforeInitializer.contains("(")) {
            return false;
        }
        String first = beforeInitializer.strip().split("\\s+")[0];
        return !Set.of("class", "interface", "enum", "trait", "record", "import", "package")
            .contains(first);
    }

    /** The last identifier before the initializer, which is the field's name. */
    private static String fieldName(String declaration) {
        String[] words = declaration.split("=", 2)[0].strip().split("\\s+");
        return words[words.length - 1];
    }
}

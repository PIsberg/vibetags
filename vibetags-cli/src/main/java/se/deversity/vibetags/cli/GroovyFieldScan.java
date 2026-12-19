package se.deversity.vibetags.cli;

import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the guardrails groovyc drops from one Groovy source: its Java stubs carry the class, its
 * constructors, methods and parameters, and no fields at all
 * (<a href="https://github.com/PIsberg/vibetags/issues/494">issue #494</a>).
 *
 * <p>The scan reads the text without its comments and strings ({@link GroovyText}) and is a heuristic,
 * not a parser: a {@code @AI*} annotation whose annotated declaration has no parameter list before any
 * {@code =} is read as a field. Only annotations
 * that both exist in {@code GuardrailAnnotations.ALL} and target {@code FIELD} count, so a
 * method-level {@code @AILocked} or somebody else's {@code @Autowired} never trips it.
 */
final class GroovyFieldScan {

    private static final Pattern FIELD_GUARDRAIL = Pattern.compile(
        "@(?:se\\.deversity\\.vibetags\\.annotations\\.)?("
            + String.join("|", GuardrailTargets.namesFor(ElementType.FIELD)) + ")\\b");

    /** A modifier, or {@code def}, and the whitespace after it: what can stand before a type keyword or a name. */
    private static final Pattern MODIFIER = Pattern.compile(
        "(?:public|protected|private|static|abstract|final|sealed|non-sealed|strictfp|transient|volatile"
            + "|synchronized|native|default|def)\\s+(?=[\\w$@<\"'])");

    /** A type, import or package declaration: the keyword alone can also be a name ({@code def record = 1}). */
    private static final Pattern TYPE = Pattern.compile(
        "(?:(?:class|interface|enum|trait|record|import|package)[ \\t]+[\\w$]|@interface\\b)");

    private GroovyFieldScan() {
    }

    /** One finding per field-level guardrail in {@code text}, the source printed as {@code name}. */
    static List<String> dropped(String name, String text) {
        List<String> dropped = new ArrayList<>();
        String code = GroovyText.withoutCommentsAndStrings(text);
        Matcher m = FIELD_GUARDRAIL.matcher(code);
        while (m.find()) {
            String field = fieldAt(code, declarationAfter(code, m.end()));
            if (!field.isEmpty()) {
                dropped.add(name + ":" + KotlinText.lineOf(code, m.start()) + " @" + m.group(1) + " on field '"
                    + field + "' — groovyc's Java stubs carry no fields, so this "
                    + "guardrail is dropped before any processor sees it. Move it to the class or "
                    + "an accessor, or see USAGE.md's Groovy section");
            }
        }
        return dropped;
    }

    /**
     * Where the declaration annotated by the annotation whose name ends at {@code nameEnd} says what it
     * is: past the argument list, further annotations and modifiers, on as many lines as they take.
     */
    private static int declarationAfter(String code, int nameEnd) {
        int at = afterArguments(code, nameEnd);
        while (at < code.length()) {
            if (code.charAt(at) == '@' && !TYPE.matcher(code).region(at, code.length()).lookingAt()) {
                at = afterArguments(code, KotlinText.nameEnd(code, at + 1));
                continue;
            }
            Matcher modifier = MODIFIER.matcher(code).region(at, code.length());
            if (!modifier.lookingAt()) {
                break;
            }
            at = modifier.end();
        }
        return at;
    }

    /** Where code goes on after an annotation's name at {@code nameEnd} and its argument list, if any. */
    private static int afterArguments(String code, int nameEnd) {
        int at = KotlinText.skipWhitespace(code, nameEnd);
        return KotlinText.startsWith(code, at, '(')
            ? KotlinText.skipWhitespace(code, KotlinText.closing(code, at, '(', ')') + 1) : at;
    }

    /**
     * The name of the field declared at {@code at}, or empty when it is something else. A field has no
     * parameter list before any initializer: {@code String email} and {@code def token = make()} are
     * fields, {@code def charge(amount)} and {@code class Customer} are not.
     */
    private static String fieldAt(String code, int at) {
        if (TYPE.matcher(code).region(at, code.length()).lookingAt()) {
            return "";
        }
        int end = headerEnd(code, at);
        if (KotlinText.startsWith(code, end, '(')) {
            return "";
        }
        String header = code.substring(at, end).strip();
        int name = header.length();
        while (name > 0 && !Character.isWhitespace(header.charAt(name - 1))) {
            name--;
        }
        return header.substring(name);
    }

    /** The end of the type and the name written at {@code from}; type arguments may span lines. */
    private static int headerEnd(String code, int from) {
        int depth = 0;
        int i = from;
        while (i < code.length() && (depth > 0 || "=(),;{}\n".indexOf(code.charAt(i)) < 0)) {
            char c = code.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            }
            i++;
        }
        return i;
    }
}

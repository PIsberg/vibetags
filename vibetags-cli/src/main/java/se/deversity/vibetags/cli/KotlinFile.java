package se.deversity.vibetags.cli;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One parsed Kotlin file: its comment- and string-blanked code plus the names it can resolve. */
record KotlinFile(KotlinValueClassScan.Source source, String code, String pkg,
                  Map<String, String> explicitImports, List<String> starImports) {

    private static final Pattern PACKAGE = Pattern.compile("(?m)^\\s*package\\s+([\\w.]+)");
    private static final Pattern IMPORT =
        Pattern.compile("(?m)^\\s*import\\s+([\\w.]+?)(\\.\\*)?(?:\\s+as\\s+(\\w+))?\\s*;?\\s*$");

    static KotlinFile parse(KotlinValueClassScan.Source source) {
        String code = KotlinText.blankCommentsAndStrings(source.text());
        String names = KotlinText.unquoted(code);   // import `in`.acme.Id
        Matcher pkg = PACKAGE.matcher(names);
        String packageName = pkg.find() ? pkg.group(1) : "";
        Map<String, String> explicit = new HashMap<>();
        List<String> star = new ArrayList<>();
        Matcher imp = IMPORT.matcher(names);
        while (imp.find()) {
            String path = imp.group(1);
            String alias = imp.group(3);
            if (imp.group(2) != null) {
                star.add(path);
            } else if (alias == null) {
                explicit.put(path.substring(path.lastIndexOf('.') + 1), path);
            } else {
                explicit.put(alias, path);
            }
        }
        return new KotlinFile(source, code, packageName, explicit, star);
    }

    /** The identifier {@code name}, found at {@code at} in the code, as the source writes it between its backticks. */
    String written(int at, String name) {
        return name.startsWith("`") ? source.text().substring(at, at + name.length()) : name;
    }

    /** {@code name} as declared in this file's package. */
    String qualify(String name) {
        return pkg.isEmpty() ? name : pkg + "." + name;
    }
}

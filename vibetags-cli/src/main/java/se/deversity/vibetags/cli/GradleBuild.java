package se.deversity.vibetags.cli;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A {@code build.gradle} or {@code build.gradle.kts}, and the modules a settings file includes. */
final class GradleBuild implements BuildFile {

    private static final Pattern COMPILES_AGAINST_PROCESSOR = Pattern.compile(
        "(?:^|[{;])\\s*\"?(compileOnly|compileOnlyApi|implementation|api)\"?[\\s(][^\\n;]*vibetags-processor",
        Pattern.MULTILINE);

    /**
     * An {@code include} and its arguments, which may span lines: everything up to the closing
     * parenthesis, or in the Groovy form without one, every line that ends in a comma and the line
     * after it.
     */
    private static final Pattern INCLUDE = Pattern.compile(
        "^\\s*include\\b\\s*(\\([^)]*\\)|(?:[^\\n]*,[ \\t]*\\r?\\n)*[^\\n]*)", Pattern.MULTILINE);

    private static final Pattern QUOTED = Pattern.compile("[\"']([^\"']+)[\"']");

    /** The build file without its line comments. */
    private final String effective;

    GradleBuild(String text) {
        this.effective = withoutLineComments(text);
    }

    @Override
    public boolean wiresProcessor() {
        return BuildFile.namesProcessor(effective);
    }

    @Override
    public boolean hasAnnotations() {
        return effective.contains(ANNOTATIONS) || compilesAgainstProcessor();
    }

    /** The same question as {@link #hasAnnotations()}: a root's {@code subprojects} block is not told apart. */
    @Override
    public boolean passesAnnotationsOn() {
        return hasAnnotations();
    }

    @Override
    public boolean compilesAgainstProcessor() {
        return COMPILES_AGAINST_PROCESSOR.matcher(effective).find();
    }

    /** The directories of the projects the settings file {@code settings} includes, each once. */
    static List<String> includedProjects(String settings) {
        Set<String> found = new LinkedHashSet<>();
        Matcher include = INCLUDE.matcher(withoutLineComments(settings));
        while (include.find()) {
            Matcher name = QUOTED.matcher(include.group(1));
            while (name.find()) {
                // ":tools:cli" is the directory tools/cli
                String path = String.join("/", Arrays.stream(name.group(1).split(":"))
                    .filter(segment -> !segment.isBlank()).toList());
                if (!path.isBlank()) {
                    found.add(path);
                }
            }
        }
        return List.copyOf(found);
    }

    private static String withoutLineComments(String gradle) {
        return gradle.replaceAll("(?m)//.*$", "");
    }
}

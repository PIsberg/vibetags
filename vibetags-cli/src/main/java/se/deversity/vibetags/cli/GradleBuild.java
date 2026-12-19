package se.deversity.vibetags.cli;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    /**
     * A project moved in the settings file: group 1 its path, group 2 the directory, relative to the
     * root. One computed from a variable is not read; doctor then says the module has no directory.
     */
    private static final Pattern PROJECT_DIR = Pattern.compile(
        "\\b(?:project|findProject)\\s*\\(\\s*[\"']([^\"']+)[\"']\\s*\\)\\s*\\??\\.\\s*projectDir\\s*=\\s*"
            + "(?:file\\(\\s*|(?:new\\s+)?File\\(\\s*(?:settingsDir|rootDir)\\s*,\\s*)[\"']([^\"'$]+)[\"']");

    /** The build file without its comments. */
    private final String effective;

    GradleBuild(String text) {
        this.effective = GroovyText.withoutComments(text);
    }

    @Override
    public boolean names(String artifact) {
        return effective.contains(artifact);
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
        String effective = GroovyText.withoutComments(settings);
        Map<String, String> moved = new HashMap<>();
        PROJECT_DIR.matcher(effective).results().forEach(m -> moved.put(defaultDirectory(m.group(1)), m.group(2)));
        Set<String> found = new LinkedHashSet<>();
        Matcher include = INCLUDE.matcher(effective);
        while (include.find()) {
            Matcher name = QUOTED.matcher(include.group(1));
            while (name.find()) {
                String path = defaultDirectory(name.group(1));
                if (!path.isBlank()) {
                    found.add(moved.getOrDefault(path, path));
                }
            }
        }
        return List.copyOf(found);
    }

    /** Where Gradle looks for a project nobody moved: {@code :tools:cli} is the directory tools/cli. */
    private static String defaultDirectory(String projectPath) {
        return String.join("/", Arrays.stream(projectPath.split(":")).filter(segment -> !segment.isBlank()).toList());
    }
}

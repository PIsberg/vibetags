package se.deversity.vibetags.cli;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A {@code pom.xml}, read with regular expressions: no property is resolved and no parent is followed. */
final class MavenPom implements BuildFile {

    static final String FILE_NAME = "pom.xml";

    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    /** Sections whose {@code <dependency>} entries never reach the compile classpath. */
    private static final Pattern NOT_ON_CLASSPATH = Pattern.compile(
        "<(build|dependencyManagement)>.*?</\\1>", Pattern.DOTALL);

    private static final Pattern DEPENDENCY_MANAGEMENT = Pattern.compile(
        "<dependencyManagement>.*?</dependencyManagement>", Pattern.DOTALL);

    private static final Pattern DEPENDENCY = Pattern.compile("<dependency>(.*?)</dependency>", Pattern.DOTALL);

    private static final Pattern MODULE = Pattern.compile("<module>\\s*([^<]+?)\\s*</module>");

    private static final Pattern PARENT = Pattern.compile("<parent>(.*?)</parent>", Pattern.DOTALL);

    private static final Pattern ARTIFACT_ID = Pattern.compile("<artifactId>\\s*([^<]+?)\\s*</artifactId>");

    /** Group 1 is absent or empty when the parent comes from a repository instead of a directory. */
    private static final Pattern RELATIVE_PATH = Pattern.compile(
        "<relativePath>\\s*([^<]*?)\\s*</relativePath>|<relativePath\\s*/>");

    /** The parent a pom names: its artifact, and where the pom says it is, empty for a repository. */
    record Parent(String artifactId, String relativePath) {
    }

    /** The pom without its comments. */
    private final String text;
    /** The pom without its comments and its managed dependencies: what actually wires. */
    private final String effective;

    MavenPom(String text) {
        this.text = COMMENT.matcher(text).replaceAll("");
        this.effective = DEPENDENCY_MANAGEMENT.matcher(this.text).replaceAll("");
    }

    @Override
    public boolean wiresProcessor() {
        return BuildFile.namesProcessor(effective);
    }

    @Override
    public boolean hasAnnotations() {
        return effective.contains(ANNOTATIONS) || compilesAgainstProcessor();
    }

    @Override
    public boolean passesAnnotationsOn() {
        return NOT_ON_CLASSPATH.matcher(effective).replaceAll("").contains(ANNOTATIONS) || compilesAgainstProcessor();
    }

    @Override
    public boolean compilesAgainstProcessor() {
        Matcher dependency = DEPENDENCY.matcher(NOT_ON_CLASSPATH.matcher(text).replaceAll(""));
        while (dependency.find()) {
            String body = dependency.group(1);
            if (body.contains("<artifactId>vibetags-processor</artifactId>")
                    && !body.contains("<scope>test</scope>")
                    && !body.contains("<scope>runtime</scope>")) {
                return true;
            }
        }
        return false;
    }

    /** The directories {@code <modules>} lists, profile-scoped ones included, relative to the pom's own. */
    List<String> modules() {
        return MODULE.matcher(text).results()
            .map(module -> module.group(1).replace('\\', '/').replaceFirst("/pom\\.xml$", ""))
            .toList();
    }

    /** The parent this pom names, if any; Maven looks one directory up when it says nothing about where. */
    Optional<Parent> parent() {
        Matcher parent = PARENT.matcher(text);
        if (!parent.find()) {
            return Optional.empty();
        }
        Matcher written = RELATIVE_PATH.matcher(parent.group(1));
        String relative = "../" + FILE_NAME;
        if (written.find()) {
            relative = written.group(1) == null ? "" : written.group(1);
        }
        return Optional.of(new Parent(artifactId(parent.group(1)), relative));
    }

    /** The first artifact this pom names outside its {@code <parent>}, its own by convention; empty for none. */
    String artifactId() {
        return artifactId(PARENT.matcher(text).replaceAll(""));
    }

    private static String artifactId(String pom) {
        Matcher artifact = ARTIFACT_ID.matcher(pom);
        return artifact.find() ? artifact.group(1) : "";
    }
}

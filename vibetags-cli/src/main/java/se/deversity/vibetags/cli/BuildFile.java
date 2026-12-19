package se.deversity.vibetags.cli;

/**
 * What one build file wires, read as text: wiring that lives elsewhere (a convention plugin, a
 * version catalog) is not seen. Comments count for nothing, and neither does what a pom only manages.
 */
sealed interface BuildFile permits MavenPom, GradleBuild {

    String ANNOTATIONS = "vibetags-annotations";
    String PROCESSOR = "vibetags-processor";

    /** The front end a KSP build wires in the processor's place (#496). */
    String KSP = "vibetags-ksp";

    /** The build file named {@code name} with the content {@code text}. */
    static BuildFile of(String name, String text) {
        return name.equals(MavenPom.FILE_NAME) ? new MavenPom(text) : new GradleBuild(text);
    }

    /** Whether it declares {@code artifact}, one of the names above. */
    boolean names(String artifact);

    /** Whether it wires the processor or its KSP front end, for itself or for the modules that inherit from it. */
    default boolean wiresProcessor() {
        return names(PROCESSOR) || names(KSP);
    }

    /** Whether the module it builds has the annotations to compile against. */
    default boolean hasAnnotations() {
        return names(ANNOTATIONS) || compilesAgainstProcessor();
    }

    /** Whether it puts the annotations on the compile classpath its modules inherit. */
    boolean passesAnnotationsOn();

    /**
     * Whether the build puts vibetags-processor on the main compile classpath, which brings
     * vibetags-annotations along: the processor's pom declares it as a compile dependency, kept for
     * builds wired before the two were split. A processor reached only through
     * {@code annotationProcessorPaths} or Gradle's {@code annotationProcessor} brings nothing to
     * compile against, nor does a {@code test} or {@code runtime} scope.
     */
    boolean compilesAgainstProcessor();
}

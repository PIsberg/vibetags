package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.annotations.AIContext;

import se.deversity.vibetags.processor.model.GuardrailAnnotations;

import javax.annotation.processing.Filer;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.io.InputStream;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * The early exit's key (#834): everything a round's output depends on that can be read before the
 * collection walk, hashed.
 *
 * <p>The fingerprint short-circuit in {@code generateFiles()} needs the walk's result, so on a
 * no-op rebuild it saves almost none of the round's allocation. This key replaces the walk's result
 * with the content of every source the round was given: if no byte of any source changed, the walk
 * would find what it found last time. It is a content hash on purpose, not size and mtime, which a
 * build tool that preserves timestamps or an edit within the same second would pass as unchanged.
 *
 * <p>Everything else that shapes output is in the key too: the processor version, every
 * {@code -A} option, the module and source set, which opt-in files exist and as what kind, at the
 * root and the module root, whether {@code AGENTS.md} carries a marker pair (its activation beside
 * another AI file turns on that, not on presence), the content of every {@code .vibetags-*}
 * configuration file there, for a kapt stub the {@code .kapt_metadata} beside it (#955), and for a
 * Groovy stub the {@code .groovy} file found to declare its type (#973): neither stub changes when
 * its type moves to another file, and the rule glob names that file. The annotation types themselves
 * are in it as well, by the bytes of each one's class file on the compile class path: an attribute
 * left at its default renders the default that artifact declares, and no source changes when a build
 * moves to an annotations release whose default differs (#1061).
 * Taking in more than output depends on only costs a missed exit; taking in less is a false
 * "unchanged". Sidecars, the write cache and the locks report are outputs or run records with
 * checks of their own, and are left out because they change on every build. Lock files
 * ({@code *.lock}) are left out too: empty, held and never read, and the generation lock first
 * appears during a build, after that build computed its key.
 */
@AIContext(
    focus = "Every input that shapes generated output and is not an -A option, an opt-in file or a .vibetags-* config must be hashed here",
    avoids = "Dropping or missing an input: a no-op rebuild then keeps stale output, and a test that compiles once never reaches the early exit, so nothing fails")
public final class SourceDigest {

    private SourceDigest() {
    }

    /**
     * The key, or {@code null} when an input could not be read, in which case the round must not
     * be skipped.
     *
     * @param version         the processor version
     * @param options         every processor option
     * @param moduleId        the module and source set this round compiles
     * @param testRound       whether this round compiles test sources
     * @param root            the VibeTags root
     * @param compilationRoot the compiling module's root; the same as {@code root} for one module
     * @param sourceFiles     the round's source files, in any order; {@link RoundSources#filesIfComplete}
     */
    public static @Nullable String of(String version, Map<String, String> options, String moduleId,
                                      boolean testRound, Path root, Path compilationRoot,
                                      Collection<Path> sourceFiles) {
        return of(version, options, moduleId, testRound, root, compilationRoot, sourceFiles, "");
    }

    /**
     * As {@link #of(String, Map, String, boolean, Path, Path, Collection)}, with the identity of the
     * annotation types the compilation reads defaults from.
     *
     * @param annotations {@link #annotationsIdentity(Filer)}, or empty when it is not known
     */
    public static @Nullable String of(String version, Map<String, String> options, String moduleId,
                                      boolean testRound, Path root, Path compilationRoot,
                                      Collection<Path> sourceFiles, String annotations) {
        Hasher key = new Hasher(root.toAbsolutePath().normalize());
        key.settings(version, options, moduleId, testRound, annotations);
        Set<Path> dirs = new LinkedHashSet<>(List.of(key.base, compilationRoot.toAbsolutePath().normalize()));
        for (Path dir : dirs) {
            if (!key.directory(dir)) {
                return null;
            }
        }
        return key.sources(sourceFiles) ? key.digest() : null;
    }

    /**
     * One key being built. The order in which lines reach the hash is part of the key, so every
     * consumer's next build takes the early exit only if it stays: settings, then each directory,
     * then the sources in name order.
     */
    @SuppressWarnings("PMD.AvoidMessageDigestField") // one Hasher per call to of(), never shared between threads
    private static final class Hasher {
        private final MessageDigest sha = sha256();
        // One instance for every file: getInstance does a provider lookup, and per file that was
        // most of what hashing a large round allocated. digest() resets it for the next file.
        private final MessageDigest fileSha = sha256();
        private final byte[] buffer = new byte[8192];
        private final Path base;

        Hasher(Path base) {
            this.base = base;
        }

        /** Everything that is not a file: the version, the options, the round and the mirrors. */
        void settings(String version, Map<String, String> options, String moduleId, boolean testRound,
                      String annotations) {
            line(sha, "vibetags " + version);
            new TreeMap<>(options).forEach((key, value) -> line(sha, "option " + key + "=" + value));
            line(sha, "module " + moduleId);
            line(sha, "test " + testRound);
            if (!annotations.isEmpty()) {
                line(sha, "annotations " + annotations);
            }
            // Mirror targets live in sibling modules, outside both directories hashed below.
            String mirrors = MirrorConfig.state(base);
            if (!mirrors.isEmpty()) {
                line(sha, "mirrors " + mirrors);
            }
        }

        /** The opt-in files and the {@code .vibetags-*} configuration of {@code dir}; false if unreadable. */
        boolean directory(Path dir) {
            line(sha, "dir " + name(base, dir));
            new TreeMap<>(ServiceRegistry.buildServiceFileMap(dir))
                .forEach((key, path) -> line(sha, "opt-in " + key + " " + kindOf(path) + contentState(key, path)));
            List<Path> config = configFiles(dir);
            if (config == null) {
                return false;
            }
            for (Path file : config) {
                String hash = hashOf(fileSha, buffer, file);
                if (hash == null) {
                    return false;
                }
                line(sha, "config " + file.getFileName() + " " + hash);
            }
            return true;
        }

        /** Every source in name order, with what a stub's rule glob also depends on; false if unreadable. */
        boolean sources(Collection<Path> sourceFiles) {
            Map<String, Path> sources = new TreeMap<>();
            for (Path file : sourceFiles) {
                // Files from RoundSources are already absolute and normalized.
                sources.put(name(base, file.isAbsolute() ? file : file.toAbsolutePath().normalize()), file);
            }
            for (Map.Entry<String, Path> source : sources.entrySet()) {
                String hash = hashOf(fileSha, buffer, source.getValue());
                if (hash == null) {
                    return false;
                }
                line(sha, "source " + source.getKey() + " " + hash);
                stubInputs(source.getKey(), source.getValue());
            }
            return true;
        }

        /**
         * What a stub's rule glob names besides the stub itself. A kapt stub of a class: the
         * {@code .kapt_metadata} beside it names the {@code .kt} file (#955). A Groovy stub is
         * byte-identical whichever {@code .groovy} file declares its type, and that file is what the
         * type's rule glob names (#973). Both tests are string matches, so a Java build reads nothing
         * more.
         */
        private void stubInputs(String name, Path file) {
            Path metadata = StubSourceNames.kaptMetadataOf(file);
            if (metadata != null) {
                line(sha, "kapt-metadata " + name + " " + hashOf(fileSha, buffer, metadata));
            }
            if (StubSourceNames.isGroovyStub(file)) {
                String stub = String.valueOf(file.getFileName());
                String type = stub.endsWith(".java") ? stub.substring(0, stub.length() - ".java".length()) : stub;
                line(sha, "groovy-source " + name + " " + StubSourceNames.groovyFileName(file, type));
            }
        }

        String digest() {
            return HexFormat.of().formatHex(sha.digest());
        }
    }

    /** The {@code .vibetags-*} configuration files directly in {@code dir}, sorted; {@code null} if unlistable. */
    private static @Nullable List<Path> configFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> entries = Files.list(dir)) {
            return entries
                .filter(Files::isRegularFile)
                .filter(p -> isConfig(String.valueOf(p.getFileName())))
                .sorted()
                .toList();
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }

    /**
     * A {@code .vibetags-*} file that configures output, as opposed to a record of a run: the
     * sidecars, the write cache and its temp files, and the locks report, whose presence is an
     * opt-in the service map already covers and whose content is output.
     */
    static boolean isConfig(String name) {
        return name.startsWith(".vibetags-")
            && !name.startsWith(".vibetags-mod-")
            && !name.startsWith(".vibetags-cache")
            && !name.startsWith(ServiceRegistry.LOCKS_REPORT_FILE)
            // An empty lock file is held, never read: GenerationLock's and the baseline's.
            && !name.endsWith(".lock");
    }

    /**
     * The opt-ins whose activation turns on content rather than presence: {@code AGENTS.md} beside
     * another AI file is active only once it carries a marker pair (invariant 4), and the NOTE
     * printed when it is skipped tells the user to paste one; and a YAML file the generated block
     * would break is inactive until the user changes it ({@link ServiceRegistry#blockedBy}). Empty
     * for every other key and state, so the digest of a project with neither is unchanged.
     */
    private static String contentState(String key, Path path) {
        if ("codex".equals(key)) {
            return ServiceRegistry.carriesGeneratedBlock(path) ? " marked" : "";
        }
        return ServiceRegistry.blockedBy(key, path) == null ? "" : " blocked";
    }

    /**
     * What sits at {@code path}. Most opt-in paths are absent, so that is asked first, by the one
     * call that answers it without throwing; the attributes of the few that exist are read once.
     */
    private static String kindOf(Path path) {
        if (Files.notExists(path)) {
            return "none";
        }
        try {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            if (attributes.isDirectory()) {
                return "dir";
            }
            return attributes.isRegularFile() ? "file" : "other";
        } catch (IOException | RuntimeException absent) {
            return "none";
        }
    }

    /**
     * {@code path} relative to {@code base}, which the caller has already normalized, or in full when
     * it lies elsewhere. A string prefix rather than {@link Path#relativize}: this runs once per
     * source file, and relativize was half of what the digest allocated.
     */
    private static String name(Path base, Path path) {
        String prefix = base.toString() + base.getFileSystem().getSeparator();
        String full = path.toString();
        String relative = full.startsWith(prefix) ? full.substring(prefix.length()) : full;
        return PathStrings.forwardSlashes(relative);
    }

    /** SHA-256 of {@code file}, streamed through {@code buffer} rather than read into one array per file. */
    private static @Nullable String hashOf(MessageDigest fileSha, byte[] buffer, Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                fileSha.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(fileSha.digest());
        } catch (IOException | RuntimeException unreadable) {
            fileSha.reset();
            return null;
        }
    }

    /**
     * The module the annotations jar declares through its {@code Automatic-Module-Name} manifest
     * entry ({@code vibetags-annotations/pom.xml}). A JPMS consumer {@code requires} it by this name,
     * and a module-path lookup has to name it.
     */
    static final String ANNOTATIONS_MODULE = "se.deversity.vibetags.annotations";

    /**
     * A hash of every guardrail annotation's class file as the compile class path supplies it, or,
     * failing that, the module path, read through {@link Filer#getResource} so it is the copy javac
     * takes defaults from, not the one on the processor path. The module path is the second lookup
     * because a JPMS consumer has the annotations there and not on the class path, and a class-path
     * lookup alone hashed every type as absent on every build and took the exit past a changed
     * default (#1066). A type neither path carries (only off the processor path) is hashed as
     * absent, which is stable and so keeps the exit it had.
     */
    public static String annotationsIdentity(Filer filer) {
        MessageDigest sha = sha256();
        byte[] buffer = new byte[8192];
        for (Class<? extends Annotation> type : GuardrailAnnotations.ALL) {
            line(sha, "type " + type.getName());
            String classFile = type.getSimpleName() + ".class";
            if (!hashResource(sha, buffer, filer, StandardLocation.CLASS_PATH, type.getPackageName(), classFile)
                    && !hashResource(sha, buffer, filer, StandardLocation.MODULE_PATH,
                        ANNOTATIONS_MODULE + "/" + type.getPackageName(), classFile)) {
                line(sha, "absent");
            }
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    /**
     * Feeds the bytes of one resource to {@code sha}; false, with nothing fed, when {@code location}
     * does not carry it. A read that fails part way leaves a partial hash, which can only make the
     * digest differ from the last build and so cost a regeneration, never skip one.
     */
    private static boolean hashResource(MessageDigest sha, byte[] buffer, Filer filer, StandardLocation location,
                                        String moduleAndPkg, String relativeName) {
        try {
            FileObject file = filer.getResource(location, moduleAndPkg, relativeName);
            try (InputStream in = file.openInputStream()) {
                int read;
                while ((read = in.read(buffer)) != -1) {
                    sha.update(buffer, 0, read);
                }
            }
            return true;
        } catch (IOException | RuntimeException absent) {
            return false;
        }
    }

    private static void line(MessageDigest sha, String text) {
        sha.update(text.getBytes(StandardCharsets.UTF_8));
        sha.update((byte) '\n');
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every Java platform must provide SHA-256", e);
        }
    }
}

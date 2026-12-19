package se.deversity.vibetags.cli;

import java.io.File;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Entry point for the VibeTags companion CLI.
 *
 * <p>Two commands, both thin by design: {@code init} creates the opt-in files whose presence
 * the annotation processor honours, and {@code doctor} reports the project's VibeTags health.
 * Everything platform-specific — the opt-in key list, the file paths, the marker strings —
 * is read from {@code vibetags-processor} so this tool cannot drift from what the processor
 * actually does.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args, utf8(System.out), utf8(System.err), Path.of("").toAbsolutePath()));
    }

    /**
     * A console stream that always writes UTF-8. {@code System.out} encodes with the platform
     * console charset, which on Windows is Cp1252 whenever stdout is a pipe or a file, so the
     * em-dashes in doctor output arrived in CI logs as a single stray byte. Wrapping the
     * existing stream keeps the bytes this layer produces untouched: a PrintStream passes
     * {@code write(byte[])} through without re-encoding.
     */
    static PrintStream utf8(OutputStream raw) {
        return new PrintStream(raw, true, StandardCharsets.UTF_8);
    }

    /**
     * Testable dispatch: parses the global {@code --dir} option, routes to the command, and
     * returns the process exit code (0 = success/healthy, 1 = problems found, 2 = usage error).
     */
    static int run(String[] args, PrintStream out, PrintStream err, Path defaultDir) {
        List<String> rest = new ArrayList<>(Arrays.asList(args));
        Optional<Path> dir = dirOption(rest, defaultDir, err);
        if (dir.isEmpty()) {
            return 2;
        }
        // Anywhere, not only first: "doctor --help" is how most people ask a command what it takes,
        // and it used to fail as a stray argument (#920).
        if (rest.isEmpty() || rest.contains("--help") || rest.contains("-h")) {
            usage(out);
            return rest.isEmpty() ? 2 : 0;
        }
        if (!Files.isDirectory(dir.get())) {
            err.println("error: not a directory: " + dir.get());
            return 2;
        }
        String command = rest.remove(0);
        try {
            return switch (command) {
                case "init" -> new InitCommand(out, err, dir.get()).run(rest);
                case "doctor" -> doctor(rest, out, err, dir.get());
                case "--version", "version" -> {
                    out.println("vibetags-cli " + version());
                    yield 0;
                }
                default -> {
                    err.println("error: unknown command '" + command + "'");
                    usage(err);
                    yield 2;
                }
            };
        } catch (UncheckedIOException e) {
            err.println("error: " + e.getMessage()
                + (e.getCause() != null ? ": " + e.getCause().getMessage() : ""));
            return 1;
        }
    }

    /**
     * Removes {@code --dir <path>} from {@code rest} and returns its path, {@code defaultDir} when the
     * option is absent, or empty after printing why the value is unusable.
     */
    private static Optional<Path> dirOption(List<String> rest, Path defaultDir, PrintStream err) {
        int at = rest.indexOf("--dir");
        if (at < 0) {
            return Optional.of(defaultDir);
        }
        if (at + 1 >= rest.size()) {
            err.println("error: --dir needs a path");
            return Optional.empty();
        }
        try {
            Path dir = Path.of(rest.get(at + 1)).toAbsolutePath();
            rest.remove(at + 1);
            rest.remove(at);
            return Optional.of(dir);
        } catch (InvalidPathException e) {
            err.println("error: --dir is not a valid path: " + e.getMessage());
            return Optional.empty();
        }
    }

    private static int doctor(List<String> rest, PrintStream out, PrintStream err, Path dir) {
        boolean context = rest.remove("--context");
        Optional<List<Path>> classpath = doctorClasspath(rest, err);
        if (classpath.isEmpty()) {
            return 2;
        }
        if (!rest.isEmpty()) {
            /* A stray argument used to be ignored, so "doctor /other/project" quietly
               reported on the current directory instead. */
            err.println("error: doctor takes no arguments (use --dir <path>, "
                + "--classpath <entries>, --context): " + String.join(" ", rest));
            return 2;
        }
        int health = new DoctorCommand(out, dir, classpath.get()).run();
        if (context) {
            // Informational: a heavy file is not a finding, so the exit code stays health's.
            new ContextWeight(out, dir).run();
        }
        return health;
    }

    /**
     * Removes {@code --classpath <entries>} from {@code rest} and returns its entries (none when the
     * option is absent), or empty after printing why the value is unusable. Entries are separated by
     * the platform path separator, like {@code java -cp}, so a Maven or Gradle compile classpath can
     * be passed as printed (#691).
     */
    private static Optional<List<Path>> doctorClasspath(List<String> rest, PrintStream err) {
        List<Path> entries = new ArrayList<>();
        int at = rest.indexOf("--classpath");
        if (at < 0) {
            return Optional.of(entries);
        }
        if (at + 1 >= rest.size()) {
            err.println("error: --classpath needs jars or class directories, separated by '"
                + File.pathSeparator + "'");
            return Optional.empty();
        }
        for (String entry : Pattern.compile(Pattern.quote(File.pathSeparator)).splitAsStream(rest.get(at + 1)).toList()) {
            if (entry.isBlank()) {
                continue;
            }
            try {
                entries.add(Path.of(entry.strip()).toAbsolutePath());
            } catch (InvalidPathException e) {
                err.println("error: --classpath entry is not a valid path: " + e.getMessage());
                return Optional.empty();
            }
        }
        rest.remove(at + 1);
        rest.remove(at);
        return Optional.of(entries);
    }

    /** The jar's Implementation-Version, or a placeholder when run from unpackaged classes. */
    static String version() {
        String v = Main.class.getPackage().getImplementationVersion();
        return v != null ? v : "(unreleased)";
    }

    private static void usage(PrintStream to) {
        to.println("""
            vibetags — companion CLI for the VibeTags annotation processor

            Usage:
              vibetags init --list                     list every opt-in platform key
              vibetags init --platforms claude,cursor  activate platforms (creates their opt-in files)
              vibetags doctor                          report the project's VibeTags health
              vibetags doctor --classpath <entries>    also read Kotlin value classes from these jars
                                                       and class directories (a compile classpath)
              vibetags doctor --context                also weigh the active guardrail files: bytes,
                                                       the generated share, and per-section sizes
              vibetags --version                       print the CLI version

            Options:
              --dir <path>   project root to operate on (default: current directory)

            File presence is the opt-in signal: the processor only regenerates files that already
            exist. `init` creates them because you asked; the processor itself never will.""");
    }
}

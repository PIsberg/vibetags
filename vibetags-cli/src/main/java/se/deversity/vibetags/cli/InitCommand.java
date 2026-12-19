package se.deversity.vibetags.cli;

import se.deversity.vibetags.processor.internal.DeprecatedServices;
import se.deversity.vibetags.processor.internal.ServiceRegistry;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * {@code vibetags init} — activates AI platforms by creating their opt-in files.
 *
 * <p>The processor's contract is that file presence is the user's opt-in signal, and the
 * processor itself never creates an output file. This command is the documented way a user
 * states that intent: {@code --platforms claude,cursor} creates exactly the named files,
 * empty, for the next compile to fill. Keys and paths come from
 * {@link ServiceRegistry}, so the list shown here is the list the processor honours.
 */
final class InitCommand {

    private final PrintStream out;
    private final PrintStream err;
    private final Path dir;

    InitCommand(PrintStream out, PrintStream err, Path dir) {
        this.out = out;
        this.err = err;
        this.dir = dir;
    }

    int run(List<String> args) {
        List<String> notUnderstood = notUnderstood(args);
        if (!notUnderstood.isEmpty()) {
            /* A misspelt flag used to be ignored and the command went ahead without it. */
            err.println("error: init does not understand: " + String.join(" ", notUnderstood));
            return 2;
        }
        Map<String, Path> serviceFiles = ServiceRegistry.buildServiceFileMap(dir);
        Set<String> optIn = ServiceRegistry.optInKeys();

        if (args.contains("--list")) {
            list(serviceFiles, optIn);
            return 0;
        }
        List<String> requested = requestedKeys(args);
        if (requested.isEmpty()) {
            out.println("Nothing created. Pick platforms first:");
            out.println();
            list(serviceFiles, optIn);
            out.println();
            out.println("then: vibetags init --platforms <key,key,...>");
            return 2;
        }

        List<String> unknown = requested.stream()
            .filter(key -> !optIn.contains(key))
            .toList();
        if (!unknown.isEmpty()) {
            err.println("error: unknown platform key(s): " + String.join(", ", unknown));
            err.println("valid keys come from `vibetags init --list`");
            return 2;
        }
        return activate(requested, serviceFiles);
    }

    /** What is left of {@code args} without {@code --list} and {@code --platforms <value>}. */
    private static List<String> notUnderstood(List<String> args) {
        List<String> rest = new ArrayList<>(args);
        rest.remove("--list");
        int platformsAt = rest.indexOf("--platforms");
        if (platformsAt >= 0) {
            rest.remove(platformsAt);
            if (platformsAt < rest.size()) {
                rest.remove(platformsAt);
            }
        }
        return rest;
    }

    /**
     * The keys named after {@code --platforms}. Blank entries are typos in the list (",claude",
     * "claude,,cursor"), not keys, and a key named twice is one request; each used to fail or report
     * twice (#920).
     */
    private static List<String> requestedKeys(List<String> args) {
        int at = args.indexOf("--platforms");
        if (at < 0 || at + 1 >= args.size()) {
            return List.of();
        }
        return Arrays.stream(args.get(at + 1).split(","))
            .map(String::trim)
            .filter(key -> !key.isEmpty())
            .distinct()
            .toList();
    }

    /** What became of one requested key. */
    private enum Outcome { CREATED, ALREADY_ACTIVE, REFUSED }

    /** Opts in each of {@code requested}, reports them, and returns the exit code. */
    private int activate(List<String> requested, Map<String, Path> serviceFiles) {
        List<String> created = new ArrayList<>();
        List<String> alreadyActive = new ArrayList<>();
        int refused = 0;
        for (String key : requested) {
            // Every key reaching here passed run()'s optInKeys() filter, and every opt-in key has an
            // entry in this map — pinned by ServiceRegistryKeyParityTest, because the two lists are
            // maintained by hand and a drift between them would surface here as a bare NPE on an
            // otherwise valid command line.
            Path path = Objects.requireNonNull(serviceFiles.get(key),
                "opt-in key " + key + " has no path in buildServiceFileMap");
            String line = key + " (" + dir.relativize(path) + ")";
            switch (optIn(key, path)) {
                case CREATED -> created.add(line);
                case ALREADY_ACTIVE -> alreadyActive.add(line);
                case REFUSED -> refused++;
            }
        }

        created.forEach(line -> out.println("created:        " + line));
        alreadyActive.forEach(line -> out.println("already active: " + line));
        if (!created.isEmpty()) {
            out.println();
            out.println("Now compile (mvn compile / gradle build) and the processor fills them in.");
            out.println("Processor not wired into the build yet? `vibetags doctor` will tell you.");
        }
        return refused > 0 ? 1 : 0;
    }

    /** Creates the opt-in entry for one key unless it is there already or must not be created. */
    private Outcome optIn(String key, Path path) {
        if (ServiceRegistry.isOptedIn(key, path)) {
            return Outcome.ALREADY_ACTIVE;
        }
        String refusal = refusal(key, path);
        if (!refusal.isEmpty()) {
            err.println("error: refusing " + key + " — " + dir.relativize(path) + refusal);
            return Outcome.REFUSED;
        }
        try {
            if (!create(key, path)) {
                return Outcome.ALREADY_ACTIVE;
            }
        } catch (IOException e) {
            err.println("error: could not create " + dir.relativize(path) + ": " + e.getMessage());
            return Outcome.REFUSED;
        }
        if (!deprecation(key).isEmpty()) {
            err.println("warning: " + key + " is deprecated: VibeTags stops writing " + dir.relativize(path)
                + " in the next major version" + deprecation(key) + "; see docs/PLATFORMS.md");
        }
        return Outcome.CREATED;
    }

    /** Why {@code path} must not be created, as the rest of the error after its name; empty when it may be. */
    private String refusal(String key, Path path) {
        if (Files.exists(path)) {
            // The entry is there as the other kind: a .clinerules file where cline_granular writes a
            // directory, left over from the single-file service #645 removed. Reporting it
            // active would tell the user they got the form they asked for.
            return " already exists as a " + (Files.isDirectory(path) ? "directory" : "file") + ", but " + key
                + " writes a " + (ServiceRegistry.writesDirectory(key) ? "directory" : "file")
                + "; nothing was changed";
        }
        return escapesRoot(path)
            ? " resolves outside the project root (symlinked parent?); nothing was created" : "";
    }

    /**
     * Creates the directory or empty file {@code key} opts in with. False when a file appeared since
     * the caller looked: someone else's opt-in, which is the same thing as already active.
     */
    private static boolean create(String key, Path path) throws IOException {
        if (ServiceRegistry.writesDirectory(key)) {
            Files.createDirectories(path);
            return true;
        }
        // One getParent() call, not two: the guard has to test the same reference the
        // createDirectories call dereferences, or it is not a guard.
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        return createFile(path);
    }

    private static boolean createFile(Path path) throws IOException {
        try {
            Files.createFile(path);
            return true;
        } catch (FileAlreadyExistsException e) {
            return false;
        }
    }

    /**
     * True when creating {@code path} would land outside the project root: the deepest
     * ancestor that already exists on disk resolves, symlinks and all, to somewhere the
     * root does not contain. Only components that exist before the create can redirect it,
     * so checking the existing prefix is sufficient — and it runs before anything is
     * written. A checkout can carry a hostile symlink ({@code .github} pointing at an
     * absolute path, say), and init must not follow it out of the tree it was asked to
     * operate on. Unresolvable ancestry (a broken link at the target, an unreadable
     * parent) refuses too rather than guessing.
     */
    private boolean escapesRoot(Path path) {
        Path existing = path;
        while (existing != null && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return true;
        }
        try {
            return !existing.toRealPath().startsWith(dir.toRealPath());
        } catch (IOException e) {
            return true;
        }
    }

    private void list(Map<String, Path> serviceFiles, Set<String> optIn) {
        out.println("Opt-in platform keys (file presence = opt-in):");
        // TreeMap: stable, scannable order for humans and for tests.
        new TreeMap<>(serviceFiles).forEach((key, path) -> {
            if (optIn.contains(key)) {
                // By kind, not existence: a leftover .clinerules file does not make cline_granular active.
                String marker = ServiceRegistry.isOptedIn(key, path) ? "  [active]" : "";
                out.println("  " + key + " -> " + dir.relativize(path) + marker
                    + (deprecation(key).isEmpty() ? "" : "  [deprecated" + deprecation(key) + "]"));
            }
        });
    }

    /**
     * For a key the next major version stops writing, a clause naming what to use instead; empty for
     * a current key. The processor already leaves these out of its own suggestions, so the list a new
     * project picks from has to say the same thing.
     */
    private static String deprecation(String key) {
        String replacement = DeprecatedServices.replacement(key);
        if (replacement == null) {
            return "";
        }
        return "none".equals(replacement) ? ", nothing replaces it" : ", use " + replacement.replace(",", " or ");
    }
}

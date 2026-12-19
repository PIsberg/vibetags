package se.deversity.vibetags.cli;

import se.deversity.vibetags.processor.internal.MarkerLines;
import se.deversity.vibetags.processor.internal.GuardrailFileWriter;
import se.deversity.vibetags.processor.internal.ServiceRegistry;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * {@code vibetags doctor --context}: what the active guardrail files weigh, and which generated
 * sections the weight is in (<a href="https://github.com/PIsberg/vibetags/issues/840">issue #840</a>).
 *
 * <p>Every file an agent loads on every session spends context before the agent has read a line of
 * code, and the generated block is usually most of it. This reports bytes rather than an opinion:
 * per file, the part inside {@code VIBETAGS-START}/{@code END} markers, and per generated section
 * how many bytes and entries it holds and how many times it appears. A section appearing twice is
 * the signature of a block rendered once per source set (issue #839).
 *
 * <p>Tokens are shown as bytes / 4. That is a rough estimate for English and XML, not a tokenizer,
 * and the report says so; the byte counts are exact.
 *
 * <p>Scoped rule directories are listed apart from the files: the tools that read them load a rule
 * file when a matching source file is opened, not on every session. Exclusion lists
 * ({@code .aiexclude}, {@code *ignore}) are left out: they steer what a tool reads and are not
 * instructions to it.
 */
final class ContextWeight {

    private static final Pattern XML_SECTION = Pattern.compile(" {2}<([a-z_]+)>");
    private static final String XML_CLOSE = "</project_guardrails>";
    private static final String MD_SECTION = "## ";

    private final PrintStream out;
    private final Path dir;

    ContextWeight(PrintStream out, Path dir) {
        this.out = out;
        this.dir = dir;
    }

    /** Prints the report. Unreadable files are named, never counted as empty. */
    void run() {
        Map<String, Path> serviceFiles = ServiceRegistry.buildServiceFileMap(dir);
        List<Path> files = new ArrayList<>();
        List<Path> directories = new ArrayList<>();
        for (String key : ServiceRegistry.resolveActiveServices(serviceFiles)) {
            Path path = serviceFiles.get(key);
            if (path == null || ServiceRegistry.isIgnoreService(key)) {
                continue;
            }
            if (ServiceRegistry.writesDirectory(key)) {
                directories.add(path);
            } else if (Files.isRegularFile(path)) {
                files.add(path);
            }
        }
        files.sort(Comparator.comparing(Path::toString));
        directories.sort(Comparator.comparing(Path::toString));

        out.println();
        out.println("context weight (bytes are exact UTF-8; ~tokens is bytes / 4, an estimate, not a tokenizer):");
        if (files.isEmpty() && directories.isEmpty()) {
            out.println("  no active guardrail files");
            return;
        }
        reportFiles(files).forEach(this::reportSections);
        if (!directories.isEmpty()) {
            out.println("  scoped rule directories (a tool loads a file here when a matching source is opened):");
            directories.forEach(this::reportDirectory);
        }
    }

    /** Prints a row per file and the total, and returns the sections of each file that has any. */
    private Map<Path, List<Section>> reportFiles(List<Path> files) {
        Map<Path, List<Section>> breakdowns = new LinkedHashMap<>();
        long totalBytes = 0;
        long totalGenerated = 0;
        for (Path file : files) {
            Optional<String> read = read(file);
            if (read.isEmpty()) {
                out.println("  " + name(file) + ": could not read (permissions? not UTF-8?), not counted");
                continue;
            }
            long bytes = bytes(read.get());
            Optional<String> generated = generatedRegion(read.get());
            long generatedBytes = generated.map(ContextWeight::bytes).orElse(0L);
            totalBytes += bytes;
            totalGenerated += generatedBytes;
            out.println(String.format(Locale.ROOT, "  %-44s %,9d B  ~%,7d tokens  generated %s",
                name(file), bytes, bytes / 4, generated.isEmpty() ? "n/a (no markers)" : share(generatedBytes, bytes)));
            List<Section> sections = generated.map(ContextWeight::sections).orElse(List.of());
            if (!sections.isEmpty()) {
                breakdowns.put(file, sections);
            }
        }
        out.println(String.format(Locale.ROOT, "  %-44s %,9d B  ~%,7d tokens  generated %,d B",
            "total (" + files.size() + " file" + (files.size() == 1 ? "" : "s") + ")",
            totalBytes, totalBytes / 4, totalGenerated));
        return breakdowns;
    }

    /** The generated part of a file that holds a generated block, so {@code bytes} is never zero. */
    private static String share(long generatedBytes, long bytes) {
        return String.format(Locale.ROOT, "%,d B (%d%%)", generatedBytes, generatedBytes * 100 / bytes);
    }

    private void reportSections(Path file, List<Section> sections) {
        out.println("  generated sections in " + name(file) + ", largest first:");
        for (Section s : sections) {
            // The name goes last: headings carry emoji, whose display width no padding can predict.
            out.println(String.format(Locale.ROOT, "    %,9d B  %4d entr%s  %s%s",
                s.bytes, s.entries, s.entries == 1 ? "y  " : "ies", s.name,
                s.occurrences > 1 ? "  (appears " + s.occurrences + " times)" : ""));
        }
    }

    private void reportDirectory(Path directory) {
        if (!Files.isDirectory(directory)) {
            out.println("  " + name(directory) + "/: not a directory");
            return;
        }
        long count = 0;
        long bytes = 0;
        try (Stream<Path> walk = Files.walk(directory)) {
            for (Path file : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                count++;
                bytes += Files.size(file);
            }
        } catch (IOException e) {
            out.println("  " + name(directory) + "/: could not walk (" + e.getMessage() + "), not counted");
            return;
        }
        out.println(String.format(Locale.ROOT, "    %-42s %,9d B  %d file%s",
            name(directory) + "/", bytes, count, count == 1 ? "" : "s"));
    }

    /**
     * The block the writer manages, or empty when the file has none: found with the writer's own
     * search, so a marker quoted in prose or an example pair in a code fence is hand-written text
     * here too, not the start of the generated share (#919).
     */
    static Optional<String> generatedRegion(String text) {
        for (String[] markers : new String[][]{
                {GuardrailFileWriter.MARKER_START_MD, GuardrailFileWriter.MARKER_END_MD},
                {GuardrailFileWriter.MARKER_START_HASH, GuardrailFileWriter.MARKER_END_HASH}}) {
            int start = MarkerLines.indexOfBlockStart(text, markers[0]);
            if (start < 0) {
                continue;
            }
            int from = start + markers[0].length();
            int end = MarkerLines.indexOfMarkerLine(text, markers[1], from);
            if (end >= 0) {
                return Optional.of(text.substring(from, end));
            }
        }
        return Optional.empty();
    }

    /**
     * The generated region's sections, largest first: {@code <tag>} sections of a
     * {@code <project_guardrails>} block (each with the rule sentence after it), or {@code ## }
     * headings of a Markdown one. Whatever no section covers is reported as the scaffold.
     */
    static List<Section> sections(String generated) {
        Map<String, Section> byName = new LinkedHashMap<>();
        Section current = null;
        long covered = 0;
        for (String raw : generated.split("\n", -1)) {
            String line = raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
            Optional<String> opened = sectionOpenedBy(line);
            if (opened.isPresent()) {
                current = byName.computeIfAbsent(opened.get(), Section::new);
                current.occurrences++;
            } else if (isOutsideSections(line)) {
                current = null;
            }
            if (current != null) {
                long lineBytes = bytes(raw) + 1;
                current.bytes += lineBytes;
                covered += lineBytes;
                current.entries += isEntry(line) ? 1 : 0;
            }
        }
        List<Section> result = new ArrayList<>(byName.values());
        if (!result.isEmpty()) {
            Section scaffold = new Section("(header, wrapper, text outside sections)");
            scaffold.bytes = Math.max(0, bytes(generated) - covered);
            result.add(scaffold);
        }
        result.sort(Comparator.comparingLong((Section s) -> s.bytes).reversed());
        return result;
    }

    /** The name of the section that starts on {@code line}, or empty when none does. */
    private static Optional<String> sectionOpenedBy(String line) {
        Matcher xml = XML_SECTION.matcher(line);
        if (xml.matches()) {
            return Optional.of("<" + xml.group(1) + ">");
        }
        return line.startsWith(MD_SECTION)
            ? Optional.of(line.substring(MD_SECTION.length()).strip()) : Optional.empty();
    }

    /** A line of the block's wrapper, which ends the section before it and belongs to none. */
    private static boolean isOutsideSections(String line) {
        return line.equals(XML_CLOSE) || line.startsWith("<!-- #") || line.equals("<project_guardrails>");
    }

    /** An element line of an XML section, or a bullet of a Markdown one. */
    private static boolean isEntry(String line) {
        boolean xmlElement = line.startsWith("    <") && !line.startsWith("    </") && !line.startsWith("    <note>");
        return xmlElement || line.startsWith("- ");
    }

    private String name(Path path) {
        return dir.relativize(path).toString().replace('\\', '/');
    }

    private static long bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }

    private static Optional<String> read(Path file) {
        try {
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** One generated section: bytes and entries summed over every time it appears. */
    static final class Section {
        final String name;
        long bytes;
        int entries;
        int occurrences;

        Section(String name) {
            this.name = name;
        }
    }
}

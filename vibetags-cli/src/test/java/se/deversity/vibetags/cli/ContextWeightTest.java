package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The {@code doctor --context} report on its own: every row it prints, and how the generated region
 * is cut into sections. {@link DoctorCommandTest} covers that doctor prints it on request only.
 */
class ContextWeightTest {

    private static final String HEADER =
        "context weight (bytes are exact UTF-8; ~tokens is bytes / 4, an estimate, not a tokenizer):";
    private static final String REST = "(header, wrapper, text outside sections)";

    @TempDir
    Path dir;

    private List<String> report() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        new ContextWeight(new PrintStream(stdout, true, StandardCharsets.UTF_8), dir).run();
        return stdout.toString(StandardCharsets.UTF_8).lines().toList();
    }

    private static List<String> sections(String generated) {
        return ContextWeight.sections(generated).stream()
            .map(s -> s.name + " " + s.bytes + " B, " + s.entries + " entries, x" + s.occurrences).toList();
    }

    @Test
    void nothingOptedIn() {
        assertEquals(List.of("", HEADER, "  no active guardrail files"), report());
    }

    @Test
    void filesThenSectionsThenDirectories() throws Exception {
        Files.writeString(dir.resolve("CLAUDE.md"), "mine\n<!-- VIBETAGS-START -->\n<project_guardrails>\n"
            + "  <locked_files>\n    <file path=\"a.B\"/>\n  </locked_files>\n</project_guardrails>\n"
            + "<!-- VIBETAGS-END -->\n");
        Files.writeString(dir.resolve(".cursorrules"), "é, by hand\n");
        Files.writeString(dir.resolve(".aiexclude"), "left out: it steers reading and is no instruction\n");
        Files.createDirectories(dir.resolve(".claude/rules/nested"));
        Files.writeString(dir.resolve(".claude/rules/nested/a.md"), "12345");

        assertEquals(List.of("", HEADER,
            "  .cursorrules                                        12 B  ~      3 tokens  generated n/a (no markers)",
            "  CLAUDE.md                                          152 B  ~     38 tokens  generated 102 B (67%)",
            "  total (2 files)                                    164 B  ~     41 tokens  generated 102 B",
            "  generated sections in CLAUDE.md, largest first:",
            "           58 B     1 entry    <locked_files>",
            "           44 B     0 entries  " + REST,
            "  scoped rule directories (a tool loads a file here when a matching source is opened):",
            "    .claude/rules/                                     5 B  1 file"), report());
    }

    @Test
    void rowsAreSortedByPath() throws Exception {
        for (String file : new String[]{"llms.txt", "GEMINI.md", "CLAUDE.md", ".cursorrules", "QWEN.md"}) {
            Files.writeString(dir.resolve(file), "");
        }
        for (String rules : new String[]{".windsurf/rules", ".cursor/rules", ".claude/rules"}) {
            Files.createDirectories(dir.resolve(rules));
        }
        List<String> names = report().stream().skip(2).map(l -> l.strip().split(" ")[0]).toList();
        assertEquals(List.of(".cursorrules", "CLAUDE.md", "GEMINI.md", "QWEN.md", "llms.txt", "total", "scoped",
            ".claude/rules/", ".cursor/rules/", ".windsurf/rules/"), names);
    }

    @Test
    void emptyAndUnreadableFilesAreNamed() throws Exception {
        Files.writeString(dir.resolve("CLAUDE.md"), "");
        Files.write(dir.resolve(".cursorrules"), new byte[]{(byte) 0xC3, (byte) 0x28});   // not UTF-8

        assertEquals(List.of("", HEADER,
            "  .cursorrules: could not read (permissions? not UTF-8?), not counted",
            "  CLAUDE.md                                            0 B  ~      0 tokens  generated n/a (no markers)",
            "  total (2 files)                                      0 B  ~      0 tokens  generated 0 B"), report());
    }

    @Test
    void anEmptyBlockIsGeneratedButHasNoSections() throws Exception {
        Files.writeString(dir.resolve("CLAUDE.md"), "<!-- VIBETAGS-START --><!-- VIBETAGS-END -->");
        assertEquals(List.of("", HEADER,
            "  CLAUDE.md                                           44 B  ~     11 tokens  generated n/a (no markers)",
            "  total (1 file)                                      44 B  ~     11 tokens  generated 0 B"), report());

        Files.writeString(dir.resolve("CLAUDE.md"), "<!-- VIBETAGS-START -->\n<!-- VIBETAGS-END -->\n");
        assertEquals("  CLAUDE.md                                           46 B  ~     11 tokens  generated 1 B (2%)",
            report().get(2));
        assertEquals(4, report().size(), "no section rows: " + report());
    }

    @Test
    void aDirectoryAloneIsStillReported() throws Exception {
        Files.createDirectories(dir.resolve(".claude/rules"));
        assertEquals(List.of("", HEADER,
            "  total (0 files)                                      0 B  ~      0 tokens  generated 0 B",
            "  scoped rule directories (a tool loads a file here when a matching source is opened):",
            "    .claude/rules/                                     0 B  0 files"), report());
    }

    @Test
    void xmlSections_countElementsButNotClosersOrNotes() {
        assertEquals(List.of("<b> 73 B, 2 entries, x1", "<a> 14 B, 0 entries, x1", REST + " 45 B, 0 entries, x0")
                .stream().sorted().toList(),
            sections("\n<project_guardrails>\n  <a>\n  </a>\n\n  <b>\n    <note>n</note>\n    <x>\n    </x>\n    <y/>\n"
                + "  </b>\n<rule>r</rule>\n</project_guardrails>\n\n").stream().sorted().toList());
    }

    @Test
    void markdownSections_countBulletsAndSumARepeatedHeading() {
        assertEquals(List.of("LOCKED 46 B, 3 entries, x2", "NOTES 12 B, 0 entries, x1", REST + " 9 B, 0 entries, x0"),
            sections("# Title\n\n\n## LOCKED\n- a\n  - nested\n- b\n## NOTES\nx\n\n## LOCKED \r\n- c\n"));
    }

    @Test
    void aTopLevelCommentHeadingEndsTheSection() {
        assertEquals(List.of(REST + " 20 B, 0 entries, x0", "A 7 B, 0 entries, x1"),
            sections("## A\nx\n<!-- # next -->\ntext"));
    }

    @Test
    void textWithoutASectionHasNoBreakdown() {
        assertEquals(List.of(), sections("\nplain\n- bullet\n"));
    }
}

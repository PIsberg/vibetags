package se.deversity.vibetags.processor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Unreleased section of {@code docs/CHANGELOG.md} keeps refactors apart from behaviour changes
 * (#1245). A consumer reads {@code ### Changed} for what will act differently in their build; a
 * refactor changes no output, so filing one there buries the entries that matter. Refactors go
 * under {@code ### Refactored}, which sits between {@code ### Changed} and {@code ### Fixed}.
 *
 * <p>Only the Unreleased section is checked: released sections are history, and they predate the
 * convention.
 */
@DisplayName("The CHANGELOG's Unreleased section files refactors under Refactored")
class ChangelogUnreleasedSectionsTest {

    /** {@code vibetags/} is the surefire working directory; its parent is the repo root. */
    private static final Path CHANGELOG = Paths.get("").toAbsolutePath().getParent().resolve("docs/CHANGELOG.md");

    /** The order Keep a Changelog gives, with Refactored after Changed. */
    private static final List<String> ORDER =
        List.of("Added", "Changed", "Refactored", "Deprecated", "Removed", "Fixed", "Security");

    /** The leads this changelog has used for a refactor entry. */
    private static final Pattern REFACTOR_LEAD = Pattern.compile(
        "moved out of|is split|are split|split into|split by|a class of its own|in named steps|in three named steps"
            + "|reads as its|one code path|one object with a method per case",
        Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("each heading appears once, in Keep a Changelog order with Refactored after Changed")
    void headingsAreKnownUniqueAndOrdered() throws IOException {
        List<String> headings = headings(unreleased());
        int last = -1;
        for (String heading : headings) {
            int at = ORDER.indexOf(heading);
            assertTrue(at >= 0, "unknown Unreleased heading ### " + heading + "; use one of " + ORDER);
            assertTrue(at > last, "### " + heading + " is out of order or repeated in " + headings
                + "; the order is " + ORDER);
            last = at;
        }
    }

    @Test
    @DisplayName("no refactor is filed under Changed")
    void changedHoldsNoRefactor() throws IOException {
        List<String> misfiled = new ArrayList<>();
        for (String lead : leads(section(unreleased(), "Changed"))) {
            if (REFACTOR_LEAD.matcher(lead).find()) {
                misfiled.add(lead);
            }
        }
        assertEquals(List.of(), misfiled, "these refactors belong under ### Refactored (#1245)");
    }

    private static String unreleased() throws IOException {
        String text = Files.readString(CHANGELOG, StandardCharsets.UTF_8).replace("\r\n", "\n");
        int start = text.indexOf("\n## [Unreleased]");
        assertTrue(start >= 0, "docs/CHANGELOG.md has no ## [Unreleased] section");
        int end = text.indexOf("\n## [", start + 1);
        return end < 0 ? text.substring(start) : text.substring(start, end);
    }

    private static List<String> headings(String body) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?m)^### (.+)$").matcher(body);
        while (m.find()) {
            out.add(m.group(1).trim());
        }
        return out;
    }

    private static String section(String body, String heading) {
        int start = body.indexOf("\n### " + heading + "\n");
        if (start < 0) {
            return "";
        }
        int end = body.indexOf("\n### ", start + 1);
        return end < 0 ? body.substring(start) : body.substring(start, end);
    }

    /** The bold lead of each entry, which is where an entry says what kind of change it is. */
    private static List<String> leads(String section) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?ms)^- \\*\\*(.+?)\\*\\*").matcher(section);
        while (m.find()) {
            out.add(m.group(1).replaceAll("\\s+", " "));
        }
        return out;
    }
}

package se.deversity.vibetags.processor.internal;

/**
 * The pre-marker upgrade's text rules: whether a file still carries a legacy VibeTags block (the
 * generated header on a line of its own, bare or HTML-commented), and what is left of the file once
 * that block is stripped.
 *
 * <p>{@link GuardrailFileWriter} keeps only what {@link #strip} returns plus the new marked block,
 * so this is where invariant 2 is decided for a file written before markers existed: a byte too
 * much loses hand-written text, a byte too little keeps a stale block. {@code LegacyBlockTest}
 * pins the exact output.
 */
final class LegacyBlock {

    /** How far into a legacy block a closing tag is looked for when it has no {@code </project_guardrails>}. */
    private static final int LEGACY_RULE_WINDOW = 2000;

    /** The header as written, trimmed; matched only where it owns its line. */
    private final String generatedHeaderTrim;

    /** The header in its HTML-commented legacy form; matched only where it owns its line. */
    private final String commentedHeaderTrim;

    LegacyBlock(String generatedHeader) {
        this.generatedHeaderTrim = generatedHeader.trim();
        this.commentedHeaderTrim = "<!-- " + this.generatedHeaderTrim + " -->";
    }

    /**
     * True when {@code content} carries the generated header as a line of its own — the shape a
     * real legacy (pre-marker) VibeTags block starts with. A header merely <em>quoted</em> inside
     * a hand-written sentence must not count: the caller's next step is a whole-file rewrite that
     * keeps only the generated block, so a false positive here deletes every hand-authored line.
     */
    boolean hasHeaderLine(String content) {
        return MarkerLines.indexOfMarkerLine(content, commentedHeaderTrim, 0) >= 0
            || MarkerLines.indexOfMarkerLine(content, generatedHeaderTrim, 0) >= 0;
    }

    /**
     * Index just past the end of an XML-shaped legacy block that starts {@code rest}, or {@code -1}
     * when it is not one.
     *
     * <p>The block ends at its first {@code </project_guardrails>}, wherever that is, plus the
     * {@code <rule>} lines a block closes with. Looking only in the first 2,000 characters made a
     * longer block (a dozen guardrails) read as running to the end of the file, and the hand-written
     * text below it was dropped in the upgrade (#936). A block with no {@code </project_guardrails>}
     * keeps the bounded search for its last {@code </rule>}.
     */
    static int xmlBlockEnd(String rest) {
        String closer = "</project_guardrails>";
        int idx = rest.indexOf(closer);
        if (idx < 0) {
            String window = rest.length() > LEGACY_RULE_WINDOW ? rest.substring(0, LEGACY_RULE_WINDOW) : rest;
            int rule = window.lastIndexOf("</rule>");
            return rule < 0 ? -1 : rule + "</rule>".length();
        }
        return skipTrailingRuleLines(rest, idx + closer.length());
    }

    private static int skipTrailingRuleLines(String rest, int from) {
        int end = from;
        while (true) {
            int lineStart = end;
            while (lineStart < rest.length() && Character.isWhitespace(rest.charAt(lineStart))) {
                lineStart++;
            }
            int lineEnd = rest.indexOf('\n', lineStart);
            String line = (lineEnd < 0 ? rest.substring(lineStart) : rest.substring(lineStart, lineEnd)).strip();
            if (!line.startsWith("<rule>") || !line.endsWith("</rule>")) {
                return end;
            }
            end = lineEnd < 0 ? rest.length() : lineEnd;
        }
    }

    /**
     * Strips a legacy (pre-marker) VibeTags block, preserving genuine human content: a hand-written
     * prefix above the header, and for an XML-shaped block the text after its closer. A Markdown or
     * hash-comment block ran to the end of the file, so nothing after its header is kept.
     */
    String strip(String before) {
        if (before == null || before.isEmpty()) return before;

        // Line-anchored on purpose: a bare indexOf also matches the header *quoted* in
        // hand-authored prose, and everything from that citation onward was then treated as a
        // legacy generated block and eaten — the same corruption the marker matching already
        // survived (see indexOfMarkerLine). A real legacy header always owns its line.
        int legacyStart = MarkerLines.indexOfMarkerLine(before, commentedHeaderTrim, 0);
        if (legacyStart == -1) legacyStart = MarkerLines.indexOfMarkerLine(before, generatedHeaderTrim, 0);
        if (legacyStart == -1) return before;

        String rawPrefix = before.substring(0, legacyStart).stripTrailing();
        String rest = before.substring(legacyStart);

        // The only thing VibeTags ever wrote above its own header was one title line glued to it
        // ("# AUTO-GENERATED AI RULES", "# GitHub Copilot Instructions"). That line is boilerplate.
        // Anything else above the header was typed by a person, including a prefix made only of
        // headings and bullets: the old "any line that is not a heading, bullet or comment" test
        // threw a "## Coding rules / - Never use Lombok" prefix away as if it were ours.
        String title = rawPrefix.strip();
        boolean gluedTitle = !title.isEmpty() && title.indexOf('\n') < 0
            && (title.startsWith("#") || title.startsWith("<!--"))
            && !before.substring(rawPrefix.length(), legacyStart).contains("\n\n");
        boolean hasHumanPrefix = !rawPrefix.isEmpty() && !gluedTitle;
        String prefix = hasHumanPrefix ? rawPrefix : "";

        int blockEnd = xmlBlockEnd(rest);

        String humanContent;
        if (blockEnd > 0) {
            int nlAfter = rest.indexOf('\n', blockEnd);
            humanContent = nlAfter >= 0 ? rest.substring(nlAfter + 1).stripLeading() : "";
        } else {
            // A pre-marker Markdown or hash-comment block was written whole-file and ran to the end
            // of the file. Its first blank line separates the header from the body, not the block
            // from hand text, so taking "after the first blank line" as human re-kept the stale body.
            humanContent = "";
        }

        if (prefix.isEmpty()) return humanContent;
        if (humanContent.isEmpty()) return prefix;
        return prefix + "\n\n" + humanContent;
    }
}

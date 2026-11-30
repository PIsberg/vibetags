package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

/**
 * The text of a file that keeps a generated block between a marker pair, with no I/O: what the
 * file should hold once this round's rendering goes in (the block replaced, a block that lost its
 * end repaired, a legacy pre-marker block upgraded, or the block appended), and what is left once
 * a block is taken out of a granular rule file.
 *
 * <p>Invariant 2 is decided here: every hand-written byte outside the markers is kept, and kept in
 * its place. {@link GuardrailFileWriter} reads the file, chooses the case, and decides whether the
 * text is written; it warns and logs. {@code GuardrailFileWriterBlockTextTest} pins the bytes
 * through the writer and {@code MarkerBlockTextTest} calls this directly.
 */
final class MarkerBlockText {

    private final String markerStart;
    private final String markerEnd;
    /** The rendered YAML header, {@code ""} when the content has none. */
    private final String frontMatter;
    /** The rendered body between its markers, any marker line inside it defused. */
    private final String wrappedBody;
    private final LegacyBlock legacyBlock;

    /**
     * @param content     this round's rendering, a YAML header first when it has one
     * @param markers     the start and end marker this file is kept between
     * @param legacyBlock recognises and strips a pre-marker block written under the generated header
     */
    MarkerBlockText(String content, String[] markers, LegacyBlock legacyBlock) {
        this.markerStart = markers[0];
        this.markerEnd = markers[1];
        this.legacyBlock = legacyBlock;
        // Front-matter: markers MUST come after the YAML header
        int renderedClose = FrontMatter.end(content);
        this.frontMatter = renderedClose == -1 ? "" : content.substring(0, renderedClose).trim();
        String body = renderedClose == -1 ? content : content.substring(renderedClose).trim();
        this.wrappedBody = markerStart + "\n" + MarkerLines.neutraliseMarkers(body.trim(), markers) + "\n" + markerEnd;
    }

    /**
     * The ordinary case: {@code existing} with the block between {@code start} and {@code end}
     * replaced, the text around it where it was. Only the end is normalised: leading whitespace at
     * the top of the file is the developer's, and trimming it took a first line's indentation (#1163).
     */
    String replacing(String existing, int start, int end) {
        String before = handTextBefore(existing, start);
        String after = withoutLeadingBlankLines(existing.substring(end));
        StringBuilder sb = new StringBuilder();
        if (!before.isEmpty()) sb.append(before).append("\n\n");
        sb.append(wrappedBody);
        if (!after.isEmpty()) sb.append("\n\n").append(after);
        return sb.toString().stripTrailing() + "\n";
    }

    /**
     * Whether the text after the start marker at {@code start} opens with the generated header, so is
     * a generated block that lost its end rather than the developer's text after a stray start line
     * (#865).
     */
    boolean generatedAfter(String existing, int start) {
        return legacyBlock.hasHeaderLine(existing.substring(start + markerStart.length()));
    }

    /** A block that lost its end: the text above it kept, everything after its start replaced. */
    String repairing(String existing, int start) {
        return afterBlankLine(handTextBefore(existing, start), wrappedBody + "\n");
    }

    /**
     * A legacy file (no markers, but the generated header) upgraded to markers, the hand-authored
     * text around the legacy block kept. Stripped as {@link #replacing} strips the text above its
     * block, so the next build, which finds the block, has nothing left to change (#1162).
     */
    String upgrading(String existing) {
        String human = legacyBlock.strip(existing);
        String before = human.isEmpty() ? frontMatter : withRenderedFrontMatter(human, frontMatter);
        return afterBlankLine(before.stripTrailing(), wrappedBody + "\n");
    }

    /** No block and nothing of ours in the file: the block goes at the end, or is the file. */
    String appending(String existing) {
        return existing.isEmpty()
            ? (frontMatter.isEmpty() ? "" : frontMatter + "\n\n") + wrappedBody + "\n"
            : withRenderedFrontMatter(existing.stripTrailing(), frontMatter) + "\n\n" + wrappedBody + "\n";
    }

    /** The hand-written text above the block, under the rendered front matter when there is one. */
    private String handTextBefore(String existing, int start) {
        return withRenderedFrontMatter(legacyBlock.strip(existing.substring(0, start).stripTrailing()), frontMatter);
    }

    /**
     * Puts the front matter this round rendered where the file's current one is.
     *
     * <p>A YAML header VibeTags renders — the {@code globs:} / {@code paths:} / {@code applyTo:}
     * list of a granular rule file, the {@code name}/{@code description} of the Claude skill — is
     * generated content that the format forces to sit <em>outside</em> the markers, at the top of
     * the file. It changes when its inputs change: a role in {@code .vibetags-roles} gains a glob,
     * an FQN-only role gains a member, a mirror adds a target glob. Keeping the on-disk header
     * across an update therefore froze the rule's scope at the first write while the fingerprint,
     * the sidecar and check mode all believed the file had been refreshed. So when the rendered
     * content carries a header and the file's leading block is one, the rendered header replaces
     * it; anything else before the marker is hand-authored and stays.
     *
     * <p>When the renderer emits no header ({@code frontMatter} is empty), a header the file
     * carries is a hand-written one — CLAUDE.md, a Junie rules file — and is preserved
     * untouched, as before. When the renderer emits one and the file has none — a role file
     * somebody wrote by hand before the build, or a file an earlier round left headerless — the
     * rendered header is put in front of what is there.
     *
     * @param before      the file's content ahead of the start marker (or the whole file when
     *                    there is none), legacy block already stripped
     * @param frontMatter the rendered header, {@code ""} when the content has none
     */
    static String withRenderedFrontMatter(String before, String frontMatter) {
        if (frontMatter.isEmpty()) {
            return before;
        }
        int close = FrontMatter.end(before);
        if (close == -1) {
            // No header to replace, so the rendered one opens the file. It has to: the glob list
            // in it is what the editor reads to decide when the rule loads at all, and appending
            // the block beneath a hand-written file without it left a rule nothing ever applied.
            // A leading block this parser does not read as YAML stays where it is, below ours;
            // the next round then finds the rendered header first and replaces only that.
            return before.isEmpty() ? frontMatter : frontMatter + "\n\n" + before;
        }
        String rest = before.substring(close).stripLeading();
        return rest.isEmpty() ? frontMatter : frontMatter + "\n\n" + rest;
    }

    /**
     * {@code content} with its generated block taken out, or null when it holds no complete block. A
     * Markdown start marker decides the style: once one is found, a hash-marked block is not looked
     * for, even when the Markdown block has no end.
     *
     * <p>Blank lines at either end and trailing whitespace go; the first line's indentation stays. A
     * {@code trim()} here took it, which turns an indented Markdown code block above the removed
     * block into a paragraph (#1276), as the write path once did below one (#1163).
     */
    static @Nullable String withoutGeneratedBlock(String content) {
        int mdStart = MarkerLines.indexOfBlockStart(content, GuardrailFileWriter.MARKER_START_MD);
        String remaining = mdStart >= 0
            ? withoutBlockAt(content, mdStart, GuardrailFileWriter.MARKER_START_MD, GuardrailFileWriter.MARKER_END_MD)
            : withoutBlockAt(content, MarkerLines.indexOfBlockStart(content, GuardrailFileWriter.MARKER_START_HASH),
                GuardrailFileWriter.MARKER_START_HASH, GuardrailFileWriter.MARKER_END_HASH);
        return remaining == null ? null : withoutLeadingBlankLines(remaining).stripTrailing();
    }

    /**
     * The text around the block that starts at {@code start}, joined by one blank line; null when
     * there is no start, or no end marker after it, in which case everything after the start may be
     * the developer's and nothing is removed.
     */
    static @Nullable String withoutBlockAt(String content, int start, String startMarker, String endMarker) {
        if (start < 0) {
            return null;
        }
        int end = MarkerLines.indexOfMarkerLine(content, endMarker, start + startMarker.length());
        if (end == -1) {
            return null;
        }
        String before = content.substring(0, start).stripTrailing();
        String after = withoutLeadingBlankLines(content.substring(end + endMarker.length()));
        return afterBlankLine(before, after);
    }

    /**
     * Whether nothing of the developer's is left: no text, or only a front-matter header. Only a
     * header fenced by lines of its own counts: a substring search for the next "---" read one inside
     * the developer's prose as the closing fence, and deleted a file whose only content was their
     * note (#875).
     */
    static boolean isEmptyOrBoilerplate(String content) {
        int headerEnd = FrontMatter.end(content);
        return content.isEmpty() || (headerEnd != -1 && content.substring(headerEnd).isBlank());
    }

    /**
     * {@code text} from its first line that holds anything but whitespace, that line's indentation
     * included, or {@code ""} when it is all whitespace. {@code stripLeading()} took the indentation
     * of the first hand-written line below a block too, and four spaces make a Markdown code block
     * (#1163). The rest of the end marker's own line counts as a blank line.
     */
    static String withoutLeadingBlankLines(String text) {
        int lineStart = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                lineStart = i + 1;
            } else if (!Character.isWhitespace(c)) {
                return text.substring(lineStart);
            }
        }
        return "";
    }

    /** {@code rest} after {@code before} with one blank line between them; just {@code rest} when {@code before} is empty. */
    static String afterBlankLine(String before, String rest) {
        return (before.isEmpty() ? "" : before + "\n\n") + rest;
    }
}

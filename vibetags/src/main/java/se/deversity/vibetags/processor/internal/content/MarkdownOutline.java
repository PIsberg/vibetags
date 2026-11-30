package se.deversity.vibetags.processor.internal.content;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A rendered Markdown body as {@link MarkdownSectionMerge} folds it: a lead (the {@code #} header
 * lines and anything before the first section heading) and sections keyed by their heading path,
 * each a list of paragraphs and bullets, a bullet being its line plus every indented line under
 * it. {@link #parse} reads a body into that shape and {@link #render} writes it back; a body a
 * renderer wrote survives the round trip byte for byte ({@code MarkdownSectionMergeRoundTripTest}).
 * Which sections and items the merged document holds, and where, is the merge's.
 */
final class MarkdownOutline {

    private static final Pattern SECTION_HEADING = Pattern.compile("#{2,6} \\S.*");
    private static final Pattern ANY_HEADING = Pattern.compile("#{1,6} \\S.*");
    private static final Pattern BULLET = Pattern.compile("(?:[-*+]|\\d+\\.) .*");

    /** The deepest Markdown heading level. */
    private static final int MAX_LEVEL = 6;

    private MarkdownOutline() {
    }

    /**
     * {@code body} as its lead and its sections, in order, or {@code null} on a line no renderer
     * writes: a line flush with the margin directly under a bullet, which is neither the bullet's
     * nor a paragraph of its own. Only {@code ##} to {@code ######} open the first section; once
     * sections have started, a {@code #} heading opens one too.
     */
    static @Nullable List<Container> parse(String body) {
        List<Container> containers = new ArrayList<>();
        Container current = new Container(null, null);
        containers.add(current);
        // The heading open at each level, so a section is known by its parents too (#1190).
        String[] path = new String[MAX_LEVEL + 1];
        boolean inSections = false;
        Item open = null;
        int blanks = 0;
        for (String line : body.split("\n", -1)) {
            if (line.isBlank()) {
                blanks++;
                open = null;
                continue;
            }
            if (isHeading(line, inSections)) {
                current.trailingBlanks = blanks;
                current = new Container(line, pathTo(path, line));
                containers.add(current);
                inSections = true;
                open = null;
                blanks = 0;
                continue;
            }
            if (appendToOpenBullet(open, line)) {
                continue;
            }
            if (BULLET.matcher(line).matches()) {
                open = new Item(true, line, blanks);
                current.items.add(open);
                blanks = 0;
                continue;
            }
            if (open != null && open.bullet) {
                return null;
            }
            open = appendOrStartParagraph(current, open, line, blanks);
            blanks = 0;
        }
        current.trailingBlanks = blanks;
        return containers;
    }

    private static boolean isHeading(String line, boolean inSections) {
        return (inSections ? ANY_HEADING : SECTION_HEADING).matcher(line).matches();
    }

    private static boolean appendToOpenBullet(@Nullable Item open, String line) {
        if (open != null && open.bullet && Character.isWhitespace(line.charAt(0))) {
            open.append(line);
            return true;
        }
        return false;
    }

    private static Item appendOrStartParagraph(Container current, @Nullable Item open, String line, int blanks) {
        if (open != null) {
            open.append(line);
            return open;
        }
        Item paragraph = new Item(false, line, blanks);
        current.items.add(paragraph);
        return paragraph;
    }

    /**
     * Records {@code heading} at its level in {@code path}, closes every deeper level, and returns
     * the headings now open, outermost first: the section's key.
     */
    private static String pathTo(@Nullable String[] path, String heading) {
        int level = 0;
        while (level < heading.length() && heading.charAt(level) == '#') {
            level++;
        }
        path[level] = heading;
        StringBuilder key = new StringBuilder();
        for (int l = 1; l <= MAX_LEVEL; l++) {
            if (l > level) {
                path[l] = null;
            } else if (path[l] != null) {
                key.append(path[l]).append('\n');
            }
        }
        return key.toString();
    }

    /**
     * {@code containers} written out, then {@code tail} at the very end, each item after its own
     * blank lines (a tail item after at least one). Sections are kept apart by at least one blank
     * line whatever they were read with; the trailing newlines are dropped.
     */
    static String render(List<Container> containers, List<Item> tail) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < containers.size(); i++) {
            Container c = containers.get(i);
            if (c.heading != null) {
                sb.append(c.heading).append('\n');
            }
            for (Item item : c.items) {
                sb.append("\n".repeat(item.blanksBefore)).append(item.text()).append('\n');
            }
            boolean emptyLead = c.heading == null && c.items.isEmpty();
            if (i < containers.size() - 1 && !emptyLead) {
                sb.append("\n".repeat(Math.max(1, c.trailingBlanks)));
            }
        }
        for (Item item : tail) {
            sb.append("\n".repeat(Math.max(1, item.blanksBefore))).append(item.text()).append('\n');
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == '\n') {
            end--;
        }
        return sb.substring(0, end);
    }

    /**
     * The lead ({@code heading == null}) or one section, with the blank lines that follow it. A
     * section is matched across bodies by {@code key}, its heading under the headings that enclose
     * it, so one heading under two parents is two sections (#1190).
     */
    static final class Container {
        final @Nullable String heading;
        final @Nullable String key;
        final List<Item> items = new ArrayList<>();
        int trailingBlanks;

        Container(@Nullable String heading, @Nullable String key) {
            this.heading = heading;
            this.key = key;
        }
    }

    /** A paragraph or a bullet with its nested lines, and the blank lines before it. */
    static final class Item {
        final boolean bullet;
        private final StringBuilder lines;
        final int blanksBefore;

        Item(boolean bullet, String text, int blanksBefore) {
            this.bullet = bullet;
            this.lines = new StringBuilder(text);
            this.blanksBefore = blanksBefore;
        }

        void append(String line) {
            lines.append('\n').append(line);
        }

        String text() {
            return lines.toString();
        }
    }
}

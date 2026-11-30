package se.deversity.vibetags.processor.internal.content;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MarkdownOutline} read directly: the lead and sections a body parses into, the keys that
 * match a section across bodies, and the render of an outline it did not read.
 */
class MarkdownOutlineTest {

    @Test
    void theLeadRunsToTheFirstSectionHeading() {
        List<MarkdownOutline.Container> outline = parse("# Title\n# Second header line\nProse.\n\n## First\n- a");

        assertEquals(2, outline.size());
        assertNull(outline.get(0).heading, "the lead has no heading");
        assertEquals(List.of("# Title\n# Second header line\nProse."), texts(outline.get(0)),
            "the lead's lines with no blank between them are one paragraph");
        assertEquals("## First", outline.get(1).heading);
    }

    @Test
    void aSectionIsKeyedByEveryHeadingThatEnclosesIt() {
        List<MarkdownOutline.Container> outline = parse("## A\n### Shared\n- x\n## B\n### Shared\n- y\n#### Deep\n- z");

        assertEquals("## A\n", outline.get(1).key);
        assertEquals("## A\n### Shared\n", outline.get(2).key);
        assertEquals("## B\n### Shared\n", outline.get(4).key, "one heading under two parents is two sections (#1190)");
        assertEquals("## B\n### Shared\n#### Deep\n", outline.get(5).key);
    }

    @Test
    void aShallowerHeadingClosesTheDeeperOnes() {
        List<MarkdownOutline.Container> outline = parse("## A\n#### Deep\n- x\n### Mid\n- y");

        assertEquals("## A\n### Mid\n", outline.get(3).key, "the closed level-four heading is not in the key");
        List<MarkdownOutline.Container> deeper = parse("## A\n#### Deep\n- x\n### Mid\n##### Five\n- z");
        assertEquals("## A\n### Mid\n##### Five\n", deeper.get(4).key,
            "nor in the key of a heading opened below it later");
    }

    @Test
    void bulletsKeepTheirIndentedLinesAndParagraphsTheirContinuations() {
        List<MarkdownOutline.Container> outline = parse("## S\nIntro one\nintro two\n\n- a\n  nested\n1. b\n\nClosing.");
        MarkdownOutline.Container s = outline.get(1);

        assertEquals(List.of("Intro one\nintro two", "- a\n  nested", "1. b", "Closing."), texts(s));
        assertEquals(List.of(false, true, true, false), s.items.stream().map(i -> i.bullet).toList());
        assertEquals(List.of(0, 1, 0, 1), s.items.stream().map(i -> i.blanksBefore).toList());
    }

    @Test
    void blankLinesAfterASectionAreKeptWithIt() {
        List<MarkdownOutline.Container> outline = parse("# H\n\n\n## One\n- a\n\n\n\n## Two\n- b\n\n");

        assertEquals(2, outline.get(0).trailingBlanks);
        assertEquals(3, outline.get(1).trailingBlanks);
        assertEquals(2, outline.get(2).trailingBlanks, "the body's own trailing blank lines");
    }

    @Test
    void aLineFlushUnderABulletIsNotRead() {
        assertNull(MarkdownOutline.parse("## S\n- a\nflush"));
        assertNotNull(MarkdownOutline.parse("## S\n- a\n\nflush"), "after a blank line it is a paragraph");
        assertNotNull(MarkdownOutline.parse("## S\nIntro\nflush"), "under a paragraph it continues it");
    }

    @Test
    void aSingleHashHeadingOpensASectionOnlyOnceSectionsHaveStarted() {
        List<MarkdownOutline.Container> before = parse("# Lead\n- a");
        List<MarkdownOutline.Container> after = parse("## S\n- a\n# Late\n- b");

        assertEquals(1, before.size(), "a level-one line before any section is lead");
        assertEquals(3, after.size());
        assertEquals("# Late\n", after.get(2).key);
    }

    @Test
    void renderWritesEveryItemAfterItsBlankLinesAndTheTailLast() {
        List<MarkdownOutline.Container> outline = parse("# H\n\n## S\n- a\n\n- b");
        List<MarkdownOutline.Item> tail = List.of(new MarkdownOutline.Item(false, "Pointer.", 0),
            new MarkdownOutline.Item(false, "# Comment", 3));

        assertEquals("# H\n\n## S\n- a\n\n- b\n\nPointer.\n\n\n\n# Comment", MarkdownOutline.render(outline, tail),
            "a tail item gets at least one blank line, more when it had them");
    }

    @Test
    void anEmptyLeadAddsNoBlankLine() {
        assertEquals("## S\n- a", MarkdownOutline.render(parse("## S\n- a"), List.of()));
    }

    @Test
    void parseThenRenderIsTheIdentityOnRendererShapes() {
        for (String body : List.of("# H\n\nIntro.\n\n## A\n- a\n  - nested\n\n### B\nIntro.\n\n1. one\n2. two\n\nClosing.",
                "# Only a lead", "## Only\n- a\n\n\n- b")) {
            assertEquals(body, MarkdownOutline.render(parse(body), List.of()), body);
        }
    }

    private static List<MarkdownOutline.Container> parse(String body) {
        List<MarkdownOutline.Container> outline = MarkdownOutline.parse(body);
        assertNotNull(outline, body);
        assertFalse(outline.isEmpty());
        assertTrue(outline.get(0).key == null, "the lead comes first and has no key");
        return outline;
    }

    private static List<String> texts(MarkdownOutline.Container container) {
        return container.items.stream().map(MarkdownOutline.Item::text).toList();
    }
}

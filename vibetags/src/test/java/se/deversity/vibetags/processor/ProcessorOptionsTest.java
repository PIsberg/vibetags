package se.deversity.vibetags.processor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import javax.annotation.processing.Messager;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.tools.Diagnostic;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How {@code -A} option values are read. Every case pins the value and the exact warning, because
 * the warning is what a consumer sees when a CI gate is misconfigured: {@code -Avibetags.check=yes}
 * used to generate instead of checking and stay green forever.
 */
@DisplayName("Processor option values")
class ProcessorOptionsTest {

    private final Recorder messager = new Recorder();

    @Nested
    @DisplayName("a boolean option")
    class BooleanOption {

        private boolean read(Map<String, String> options, boolean defaultValue) {
            return AIGuardrailProcessor.booleanOption(options, "vibetags.check", defaultValue, messager);
        }

        @Test
        void anAbsentOptionIsTheDefault() {
            assertFalse(read(Map.of(), false));
            assertTrue(read(Map.of(), true));
            assertEquals(List.of(), messager.all);
        }

        @Test
        void aBareOptionIsTrueWhateverTheDefault() {
            Map<String, String> bare = new HashMap<>();
            bare.put("vibetags.check", null);
            assertTrue(read(bare, false));
            assertTrue(read(Map.of("vibetags.check", ""), false));
            assertTrue(read(Map.of("vibetags.check", "  "), false));
            assertEquals(List.of(), messager.all);
        }

        @Test
        void trueAndFalseAreReadInAnyCaseAndSpacing() {
            assertTrue(read(Map.of("vibetags.check", "TRUE"), false));
            assertTrue(read(Map.of("vibetags.check", " True "), false));
            assertFalse(read(Map.of("vibetags.check", "false"), true));
            assertFalse(read(Map.of("vibetags.check", "FaLsE"), true));
            assertEquals(List.of(), messager.all);
        }

        @Test
        void anythingElseWarnsWithTheRawValueAndKeepsTheDefault() {
            assertFalse(read(Map.of("vibetags.check", "yes"), false));
            assertTrue(read(Map.of("vibetags.check", " 0 "), true));
            assertEquals(List.of(
                "WARNING VibeTags: -Avibetags.check=yes is not true or false; using the default (false).",
                "WARNING VibeTags: -Avibetags.check= 0  is not true or false; using the default (true)."),
                messager.all);
        }
    }

    @Nested
    @DisplayName("a path option")
    class PathOption {

        private Path read(Map<String, String> options) {
            return AIGuardrailProcessor.pathOption(options, "vibetags.root", messager);
        }

        @Test
        void anAbsentOrBlankOptionIsNoPathAndNoWarning() {
            assertNull(read(Map.of()));
            assertNull(read(Map.of("vibetags.root", "")));
            assertNull(read(Map.of("vibetags.root", " \t ")));
            assertEquals(List.of(), messager.all);
        }

        @Test
        void aUsablePathIsStripped() {
            assertEquals(Path.of("a", "b"), read(Map.of("vibetags.root", "  a/b\t")));
            assertEquals(List.of(), messager.all);
        }

        @Test
        void anUnusablePathWarnsOnceWithoutAnyControlCharacter() {
            assertNull(read(Map.of("vibetags.root", "bad" + (char) 0 + "root")));
            assertEquals(1, messager.all.size(), messager.all.toString());
            String warning = messager.all.get(0);
            assertTrue(warning.startsWith("WARNING VibeTags: -Avibetags.root is not a valid path on this filesystem ("),
                warning);
            assertTrue(warning.endsWith("); option ignored."), warning);
            assertTrue(warning.chars().allMatch(c -> c >= 0x20), warning);
        }
    }

    /** Remembers every message as "KIND text". */
    static final class Recorder implements Messager {
        final List<String> all = new ArrayList<>();

        @Override
        public void printMessage(Diagnostic.Kind kind, CharSequence msg) {
            all.add(kind + " " + msg);
        }

        @Override
        public void printMessage(Diagnostic.Kind kind, CharSequence msg, Element e) {
            printMessage(kind, msg);
        }

        @Override
        public void printMessage(Diagnostic.Kind kind, CharSequence msg, Element e, AnnotationMirror a) {
            printMessage(kind, msg);
        }

        @Override
        public void printMessage(Diagnostic.Kind kind, CharSequence msg, Element e, AnnotationMirror a,
                                 AnnotationValue v) {
            printMessage(kind, msg);
        }
    }
}

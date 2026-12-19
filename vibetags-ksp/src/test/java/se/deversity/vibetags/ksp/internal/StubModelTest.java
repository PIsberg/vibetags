package se.deversity.vibetags.ksp.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Pins the whole stub model of {@code stub-model/src}, one Kotlin declaration per placement or type
 * rule, against a recording ({@link StubModelDump}). {@link StubParityTest} checks the paths against
 * a real kapt build; this checks everything a path does not show, modifiers, lines, overrides and
 * the members without an annotation, against what the builder made before.
 *
 * <p>So a recorded line is not proof that kapt does the same. After an intended change, run with
 * {@code -Dstub.model.record=<directory>} and review the difference before copying the files back.
 */
class StubModelTest {

    @ParameterizedTest
    @CsvSource({"defaults, true, true", "first-only-no-default-impls, false, false"})
    void theModelIsTheRecordedOne(String name, boolean defaultImpls, boolean paramProperty, @TempDir Path root)
            throws IOException {
        Path sources = KspHarness.copySources("stub-model/src", root.resolve("src"));

        String model = StubModelDump.of(sources, root, defaultImpls, paramProperty);

        String record = System.getProperty("stub.model.record");
        if (record != null) {
            Files.writeString(Path.of(record, name + ".txt"), model);
        }
        assertEquals(recorded(name), model);
    }

    /**
     * Every parameter type is the one the compiler writes into the class file (#1330), which is what
     * kapt's stubs follow: those of kapt 2.4.10 gave the same list when this was recorded. Recorded with
     * {@code javap -p} from kotlinc 2.5.0 for the classes that declare
     * a type rule; a function that names a missing type is left out, kotlinc rejects it.
     */
    @Test
    void theParameterTypesAreTheOnesKotlincWrites(@TempDir Path root) throws IOException {
        Path sources = KspHarness.copySources("stub-model/src", root.resolve("src"));
        List<String> kotlinc = recorded("kotlinc-signatures").lines().toList();
        Set<String> classes = kotlinc.stream().map(StubModelTest::declaringClass).collect(Collectors.toSet());

        List<String> model = StubModelDump.signatures(sources, root).stream()
            .filter(method -> classes.contains(declaringClass(method)) && !method.contains("NonExistentClass"))
            .toList();

        assertEquals(String.join("\n", kotlinc), String.join("\n", model));
    }

    private static String declaringClass(String method) {
        return method.substring(0, method.lastIndexOf('.', method.indexOf('(')));
    }

    private static String recorded(String name) throws IOException {
        try (InputStream in = StubModelTest.class.getResourceAsStream("/stub-model/" + name + ".txt")) {
            assertNotNull(in, "missing recording: " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }
}

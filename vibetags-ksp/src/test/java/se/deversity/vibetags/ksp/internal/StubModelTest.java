package se.deversity.vibetags.ksp.internal;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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

    private static String recorded(String name) throws IOException {
        try (InputStream in = StubModelTest.class.getResourceAsStream("/stub-model/" + name + ".txt")) {
            assertNotNull(in, "missing recording: " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }
}

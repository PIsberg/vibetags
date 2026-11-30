package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import se.deversity.vibetags.processor.model.GuardrailModel;

import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.tools.Diagnostic;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link TransitiveGuardrails} without a compiler: which half the opt-in files switch on, and that
 * publishing is advisory, so a failure while publishing is a warning and never takes the library's
 * build down. The end-to-end suites cover the rest through javac; this is the failure they cannot
 * provoke, a Filer refusing the write.
 */
class TransitiveGuardrailsTest {

    @TempDir
    Path root;

    private final List<String> messages = new ArrayList<>();

    @Test
    void nothingIsOnBeforeInit() {
        assertFalse(TransitiveGuardrails.none().inherits());
        assertFalse(TransitiveGuardrails.none().publishes());
    }

    @Test
    void eachOptInFileSwitchesOnItsOwnHalf() throws IOException {
        assertFalse(configure().inherits());
        assertFalse(configure().publishes());

        Files.createFile(root.resolve(".vibetags-transitive"));
        assertTrue(configure().inherits());
        assertFalse(configure().publishes());

        Files.writeString(root.resolve(".vibetags-manifest"), "com.acme:api:1.0\n", StandardCharsets.UTF_8);
        assertTrue(configure().publishes());
    }

    @Test
    void withoutTheManifestOptInTheModelIsNotEvenAskedFor() {
        AtomicInteger asked = new AtomicInteger();

        configure().publish(() -> {
            asked.incrementAndGet();
            throw new IllegalStateException("must not be reached");
        }, "1.0", env(), null);

        assertEquals(0, asked.get());
        assertEquals(List.of(), messages);
    }

    @Test
    void aFailureWhilePublishingIsAWarningAndNotAFailure() throws IOException {
        Files.writeString(root.resolve(".vibetags-manifest"), "com.acme:api:1.0\n", StandardCharsets.UTF_8);
        Supplier<GuardrailModel> refusing = () -> {
            throw new IllegalStateException("the class output refused the write");
        };

        configure().publish(refusing, "1.0", env(), null);

        assertEquals(List.of("WARNING VibeTags: could not publish dependency manifests (build not affected): "
            + "java.lang.IllegalStateException: the class output refused the write"), messages);
    }

    private TransitiveGuardrails configure() {
        return TransitiveGuardrails.configure(Map.of(), root, messager(), null);
    }

    private Messager messager() {
        return (Messager) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Messager.class},
            (proxy, method, args) -> {
                if ("printMessage".equals(method.getName())) {
                    messages.add(args[0] + " " + args[1]);
                }
                return null;
            });
    }

    private ProcessingEnvironment env() {
        Messager messager = messager();
        return (ProcessingEnvironment) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {ProcessingEnvironment.class},
            (proxy, method, args) -> "getMessager".equals(method.getName()) ? messager : null);
    }
}

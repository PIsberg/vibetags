package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.processing.Resolver;
import com.google.devtools.ksp.processing.SymbolProcessor;
import com.google.devtools.ksp.processing.SymbolProcessorProvider;
import com.google.devtools.ksp.symbol.KSAnnotated;
import com.google.devtools.ksp.symbol.KSFile;
import se.deversity.vibetags.processor.model.SourceLocation;

import javax.lang.model.element.ElementKind;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The whole stub model of a Kotlin source directory as text: every element {@link StubBuilder} makes,
 * with its modifiers, types, annotations, source lines and what it overrides. {@link StubModelTest}
 * compares it with a recording, so a change to any of them shows as a line.
 */
final class StubModelDump {

    private final StubModel model;
    private final StringBuilder out = new StringBuilder();

    private StubModelDump(StubModel model) {
        this.model = model;
    }

    /** Runs KSP over {@code sources} and renders the model; {@code root} takes KSP's own output. */
    static String of(Path sources, Path root, boolean defaultImpls, boolean paramProperty) {
        return run(sources, root, defaultImpls, paramProperty, StubModelDump::render);
    }

    /** Every method of the model, sorted, as {@code pkg.Type.name(type,type)}. */
    static List<String> signatures(Path sources, Path root) {
        return run(sources, root, true, true, dump -> dump.model.all().stream()
            .filter(element -> element.getKind() == ElementKind.METHOD)
            .map(method -> method.getEnclosingElement() + "." + method).sorted()
            .collect(Collectors.joining("\n"))).lines().toList();
    }

    private static String run(Path sources, Path root, boolean defaultImpls, boolean paramProperty,
                              Function<StubModelDump, String> read) {
        List<String> dumps = new ArrayList<>();
        SymbolProcessorProvider provider = env -> new SymbolProcessor() {
            @Override
            public List<KSAnnotated> process(Resolver resolver) {
                List<KSFile> files = new ArrayList<>(KspGuardrailProcessor.list(resolver.getAllFiles().iterator()));
                files.sort(Comparator.comparing(KSFile::getFilePath));
                AnnotationReader reader = new AnnotationReader(StubModelDump.class.getClassLoader());
                dumps.add(read.apply(
                    new StubModelDump(new StubBuilder(resolver, reader, defaultImpls, paramProperty).build(files))));
                return List.of();
            }

            @Override
            public void finish() { }

            @Override
            public void onError() { }
        };
        KspHarness.Result result = new KspHarness(sources, root).run(provider);
        if (dumps.size() != 1) {
            throw new AssertionError("KSP ran " + dumps.size() + " rounds: " + result);
        }
        return dumps.get(0);
    }

    private String render() {
        for (KTypeElement root : model.roots()) {
            render(root, "");
        }
        out.append("dropped:\n");
        for (String dropped : model.dropped()) {
            out.append("  ").append(dropped).append('\n');
        }
        return out.toString();
    }

    private void render(KElement element, String indent) {
        out.append(indent).append(element.getKind()).append(' ');
        element.getModifiers().forEach(modifier -> out.append(modifier).append(' '));
        String below = indent + "    ";
        if (element instanceof KTypeElement type) {
            out.append(type.asType()).append(type.getNestingKind().isNested() ? " nested" : "");
            out.append(" extends ").append(type.getSuperclass()).append(" implements ").append(type.getInterfaces());
            lines(element);
            List<String> supertypes = model.all().stream().filter(KTypeElement.class::isInstance)
                .map(Object::toString).filter(name -> !name.equals(type.toString())).filter(type::isSubtypeOf).toList();
            out.append(supertypes.isEmpty() ? "" : indent + "  is also " + supertypes + "\n");
        } else if (element instanceof KExecutableElement method) {
            out.append(method.getTypeParameters().isEmpty() ? "" : method.getTypeParameters() + " ")
                .append(method.getSimpleName()).append(" returns ").append(method.getReturnType())
                .append(method.isVarArgs() ? " varargs" : "").append(method.isDefault() ? " default" : "");
            lines(element);
            List<String> overridden = model.all().stream().filter(KExecutableElement.class::isInstance)
                .map(KExecutableElement.class::cast).filter(method::overrides)
                .map(other -> other.getEnclosingElement() + "." + other).toList();
            out.append(overridden.isEmpty() ? "" : indent + "  overrides " + overridden + "\n");
        } else {
            out.append(element.getSimpleName()).append(" of ").append(element.asType());
            lines(element);
        }
        for (AnnotationData annotation : element.annotations()) {
            out.append(indent).append("  @").append(annotation.type().substring(annotation.type().lastIndexOf('.') + 1))
                .append(values(annotation.values())).append('\n');
        }
        for (KElement child : element.enclosedElements()) {
            render(child, below);
        }
    }

    private void lines(KElement element) {
        SourceLocation at = element.location();
        if (at != null) {
            out.append(" at ").append(Path.of(at.file()).getFileName()).append(':').append(at.startLine())
                .append('-').append(at.endLine());
        }
        out.append('\n');
    }

    private static String values(Map<String, Object> values) {
        return new TreeMap<>(values).entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
            .collect(Collectors.joining(", ", "(", ")"));
    }
}

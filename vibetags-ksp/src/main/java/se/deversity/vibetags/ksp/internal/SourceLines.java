package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.FileLocation;
import com.google.devtools.ksp.symbol.KSNode;
import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.model.SourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Where Kotlin declarations are written, reading each source file once. */
final class SourceLines {

    private final Map<String, Optional<KotlinExtent>> extents = new HashMap<>();

    /**
     * Where {@code node} is written: the file KSP reports, from the first annotation line above its
     * declaration to where the declaration ends ({@link KotlinExtent}), or {@code null} for a
     * declaration with no file (a library symbol).
     *
     * @param listItem whether the declaration is a constructor property or an enum entry
     */
    @Nullable SourceLocation locate(KSNode node, boolean listItem) {
        if (!(node.getLocation() instanceof FileLocation at)) {
            return null;
        }
        int line = at.getLineNumber();
        Optional<KotlinExtent> extent = extents.computeIfAbsent(at.getFilePath(), SourceLines::readExtent);
        if (extent.isEmpty()) {
            return new SourceLocation(at.getFilePath(), line, line);
        }
        return new SourceLocation(at.getFilePath(), extent.get().start(line),
            Math.max(line, extent.get().end(line, listItem)));
    }

    private static Optional<KotlinExtent> readExtent(String file) {
        try {
            return Optional.of(new KotlinExtent(Files.readString(Path.of(file))));
        } catch (IOException | RuntimeException unreadable) {
            return Optional.empty(); // a start line with no end is still a position
        }
    }
}

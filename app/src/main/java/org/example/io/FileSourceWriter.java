package org.example.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes the already serialized payload into a text file. */
public final class FileSourceWriter implements SourceWriter {
    private final Path path;

    public FileSourceWriter(Path path) {
        this.path = path;
    }

    @Override
    public void write(String payload) {
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, payload, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not write file " + path, e);
        }
    }
}

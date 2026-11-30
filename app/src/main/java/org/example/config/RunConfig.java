package org.example.config;

import java.net.URI;
import java.nio.file.Path;
import org.example.format.OutputFormat;

/**
 * Configuration of one pipeline run.
 *
 * <p>The whole object is placed into the DI scope before a service is requested.
 * Factories read it from the scope instead of receiving concrete implementations
 * from the outside.</p>
 */
public record RunConfig(
        SourceKind source,
        URI httpUri,
        int randomCount,
        long randomSeed,
        WriterKind writer,
        Path outputPath,
        OutputFormat format) {

    public RunConfig {
        if (source == null || writer == null || format == null) {
            throw new IllegalArgumentException("source, writer and format must be set");
        }
        if (source == SourceKind.HTTP && httpUri == null) {
            throw new IllegalArgumentException("httpUri is required for the HTTP source");
        }
        if (writer == WriterKind.FILE && outputPath == null) {
            throw new IllegalArgumentException("outputPath is required for the FILE writer");
        }
    }

    public static RunConfig randomToConsole(int count, long seed, OutputFormat format) {
        return new RunConfig(SourceKind.RANDOM, null, count, seed, WriterKind.CONSOLE, null, format);
    }

    public static RunConfig randomToFile(int count, long seed, Path path, OutputFormat format) {
        return new RunConfig(SourceKind.RANDOM, null, count, seed, WriterKind.FILE, path, format);
    }

    public static RunConfig httpToFile(URI uri, Path path, OutputFormat format) {
        return new RunConfig(SourceKind.HTTP, uri, 0, 0L, WriterKind.FILE, path, format);
    }
}

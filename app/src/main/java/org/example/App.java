package org.example;

import com.google.inject.Guice;
import com.google.inject.Injector;
import java.net.URI;
import java.nio.file.Path;
import java.util.Locale;
import org.example.config.RunConfig;
import org.example.config.SourceKind;
import org.example.config.WriterKind;
import org.example.di.PipelineModule;
import org.example.di.RunScope;
import org.example.format.OutputFormat;
import org.example.service.PipelineService;

/** Command line entry point. */
public final class App {

    public static void main(String[] args) {
        RunConfig config = parseArgs(args);
        RunScope scope = new RunScope();
        Injector injector = Guice.createInjector(new PipelineModule(scope));

        System.out.println("Pipeline: " + describe(config));
        try (RunScope.Session session = scope.enter(config)) {
            // The whole service is created by the DI container inside the scope.
            injector.getInstance(PipelineService.class).execute();
        }
    }

    /**
     * Usage:
     * <ul>
     *   <li>no arguments — 5 generated records, console, pretty JSON;</li>
     *   <li>{@code random <count> <file|console> [path] [json|text]};</li>
     *   <li>{@code http <url> <file|console> [path] [json|text]}.</li>
     * </ul>
     */
    private static RunConfig parseArgs(String[] args) {
        if (args.length == 0) {
            return RunConfig.randomToConsole(5, 42L, new OutputFormat.Json(true));
        }
        if (args.length < 3) {
            throw new IllegalArgumentException(
                    "Usage: random <count>|http <url>  <file|console> [path] [json|text]");
        }

        SourceKind source = SourceKind.valueOf(args[0].toUpperCase(Locale.ROOT));
        String sourceArgument = args[1];
        WriterKind writer = WriterKind.valueOf(args[2].toUpperCase(Locale.ROOT));
        if (writer == WriterKind.FILE && args.length < 4) {
            throw new IllegalArgumentException("FILE writer needs an output path");
        }
        Path path = writer == WriterKind.FILE ? Path.of(args[3]) : null;
        int formatIndex = writer == WriterKind.FILE ? 4 : 3;
        OutputFormat format = formatIndex < args.length && args[formatIndex].equalsIgnoreCase("text")
                ? new OutputFormat.PlainText(";", true)
                : new OutputFormat.Json(true);

        return switch (source) {
            case RANDOM -> writer == WriterKind.FILE
                    ? RunConfig.randomToFile(Integer.parseInt(sourceArgument), 42L, path, format)
                    : RunConfig.randomToConsole(Integer.parseInt(sourceArgument), 42L, format);
            case HTTP -> writer == WriterKind.FILE
                    ? RunConfig.httpToFile(URI.create(sourceArgument), path, format)
                    : new RunConfig(SourceKind.HTTP, URI.create(sourceArgument), 0, 0L,
                            WriterKind.CONSOLE, null, format);
        };
    }

    /** Demonstrates exhaustive pattern matching over the sealed format union. */
    private static String describe(RunConfig config) {
        String format = switch (config.format()) {
            case OutputFormat.Json json -> "JSON (pretty=" + json.pretty() + ")";
            case OutputFormat.PlainText text ->
                    "TEXT (delimiter='" + text.delimiter() + "', header=" + text.header() + ")";
        };
        return config.source() + " -> " + config.writer() + " [" + format + "]";
    }
}

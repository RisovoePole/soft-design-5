package org.example.service;

import com.google.inject.Inject;
import java.util.List;
import org.example.di.RunScoped;
import org.example.format.OutputFormat;
import org.example.io.SourceReader;
import org.example.io.SourceWriter;
import org.example.model.Person;
import org.example.transform.ProcessingConductor;

/**
 * Top-level conductor created by the DI container. It owns the whole chain:
 * read -> process -> serialize -> write.
 */
@RunScoped
public final class PipelineService {
    private final SourceReader reader;
    private final ProcessingConductor processing;
    private final OutputFormat format;
    private final SourceWriter writer;

    @Inject
    public PipelineService(
            SourceReader reader,
            ProcessingConductor processing,
            OutputFormat format,
            SourceWriter writer) {
        this.reader = reader;
        this.processing = processing;
        this.format = format;
        this.writer = writer;
    }

    public void execute() {
        List<Person> raw = reader.read();
        List<Person> processed = processing.execute(raw);
        String payload = format.format(processed);
        writer.write(payload);
    }
}

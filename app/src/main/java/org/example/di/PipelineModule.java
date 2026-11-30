package org.example.di;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.example.config.RunConfig;
import org.example.data.PersonCatalog;
import org.example.format.OutputFormat;
import org.example.io.ConsoleSourceWriter;
import org.example.io.FileSourceWriter;
import org.example.io.HttpSourceReader;
import org.example.io.RandomSourceReader;
import org.example.io.SourceReader;
import org.example.io.SourceWriter;
import org.example.model.Person;
import org.example.transform.NormalizeNamesStep;
import org.example.transform.PersonTransforms;
import org.example.transform.SortByAgeStep;
import org.example.transform.TransformStep;

/**
 * Composition root of the application.
 *
 * <p>All concrete choices are made here in factories that read the current
 * {@link RunConfig} from the {@link RunScope}. The rest of the application only
 * knows the abstractions {@code SourceReader}, {@code SourceWriter},
 * {@code OutputFormat} and {@code TransformStep}.</p>
 */
public final class PipelineModule extends AbstractModule {
    private final RunScope scope;

    public PipelineModule(RunScope scope) {
        this.scope = Objects.requireNonNull(scope);
    }

    @Override
    protected void configure() {
        bindScope(RunScoped.class, scope);
        bind(RunScope.class).toInstance(scope);
    }

    @Provides
    @Singleton
    ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Provides
    @Singleton
    PersonCatalog personCatalog(ObjectMapper mapper) {
        return new PersonCatalog(mapper);
    }

    @Provides
    @RunScoped
    HttpClient httpClient() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    /** Factory for the input side: configuration in the scope decides the implementation. */
    @Provides
    @RunScoped
    SourceReader sourceReader(
            RunScope scope, HttpClient client, ObjectMapper mapper, PersonCatalog catalog) {
        RunConfig config = scope.config();
        return switch (config.source()) {
            case RANDOM -> new RandomSourceReader(config.randomCount(), config.randomSeed(), catalog);
            case HTTP -> new HttpSourceReader(client, config.httpUri(), mapper);
        };
    }

    /** Factory for the output side. */
    @Provides
    @RunScoped
    SourceWriter sourceWriter(RunScope scope) {
        RunConfig config = scope.config();
        return switch (config.writer()) {
            case FILE -> new FileSourceWriter(config.outputPath());
            case CONSOLE -> new ConsoleSourceWriter(System.out);
        };
    }

    /** The format is itself the tagged union value stored in the configuration. */
    @Provides
    @RunScoped
    OutputFormat outputFormat(RunScope scope) {
        return scope.config().format();
    }

    /** Steps are stable services; their parameters are explicit dependencies. */
    @Provides
    @Singleton
    List<TransformStep> transformSteps() {
        return List.of(
                new NormalizeNamesStep(new PersonTransforms.NormalizeParams(Locale.ROOT)),
                new SortByAgeStep(new PersonTransforms.SortParams(
                        Comparator.comparingInt(Person::age), true)));
    }
}

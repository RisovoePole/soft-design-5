package org.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.ProvisionException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.example.config.RunConfig;
import org.example.data.PersonCatalog;
import org.example.di.PipelineModule;
import org.example.di.RunScope;
import org.example.format.OutputFormat;
import org.example.model.Person;
import org.example.service.PipelineService;
import org.example.transform.PersonTransforms;
import org.junit.Test;

public class PipelineIntegrationTest {

    @Test
    public void httpToPlainTextFileAppliesProcessingSteps() throws Exception {
        // The very same catalog that requests.http and the mock server expose.
        String sharedData = new PersonCatalog(new ObjectMapper()).json();
        HttpServer server = startServer(sharedData);
        try {
            Path output = Files.createTempFile("pipeline-http-", ".txt");
            URI uri = URI.create(
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/people.json");
            RunScope scope = new RunScope();
            Injector injector = Guice.createInjector(new PipelineModule(scope));
            RunConfig config = RunConfig.httpToFile(
                    uri, output, new OutputFormat.PlainText(";", true));

            try (RunScope.Session session = scope.enter(config)) {
                injector.getInstance(PipelineService.class).execute();
            }

            List<String> lines = Files.readAllLines(output);
            assertEquals(7, lines.size());
            assertEquals("id;name;age;city", lines.get(0));
            assertEquals("3;Carol;45;Sochi", lines.get(1));
            assertEquals("5;Eve;38;Moscow", lines.get(2));
            assertEquals("1;Alice;30;Moscow", lines.get(3));
            assertEquals("4;Dave;27;Novosibirsk", lines.get(4));
            assertEquals("6;Frank;22;Kazan", lines.get(5));
            assertEquals("2;Bob;18;Kazan", lines.get(6));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void randomToJsonFileUsesConfiguredFormatAndSharedCatalog() throws Exception {
        PersonCatalog catalog = new PersonCatalog(new ObjectMapper());
        Set<String> allowed = PersonTransforms.normalizeNames(
                        catalog.people(), new PersonTransforms.NormalizeParams(Locale.ROOT))
                .stream()
                .map(person -> person.name() + "|" + person.age() + "|" + person.city())
                .collect(Collectors.toSet());

        Path output = Files.createTempFile("pipeline-json-", ".json");
        RunScope scope = new RunScope();
        Injector injector = Guice.createInjector(new PipelineModule(scope));
        RunConfig config = RunConfig.randomToFile(6, 7L, output, new OutputFormat.Json(false));

        try (RunScope.Session session = scope.enter(config)) {
            injector.getInstance(PipelineService.class).execute();
        }

        Person[] people = new ObjectMapper().readValue(Files.readString(output), Person[].class);
        assertEquals(6, people.length);
        assertEquals(List.of(1, 2, 3, 4, 5, 6),
                java.util.Arrays.stream(people).map(Person::id).sorted().toList());
        for (int i = 0; i < people.length; i++) {
            assertTrue(Character.isUpperCase(people[i].name().charAt(0)));
            assertTrue(allowed.contains(
                    people[i].name() + "|" + people[i].age() + "|" + people[i].city()));
            if (i > 0) {
                assertTrue(people[i - 1].age() >= people[i].age());
            }
        }
    }

    @Test
    public void sameInjectorKeepsTwoRunsIsolated() throws Exception {
        Path textOutput = Files.createTempFile("pipeline-run1-", ".txt");
        Path jsonOutput = Files.createTempFile("pipeline-run2-", ".json");
        RunScope scope = new RunScope();
        Injector injector = Guice.createInjector(new PipelineModule(scope));

        PipelineService first;
        try (RunScope.Session session = scope.enter(
                RunConfig.randomToFile(2, 1L, textOutput, new OutputFormat.PlainText(",", false)))) {
            first = injector.getInstance(PipelineService.class);
            first.execute();
        }

        PipelineService second;
        try (RunScope.Session session = scope.enter(
                RunConfig.randomToFile(2, 1L, jsonOutput, new OutputFormat.Json(false)))) {
            second = injector.getInstance(PipelineService.class);
            second.execute();
        }

        assertNotSame(first, second);
        List<String> textLines = Files.readAllLines(textOutput);
        assertEquals(2, textLines.size());
        assertEquals(List.of(1, 2), textLines.stream()
                .map(line -> Integer.parseInt(line.split(",", 2)[0]))
                .sorted()
                .toList());
        assertTrue(Files.readString(jsonOutput).trim().startsWith("["));
    }

    @Test
    public void scopedServiceFailsFastOutsideOfRun() {
        RunScope scope = new RunScope();
        Injector injector = Guice.createInjector(new PipelineModule(scope));

        ProvisionException exception = assertThrows(
                ProvisionException.class, () -> injector.getInstance(PipelineService.class));

        assertTrue(exception.getMessage().contains("No active run scope"));
    }

    private static HttpServer startServer(String body) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/people.json", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        return server;
    }
}

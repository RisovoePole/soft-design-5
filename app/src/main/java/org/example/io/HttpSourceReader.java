package org.example.io;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.example.model.Person;

/** Reads a JSON array of persons from an HTTP GET endpoint. */
public final class HttpSourceReader implements SourceReader {
    private final HttpClient client;
    private final URI uri;
    private final ObjectMapper mapper;

    public HttpSourceReader(HttpClient client, URI uri, ObjectMapper mapper) {
        this.client = client;
        this.uri = uri;
        this.mapper = mapper;
    }

    @Override
    public List<Person> read() {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .GET()
                .timeout(Duration.ofSeconds(10))
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("HTTP " + response.statusCode() + " while reading " + uri);
            }
            Person[] people = mapper.readValue(response.body(), Person[].class);
            return Arrays.asList(people);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read HTTP source " + uri, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while reading HTTP source " + uri, e);
        }
    }
}

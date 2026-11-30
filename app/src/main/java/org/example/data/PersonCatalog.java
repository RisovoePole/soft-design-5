package org.example.data;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.example.model.Person;

/**
 * The single canonical data set used by both input sources.
 *
 * <p>The HTTP mock server serves this catalog as JSON, and the random reader
 * generates new records by combining values taken from the same catalog. This
 * way manual HTTP requests, automated tests and both readers all work with
 * exactly the same data.</p>
 */
public final class PersonCatalog {
    public static final String RESOURCE = "/people.json";

    private final ObjectMapper mapper;
    private final List<Person> people;

    public PersonCatalog(ObjectMapper mapper) {
        this.mapper = mapper;
        try (InputStream in = PersonCatalog.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Classpath resource " + RESOURCE + " not found");
            }
            Person[] parsed = mapper.readValue(in, Person[].class);
            this.people = List.of(parsed);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load classpath resource " + RESOURCE, e);
        }
    }

    public List<Person> people() {
        return people;
    }

    /** JSON representation of the catalog, used by the mock HTTP server and tests. */
    public String json() {
        try {
            return mapper.writeValueAsString(people);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize the person catalog", e);
        }
    }
}

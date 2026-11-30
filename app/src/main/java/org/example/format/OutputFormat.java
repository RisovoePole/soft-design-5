package org.example.format;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.example.model.Person;

/**
 * Closed tagged union (sealed interface) of all supported serialization formats.
 *
 * <p>Each variant carries exactly the context that is needed for serialization:
 * {@link Json} stores the pretty-print flag, {@link PlainText} stores the column
 * separator and the "print header" flag. Adding a new format means adding a new
 * variant of this union, not modifying unrelated classes.</p>
 */
public sealed interface OutputFormat permits OutputFormat.Json, OutputFormat.PlainText {

    String format(List<Person> people);

    /** JSON format with an optional pretty printing. */
    record Json(boolean pretty) implements OutputFormat {
        private static final ObjectMapper MAPPER = new ObjectMapper();

        @Override
        public String format(List<Person> people) {
            try {
                return pretty
                        ? MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(people)
                        : MAPPER.writeValueAsString(people);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Could not serialize data to JSON", e);
            }
        }
    }

    /** Simple human-readable text with a configurable delimiter. */
    record PlainText(String delimiter, boolean header) implements OutputFormat {
        @Override
        public String format(List<Person> people) {
            StringBuilder result = new StringBuilder();
            if (header) {
                result.append("id").append(delimiter).append("name").append(delimiter)
                        .append("age").append(delimiter).append("city")
                        .append(System.lineSeparator());
            }
            for (Person person : people) {
                result.append(person.id()).append(delimiter)
                        .append(person.name()).append(delimiter)
                        .append(person.age()).append(delimiter)
                        .append(person.city()).append(System.lineSeparator());
            }
            return result.toString();
        }
    }
}

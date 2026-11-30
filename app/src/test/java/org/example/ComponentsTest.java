package org.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.example.data.PersonCatalog;
import org.example.format.OutputFormat;
import org.example.io.RandomSourceReader;
import org.example.model.Person;
import org.example.transform.NormalizeNamesStep;
import org.example.transform.PersonTransforms;
import org.example.transform.SortByAgeStep;
import org.example.transform.TransformStep;
import org.junit.Test;

public class ComponentsTest {

    private static final List<Person> INPUT = List.of(
            new Person(1, "jOHN dOE", 30, "Moscow"),
            new Person(2, "aLICE", 18, "Kazan"),
            new Person(3, "bOB", 45, "Sochi"));

    @Test
    public void normalizeNamesUsesExplicitParams() {
        List<Person> result = PersonTransforms.normalizeNames(
                INPUT, new PersonTransforms.NormalizeParams(Locale.ROOT));

        assertEquals("John Doe", result.get(0).name());
        assertEquals("Alice", result.get(1).name());
        assertEquals("Bob", result.get(2).name());
    }

    @Test
    public void sortByAgeRespectsDirectionParameter() {
        PersonTransforms.SortParams descending = new PersonTransforms.SortParams(
                Comparator.comparingInt(Person::age), true);
        PersonTransforms.SortParams ascending = new PersonTransforms.SortParams(
                Comparator.comparingInt(Person::age), false);

        assertEquals(45, PersonTransforms.sortByAge(INPUT, descending).get(0).age());
        assertEquals(18, PersonTransforms.sortByAge(INPUT, ascending).get(0).age());
    }

    @Test
    public void adaptersWrapStaticFunctionsAsSteps() {
        List<TransformStep> steps = List.of(
                new NormalizeNamesStep(new PersonTransforms.NormalizeParams(Locale.ROOT)),
                new SortByAgeStep(new PersonTransforms.SortParams(
                        Comparator.comparingInt(Person::age), true)));
        List<Person> result = INPUT;
        for (TransformStep step : steps) {
            result = step.apply(result);
        }

        assertEquals(3, result.size());
        assertEquals("Bob", result.get(0).name());
        assertEquals("John Doe", result.get(1).name());
        assertEquals("Alice", result.get(2).name());
    }

    @Test
    public void jsonVariantHonorsPrettyFlag() {
        Person person = new Person(1, "Alice", 30, "Moscow");

        String compact = new OutputFormat.Json(false).format(List.of(person));
        String pretty = new OutputFormat.Json(true).format(List.of(person));

        assertEquals("[{\"id\":1,\"name\":\"Alice\",\"age\":30,\"city\":\"Moscow\"}]", compact);
        assertTrue(pretty.contains(System.lineSeparator()));
        assertTrue(pretty.contains("\"name\" : \"Alice\""));
    }

    @Test
    public void plainTextVariantHonorsDelimiterAndHeader() {
        String result = new OutputFormat.PlainText("|", true)
                .format(List.of(new Person(1, "Alice", 30, "Moscow")));

        assertEquals("id|name|age|city" + System.lineSeparator()
                + "1|Alice|30|Moscow" + System.lineSeparator(), result);
    }

    @Test
    public void randomSourceUsesTheSameCatalogAsHttpSource() {
        PersonCatalog catalog = new PersonCatalog(new ObjectMapper());
        Set<String> allowed = catalog.people().stream()
                .map(person -> person.name() + "|" + person.age() + "|" + person.city())
                .collect(Collectors.toSet());

        List<Person> generated = new RandomSourceReader(12, 3L, catalog).read();

        assertEquals(12, generated.size());
        for (int i = 0; i < generated.size(); i++) {
            Person person = generated.get(i);
            assertEquals(i + 1, person.id());
            assertTrue(allowed.contains(person.name() + "|" + person.age() + "|" + person.city()));
        }
    }
}

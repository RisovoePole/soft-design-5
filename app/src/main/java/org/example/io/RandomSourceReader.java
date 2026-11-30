package org.example.io;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.example.data.PersonCatalog;
import org.example.model.Person;

/**
 * Generates records on the fly from the shared {@link PersonCatalog}.
 *
 * <p>Names, ages and cities are taken from the same canonical data set that the
 * HTTP source returns, so both sources expose the same data. Only the ids and
 * the random combination are generated at runtime (controlled by the seed).</p>
 */
public final class RandomSourceReader implements SourceReader {
    private final int count;
    private final long seed;
    private final PersonCatalog catalog;

    public RandomSourceReader(int count, long seed, PersonCatalog catalog) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative");
        }
        this.count = count;
        this.seed = seed;
        this.catalog = catalog;
    }

    @Override
    public List<Person> read() {
        Random random = new Random(seed);
        List<Person> templates = catalog.people();
        return IntStream.rangeClosed(1, count)
                .mapToObj(i -> {
                    Person template = templates.get(random.nextInt(templates.size()));
                    return new Person(i, template.name(), template.age(), template.city());
                })
                .toList();
    }
}

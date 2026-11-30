package org.example.transform;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.example.model.Person;

/**
 * Pure static transformation functions over {@code Iterable}-like collections.
 *
 * <p>Every dependency of a function is passed explicitly and grouped into a
 * small parameters record, so the functions stay testable and free of hidden
 * global state.</p>
 */
public final class PersonTransforms {
    private PersonTransforms() {}

    /** Dependencies of {@link #normalizeNames(List, NormalizeParams)}. */
    public record NormalizeParams(Locale locale) {}

    /** Dependencies of {@link #sortByAge(List, SortParams)}. */
    public record SortParams(Comparator<Person> comparator, boolean descending) {}

    /** Brings every name to "First Last" form using the given locale. */
    public static List<Person> normalizeNames(List<Person> people, NormalizeParams params) {
        return people.stream()
                .map(person -> new Person(
                        person.id(),
                        capitalize(person.name(), params.locale()),
                        person.age(),
                        person.city()))
                .toList();
    }

    /** Sorts records with the supplied comparator; direction is a parameter too. */
    public static List<Person> sortByAge(List<Person> people, SortParams params) {
        Comparator<Person> comparator = params.descending()
                ? params.comparator().reversed()
                : params.comparator();
        return people.stream().sorted(comparator).toList();
    }

    private static String capitalize(String name, Locale locale) {
        if (name == null || name.isBlank()) {
            return name;
        }
        StringBuilder result = new StringBuilder(name.length());
        boolean startOfWord = true;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isWhitespace(c)) {
                result.append(c);
                startOfWord = true;
            } else if (startOfWord) {
                result.append(String.valueOf(c).toUpperCase(locale));
                startOfWord = false;
            } else {
                result.append(String.valueOf(c).toLowerCase(locale));
            }
        }
        return result.toString();
    }
}

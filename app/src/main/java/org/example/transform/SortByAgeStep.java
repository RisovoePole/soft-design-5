package org.example.transform;

import java.util.List;
import org.example.model.Person;

/** Class adapter that makes the static sorting function injectable. */
public final class SortByAgeStep implements TransformStep {
    private final PersonTransforms.SortParams params;

    public SortByAgeStep(PersonTransforms.SortParams params) {
        this.params = params;
    }

    @Override
    public List<Person> apply(List<Person> people) {
        return PersonTransforms.sortByAge(people, params);
    }
}

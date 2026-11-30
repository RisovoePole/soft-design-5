package org.example.transform;

import java.util.List;
import org.example.model.Person;

/** Class adapter that makes the static normalization function injectable. */
public final class NormalizeNamesStep implements TransformStep {
    private final PersonTransforms.NormalizeParams params;

    public NormalizeNamesStep(PersonTransforms.NormalizeParams params) {
        this.params = params;
    }

    @Override
    public List<Person> apply(List<Person> people) {
        return PersonTransforms.normalizeNames(people, params);
    }
}

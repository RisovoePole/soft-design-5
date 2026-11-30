package org.example.transform;

import java.util.List;
import org.example.model.Person;

/** Interface of one transformation step (pipeline pattern). */
public interface TransformStep {
    List<Person> apply(List<Person> people);
}

package org.example.transform;

import com.google.inject.Inject;
import java.util.List;
import org.example.model.Person;

/**
 * Conductor service: keeps the transformation steps as injected dependencies in
 * fields and knows only how to execute them in order.
 */
public final class ProcessingConductor {
    private final List<TransformStep> steps;

    @Inject
    public ProcessingConductor(List<TransformStep> steps) {
        this.steps = List.copyOf(steps);
    }

    public List<Person> execute(List<Person> people) {
        List<Person> result = people;
        for (TransformStep step : steps) {
            result = step.apply(result);
        }
        return result;
    }

    public List<TransformStep> steps() {
        return steps;
    }
}

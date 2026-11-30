package org.example.io;

import java.util.List;
import org.example.model.Person;

/** Abstraction over any input source (HTTP, generator, file, ...). */
public interface SourceReader {
    List<Person> read();
}

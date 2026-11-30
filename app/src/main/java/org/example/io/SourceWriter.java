package org.example.io;

/** Abstraction over any output source (file, console, ...). */
public interface SourceWriter {
    void write(String payload);
}

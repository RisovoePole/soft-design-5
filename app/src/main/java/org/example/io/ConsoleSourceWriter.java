package org.example.io;

import java.io.PrintStream;

/** Writes the already serialized payload to the console, for quick viewing. */
public final class ConsoleSourceWriter implements SourceWriter {
    private final PrintStream out;

    public ConsoleSourceWriter(PrintStream out) {
        this.out = out;
    }

    @Override
    public void write(String payload) {
        out.print(payload);
    }
}

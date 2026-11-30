package org.example.di;

import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.Scope;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.example.config.RunConfig;

/**
 * Guice scope that stores both the current configuration (ambient context) and
 * the instances created inside the active run.
 *
 * <p>The context is kept in a {@link ThreadLocal}, therefore two sequential (or
 * parallel, in different threads) runs using the same Injector do not mix their
 * configuration or their scoped objects.</p>
 */
public final class RunScope implements Scope {
    private final ThreadLocal<Context> current = new ThreadLocal<>();

    /** Opens a context and returns a handle that closes it with try-with-resources. */
    public Session enter(RunConfig config) {
        current.set(new Context(Objects.requireNonNull(config, "config")));
        return current::remove;
    }

    /** Configuration visible to all factories while the run is active. */
    public RunConfig config() {
        Context context = current.get();
        if (context == null) {
            throw new IllegalStateException(
                    "No active run scope. Call scope.enter(config) before requesting scoped services.");
        }
        return context.config;
    }

    /** Guice calls this for every binding annotated with {@link RunScoped}. */
    @Override
    public <T> Provider<T> scope(Key<T> key, Provider<T> unscoped) {
        return () -> {
            Context context = current.get();
            if (context == null) {
                throw new IllegalStateException(
                        "No active run scope for key " + key + ". Call scope.enter(config) first.");
            }
            // Do not use computeIfAbsent: unscoped.get() can request other scoped
            // bindings of the same context, which would modify the map recursively.
            @SuppressWarnings("unchecked")
            T existing = (T) context.instances.get(key);
            if (existing != null) {
                return existing;
            }
            T created = unscoped.get();
            context.instances.put(key, created);
            return created;
        };
    }

    /** Auto-closeable handle for one run. */
    @FunctionalInterface
    public interface Session extends AutoCloseable {
        @Override
        void close();
    }

    private static final class Context {
        private final RunConfig config;
        private final Map<Key<?>, Object> instances = new HashMap<>();

        private Context(RunConfig config) {
            this.config = config;
        }
    }
}

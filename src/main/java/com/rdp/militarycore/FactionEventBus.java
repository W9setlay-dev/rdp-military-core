package com.rdp.militarycore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public final class FactionEventBus {
    private final Map<Class<?>, List<Consumer<?>>> subscribers = new HashMap<>();

    public synchronized <E extends FactionEvent> Subscription subscribe(
            final Class<E> eventType, final Consumer<? super E> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(listener, "listener");

        List<Consumer<?>> listeners
                = subscribers.computeIfAbsent(eventType,
                k -> new ArrayList<>());
        listeners.add(listener);

        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                synchronized (FactionEventBus.this) {
                    if (!closed) {
                        List<Consumer<?>> registered = subscribers.get(eventType);
                        if (registered != null) {
                            registered.remove(listener);
                            if (registered.isEmpty()) {
                                subscribers.remove(eventType);
                            }
                        }
                        closed = true;
                    }
                }
            }
        };
    }

    public <E extends FactionEvent> void post(E event) {
        for (Consumer<?> listener : listeners(event)) {
            dispatch(listener, event);
        }
    }

    /** Delivers an observation to each subscriber even if another subscriber throws. */
    public <E extends FactionEvent> void postObservation(E event, Consumer<RuntimeException> onFailure) {
        Objects.requireNonNull(onFailure, "onFailure");
        for (Consumer<?> listener : listeners(event)) {
            try {
                dispatch(listener, event);
            } catch (RuntimeException failure) {
                onFailure.accept(failure);
            }
        }
    }

    private synchronized List<Consumer<?>> listeners(FactionEvent event) {
        Objects.requireNonNull(event, "event");
        List<Consumer<?>> registered = subscribers.get(event.getClass());
        return registered == null ? java.util.Collections.emptyList() : new ArrayList<>(registered);
    }

    @SuppressWarnings("unchecked")
    private static <E extends FactionEvent> void dispatch(Consumer<?> listener, E event) {
        ((Consumer<E>) listener).accept(event);
    }

    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}

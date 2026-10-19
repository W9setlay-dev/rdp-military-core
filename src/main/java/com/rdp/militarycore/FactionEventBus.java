package com.rdp.militarycore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public final class FactionEventBus {
    private final Map<Class<?>, List<Consumer<?>>> subscribers = new HashMap<Class<?>, List<Consumer<?>>>();

    public synchronized <E extends FactionEvent> Subscription subscribe(
            final Class<E> eventType, final Consumer<? super E> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(listener, "listener");

        List<Consumer<?>> listeners = subscribers.get(eventType);
        if (listeners == null) {
            listeners = new ArrayList<Consumer<?>>();
            subscribers.put(eventType, listeners);
        }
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
        Objects.requireNonNull(event, "event");

        List<Consumer<?>> snapshot;
        synchronized (this) {
            List<Consumer<?>> registered = subscribers.get(event.getClass());
            snapshot = registered == null
                    ? new ArrayList<Consumer<?>>()
                    : new ArrayList<Consumer<?>>(registered);
        }

        for (Consumer<?> listener : snapshot) {
            dispatch(listener, event);
        }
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

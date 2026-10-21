package com.rdp.militarycore.event;

public final class EventSpawnException extends Exception {
    public EventSpawnException(String message) {
        super(message);
    }

    public EventSpawnException(String message, Throwable cause) {
        super(message, cause);
    }
}

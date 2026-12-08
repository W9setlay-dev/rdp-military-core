package com.rdp.militarycore.event;

public final class EventSpawnException extends Exception {
    final boolean launchObstructed;

    public EventSpawnException(String message) {
        this(message, null);
    }

    public EventSpawnException(String message, Throwable cause) {
        this(message, cause, false);
    }

    private EventSpawnException(String message, Throwable cause, boolean launchObstructed) {
        super(message, cause);
        this.launchObstructed = launchObstructed;
    }

    static EventSpawnException obstructedReconLaunch() {
        return new EventSpawnException("WarTech recon launch obstructed", null, true);
    }
}

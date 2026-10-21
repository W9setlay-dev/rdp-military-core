package com.rdp.militarycore.network;

public final class FactionNetworkLink {
    private final String from;
    private final String to;

    public FactionNetworkLink(String from, String to) {
        if (from == null || from.trim().isEmpty() || to == null || to.trim().isEmpty()
                || from.equals(to)) {
            throw new IllegalArgumentException("Invalid faction network link.");
        }
        this.from = from;
        this.to = to;
    }

    public String getFrom() {
        return from;
    }

    public String getTo() {
        return to;
    }
}

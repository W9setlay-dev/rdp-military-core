package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;

import java.util.Objects;
import java.util.UUID;

/** A server-side receipt for a native projectile interception outcome. */
public final class ProjectileInterceptionEvent implements FactionEvent {
    public enum Outcome { ENGAGED, DESTROYED }

    public final Outcome outcome;
    public final String provider;
    public final String defendingFaction;
    public final int dimension;
    public final UUID interceptor;
    public final UUID target;
    public final UUID interceptorExecution;
    public final UUID targetExecution;

    public ProjectileInterceptionEvent(Outcome outcome, String provider, String defendingFaction, int dimension,
                                       UUID interceptor, UUID target, UUID interceptorExecution, UUID targetExecution) {
        this.outcome = Objects.requireNonNull(outcome, "outcome");
        this.provider = Objects.requireNonNull(provider, "provider");
        this.defendingFaction = Objects.requireNonNull(defendingFaction, "defendingFaction");
        this.dimension = dimension;
        this.interceptor = Objects.requireNonNull(interceptor, "interceptor");
        this.target = Objects.requireNonNull(target, "target");
        this.interceptorExecution = interceptorExecution;
        this.targetExecution = targetExecution;
    }
}

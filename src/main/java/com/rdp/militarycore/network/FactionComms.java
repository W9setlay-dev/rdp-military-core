package com.rdp.militarycore.network;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.FactionEventBus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.UUID;

/** Publishes factual faction messages from server-side production decisions. */
public final class FactionComms {
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-comms");

    public enum Type { CONTACT_REPORT, ENGAGEMENT_ORDER, SUPPLY_REQUEST, SUPPLY_DELIVERED }

    public static final class Message implements FactionEvent {
        public final Type type;
        public final UUID correlation;
        public final UUID parentContact;
        public final int dimension;
        public final String faction;
        public final UUID site;
        public final UUID actor;
        public final UUID subject;

        private Message(Type type, UUID correlation, UUID parentContact, int dimension, String faction, UUID site,
                        UUID actor, UUID subject) {
            this.type = type;
            this.correlation = correlation;
            this.parentContact = parentContact;
            this.dimension = dimension;
            this.faction = faction;
            this.site = site;
            this.actor = actor;
            this.subject = subject;
        }
    }

    private FactionComms() {}

    /**
     * Reports a production action. The subject is the contacted entity for defence or the depot for supply.
     */
    public static void publish(FactionEventBus bus, Type type, UUID correlation, int dimension, String faction,
                               UUID site, UUID actor, UUID subject) {
        publish(bus, type, correlation, null, dimension, faction, site, actor, subject);
    }

    /** Reports a production action that consumed a contact request. */
    public static void publish(FactionEventBus bus, Type type, UUID correlation, UUID parentContact, int dimension,
                               String faction, UUID site, UUID actor, UUID subject) {
        bus.postObservation(new Message(type, correlation, parentContact, dimension, faction, site, actor, subject),
                error -> LOGGER.warn("Faction comms observer failed for {}", correlation, error));
    }
}

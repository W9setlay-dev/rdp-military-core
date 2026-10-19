package com.rdp.militarycore.faction;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class FactionRelationMatrix {
    private final Map<Pair, FactionRelation> relations = new HashMap<Pair, FactionRelation>();

    public synchronized FactionRelation getRelation(String firstFactionId, String secondFactionId) {
        String first = FactionIds.requireValid(firstFactionId);
        String second = FactionIds.requireValid(secondFactionId);
        if (first.equals(second)) {
            return FactionRelation.ALLIED;
        }
        FactionRelation relation = relations.get(Pair.of(first, second));
        return relation == null ? FactionRelation.NEUTRAL : relation;
    }

    public synchronized boolean areHostile(String firstFactionId, String secondFactionId) {
        return getRelation(firstFactionId, secondFactionId) == FactionRelation.HOSTILE;
    }

    public synchronized void setRelation(String firstFactionId, String secondFactionId,
                                         FactionRelation relation) {
        String first = FactionIds.requireValid(firstFactionId);
        String second = FactionIds.requireValid(secondFactionId);
        Objects.requireNonNull(relation, "relation");

        if (first.equals(second)) {
            if (relation != FactionRelation.ALLIED) {
                throw new IllegalArgumentException("A faction cannot have a non-allied relation with itself.");
            }
            return;
        }
        relations.put(Pair.of(first, second), relation);
    }

    private static final class Pair {
        private final String first;
        private final String second;

        private Pair(String first, String second) {
            this.first = first;
            this.second = second;
        }

        private static Pair of(String first, String second) {
            return first.compareTo(second) <= 0
                    ? new Pair(first, second)
                    : new Pair(second, first);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Pair)) {
                return false;
            }
            Pair pair = (Pair) other;
            return first.equals(pair.first) && second.equals(pair.second);
        }

        @Override
        public int hashCode() {
            return 31 * first.hashCode() + second.hashCode();
        }
    }
}

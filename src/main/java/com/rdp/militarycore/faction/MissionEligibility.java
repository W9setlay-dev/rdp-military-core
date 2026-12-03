package com.rdp.militarycore.faction;

public final class MissionEligibility {
    public enum Conflict {
        PEACE, INCIDENT_REVIEW, LOCAL_RESTRICTIONS, OPEN_CONFLICT, WAR, CEASEFIRE_PENDING, TRUCE;

        public boolean isActive() {
            return this == LOCAL_RESTRICTIONS || this == OPEN_CONFLICT || this == WAR || this == CEASEFIRE_PENDING;
        }
    }

    public enum Decision { ALLOWED, RDUC_HOSTILITY, FACTION_HOSTILITY, REVIEW_REQUIRED }

    public static final class Parties {
        public final String issuer;
        public final String sponsor;
        public final String beneficiary;
        public final String payoutAuthority;

        public Parties(String issuer, String sponsor, String beneficiary, String payoutAuthority) {
            this.issuer = FactionIds.requireValid(issuer);
            this.sponsor = FactionIds.requireValid(sponsor);
            this.beneficiary = FactionIds.requireValid(beneficiary);
            this.payoutAuthority = FactionIds.requireValid(payoutAuthority);
        }

        public static Parties single(String faction) {
            return new Parties(faction, faction, faction, faction);
        }

        public boolean involvesRduc() {
            return involves(FactionIds.RDUC);
        }

        public boolean involves(String faction) {
            return faction.equals(issuer) || faction.equals(sponsor)
                    || faction.equals(beneficiary) || faction.equals(payoutAuthority);
        }
    }

    private MissionEligibility() { }

    public static Decision decide(Conflict conflict, Parties parties, boolean suspended) {
        if (parties.involvesRduc() && conflict.isActive()) return Decision.RDUC_HOSTILITY;
        return suspended ? Decision.REVIEW_REQUIRED : Decision.ALLOWED;
    }
}

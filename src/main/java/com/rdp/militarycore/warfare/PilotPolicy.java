package com.rdp.militarycore.warfare;

/** Decisions use observed game state, and never grant a native weapon or flight capability. */
public final class PilotPolicy {
    public enum Target { ARMOR, INFANTRY, TRENCH, CONVOY, EMITTING_RADAR, HARDENED, AIRCRAFT }
    public enum Weapon { GUIDED, BOMB, ROCKET, GUN, ANTI_RADIATION, NONE }
    public static final class Context {
        public final Target target;
        public final int experience, fatigue, airDominance, fuelPercent, radarExposureTicks;
        public final boolean escort, samThreat, precisionRecon, badWeather, antiRadiation, friendlyClearance;
        public Context(Target target, int experience, int fatigue, int airDominance, int fuelPercent, int radarExposureTicks,
                       boolean escort, boolean samThreat, boolean precisionRecon, boolean badWeather, boolean antiRadiation, boolean friendlyClearance) {
            this.target = java.util.Objects.requireNonNull(target);
            if (experience < 0 || experience > 100 || fatigue < 0 || fatigue > 100 || airDominance < 0 || airDominance > 100
                    || fuelPercent < 0 || fuelPercent > 100 || radarExposureTicks < 0) throw new IllegalArgumentException("Invalid pilot context");
            this.experience = experience; this.fatigue = fatigue; this.airDominance = airDominance; this.fuelPercent = fuelPercent;
            this.radarExposureTicks = radarExposureTicks; this.escort = escort; this.samThreat = samThreat; this.precisionRecon = precisionRecon;
            this.badWeather = badWeather; this.antiRadiation = antiRadiation; this.friendlyClearance = friendlyClearance;
        }
    }
    public static final class Decision {
        public final Weapon weapon;
        public final boolean egress, terrainMask, requestEscort;
        public final int reactionTicks, uavRisk;
        private Decision(Weapon weapon, boolean egress, boolean terrainMask, boolean requestEscort, int reactionTicks, int uavRisk) {
            this.weapon = weapon; this.egress = egress; this.terrainMask = terrainMask; this.requestEscort = requestEscort;
            this.reactionTicks = reactionTicks; this.uavRisk = uavRisk;
        }
    }
    private PilotPolicy() {}
    public static Decision decide(Context context) {
        boolean airIntercept = context.target == Target.AIRCRAFT;
        int risk = Math.min(100, context.radarExposureTicks / 4 + (context.samThreat ? 35 : 0) + (context.escort ? 0 : 15));
        boolean egress = context.fuelPercent <= 20 || context.fatigue >= 80 || airIntercept || risk >= 80;
        Weapon weapon = Weapon.NONE;
        if (!egress && context.friendlyClearance) {
            if (context.target == Target.EMITTING_RADAR) weapon = context.antiRadiation ? Weapon.ANTI_RADIATION : Weapon.NONE;
            else if (context.target == Target.ARMOR || context.target == Target.CONVOY) weapon = context.precisionRecon ? Weapon.GUIDED : Weapon.NONE;
            else if (context.target == Target.HARDENED) weapon = context.precisionRecon ? Weapon.BOMB : Weapon.NONE;
            else if (!context.samThreat && !context.badWeather) weapon = Weapon.GUN;
            else if (context.precisionRecon) weapon = Weapon.ROCKET;
        }
        return new Decision(weapon, egress, context.samThreat || context.airDominance < 60,
                airIntercept || context.samThreat && !context.escort, Math.max(2, 20 - context.experience / 6 + context.fatigue / 10), risk);
    }
    public static boolean strategicAuthorized(int tier, Integer dominance, boolean verifiedSead, boolean escort, boolean tanker, boolean payloadReady) {
        return tier >= 3 && (dominance != null && dominance >= 65 || verifiedSead) && escort && tanker && payloadReady;
    }
}

package com.rdp.militarycore.warfare;

/** A bounded estimate from current native readiness and observed losses, never a victory receipt. */
public final class AirDominance {
    public static final class Result {
        public final boolean known;
        public final int score, friendlyRadars, readyInterceptors, observedEnemySams, recovered, lost;
        private Result(boolean known, int score, int radars, int interceptors, int sams, int recovered, int lost) {
            this.known = known; this.score = score; this.friendlyRadars = radars; this.readyInterceptors = interceptors;
            this.observedEnemySams = sams; this.recovered = recovered; this.lost = lost;
        }
        @Override public String toString() { return (known ? String.valueOf(score) : "UNKNOWN") + "/100 radar=" + friendlyRadars
                + " readyInterceptors=" + readyInterceptors + " observedSAM=" + observedEnemySams + " recovered=" + recovered + " lost=" + lost; }
    }
    private AirDominance() {}
    public static Result assess(boolean verifiedCoverage, int radars, int interceptors, int sams, int recovered, int lost) {
        if (radars < 0 || interceptors < 0 || sams < 0 || recovered < 0 || lost < 0) throw new IllegalArgumentException("Negative air-dominance evidence");
        double survival = recovered == 0 && lost == 0 ? .5 : (double)recovered / ((double)recovered + lost);
        int score = (radars > 0 ? 35 : 0) + Math.min(5, interceptors) * 5 + (int)Math.round(40 * survival) - Math.min(4, sams) * 15;
        return new Result(verifiedCoverage, verifiedCoverage ? Math.max(0, Math.min(100, score)) : 0, radars, interceptors, sams, recovered, lost);
    }
}

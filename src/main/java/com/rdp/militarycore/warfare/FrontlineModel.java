package com.rdp.militarycore.warfare;

import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.util.math.BlockPos;
import java.util.*;
import java.util.function.BiPredicate;

/** Derived view. Observations can contest a claim; only its owning claim registry can transfer it. */
public final class FrontlineModel {
    public enum Zone { FRIENDLY, CONTESTED, HOSTILE, UNKNOWN }
    private final Collection<SimulationData.Site> sites;
    private final List<ThreatBoard.Contact> contacts;
    private final BiPredicate<String, String> hostile;
    private final String faction;
    private final int dimension;
    public FrontlineModel(Collection<SimulationData.Site> sites, List<ThreatBoard.Contact> contacts,
                          String faction, int dimension, BiPredicate<String, String> hostile) {
        this.sites = new ArrayList<>(sites); this.contacts = new ArrayList<>(contacts); this.faction = faction; this.dimension = dimension; this.hostile = hostile;
    }
    public Zone zone(BlockPos position) {
        boolean friendly = false, enemy = false, contact = false;
        for (SimulationData.Site site : sites) if (site.bounds.dimension == dimension && site.bounds.contains(position)) {
            friendly |= faction.equals(site.owner); enemy |= hostile.test(faction, site.owner);
            if (site.condition == SimulationData.SiteCondition.CONTESTED) return Zone.CONTESTED;
        }
        for (ThreatBoard.Contact row : contacts) if (row.dimension == dimension && row.faction.equals(faction)
                && row.iff == ThreatBoard.Iff.HOSTILE && row.confidence >= .5 && position.distanceSq(new BlockPos(row.projected(40))) <= 64 * 64) { contact = true; break; }
        if (friendly && (enemy || contact)) return Zone.CONTESTED;
        if (enemy || contact) return Zone.HOSTILE;
        return friendly ? Zone.FRIENDLY : Zone.UNKNOWN;
    }
    public boolean permitsArmorAssault(BlockPos objective, boolean infantry, boolean fireSupport, boolean urbanOrTrench) {
        return zone(objective) != Zone.UNKNOWN && fireSupport && (!urbanOrTrench || infantry);
    }
    public boolean safeTransport(List<BlockPos> route, boolean escort) {
        for (BlockPos position : route) { Zone zone = zone(position); if ((zone == Zone.HOSTILE || zone == Zone.CONTESTED) && !escort) return false; }
        return !route.isEmpty();
    }
    public boolean safeTransportCorridor(BlockPos start, BlockPos end, boolean escort) {
        double distance = Math.sqrt(start.distanceSq(end));
        if (distance > 2048) return false;
        int steps = Math.max(1, (int)Math.ceil(distance / 8));
        List<BlockPos> samples = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            double part = (double)i / steps;
            samples.add(new BlockPos(start.getX() + (end.getX() - start.getX()) * part,
                    start.getY() + (end.getY() - start.getY()) * part, start.getZ() + (end.getZ() - start.getZ()) * part));
        }
        return safeTransport(samples, escort);
    }
}

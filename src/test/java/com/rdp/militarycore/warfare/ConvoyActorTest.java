package com.rdp.militarycore.warfare;

import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ConvoyActorTest {
    @Test public void parkingUsesTheLocalRoadApproachAndSurvivesReopening() {
        ConvoyActor sample = sample();
        ConvoyActor bent = ConvoyActor.read(new ConvoyActor(sample.id, sample.origin, sample.destination, sample.faction, 0, 64, 1,
                new BlockPos(0,64,0), new BlockPos(48,64,48), sample.members,
                Arrays.asList(new BlockPos(0,64,0), new BlockPos(0,64,48), new BlockPos(48,64,48))).write());
        assertEquals(new BlockPos(12,64,48), bent.parkingPosition(bent.drop, false, 3));
        assertEquals(new BlockPos(24,64,0), bent.parkingPosition(new BlockPos(-12,64,0), true, 3));
        assertThrows(IllegalArgumentException.class, () -> bent.parkingPosition(bent.drop, false, 4));
    }
    @Test public void lostJournalBetweenWaypointsContinuesForwardInsteadOfTurningIntoFollowers() {
        ConvoyActor convoy = ConvoyActor.read(sample().write());
        assertEquals(0, convoy.restoredCursor(new BlockPos(0, 64, 0)));
        assertEquals(1, convoy.restoredCursor(new BlockPos(12, 64, 0)));
        assertEquals(1, convoy.restoredCursor(new BlockPos(40, 64, 0)));
        assertEquals(1, convoy.restoredCursor(new BlockPos(48, 64, 0)));
        assertThrows(IllegalArgumentException.class, () -> convoy.restoredCursor(new BlockPos(12, 64, 40)));
    }
    @Test public void crossingOrRepeatedRouteCannotInventLostProgress() {
        ConvoyActor convoy = sample();
        ConvoyActor loop = new ConvoyActor(convoy.id, convoy.origin, convoy.destination, convoy.faction,
                convoy.dimension, convoy.units, convoy.started, convoy.pickup, convoy.drop, convoy.members,
                Arrays.asList(new BlockPos(0,64,0), new BlockPos(48,64,0), new BlockPos(0,64,0)));
        assertThrows(IllegalArgumentException.class, () -> loop.restoredCursor(new BlockPos(12,64,0)));
        assertEquals(1, loop.restoredCursor(new BlockPos(48,64,0)));
    }
    private ConvoyActor sample() {
        Map<UUID, ConvoyActor.Role> members = new LinkedHashMap<>();
        for (ConvoyActor.Role role : new ConvoyActor.Role[]{ConvoyActor.Role.COMMAND, ConvoyActor.Role.ESCORT, ConvoyActor.Role.LOGISTICS, ConvoyActor.Role.LOGISTICS}) members.put(UUID.randomUUID(), role);
        return new ConvoyActor(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "rdp:rduc", 0, 64, 1,
                new BlockPos(0, 64, 0), new BlockPos(48, 64, 0), members, Arrays.asList(new BlockPos(0, 64, 0), new BlockPos(48, 64, 0)));
    }
    @Test public void compositionIdentityAndProgressSurviveRestartWithoutAddingCargo() {
        ConvoyActor convoy = sample(), moving = convoy.advance(ConvoyActor.Phase.MOVE, 1, 20, "following_route");
        ConvoyActor reopened = ConvoyActor.read(moving.write());
        assertEquals(convoy.revision(), reopened.revision()); assertEquals(convoy.members, reopened.members); assertEquals(64, reopened.units); assertEquals(1, reopened.cursor);
        assertEquals(.35, reopened.radarScale(10000, 100), .001);
        ConvoyActor halted = reopened.advance(ConvoyActor.Phase.DEFEND, 1, 30, "observed_threat");
        assertEquals(.35, halted.radarScale(129, 100), .001); assertEquals(1, halted.radarScale(130, 100), .001);
        assertEquals(.35, halted.advance(ConvoyActor.Phase.MOVE, 1, 131, "following_route").radarScale(132, 100), .001);
    }
    @Test public void malformedCompositionAndRouteCannotSilentlyLoseMembers() {
        NBTTagCompound tag = sample().write(); NBTTagList wrong = new NBTTagList(); wrong.appendTag(new NBTTagString("bad")); tag.setTag("Members", wrong);
        assertThrows(IllegalArgumentException.class, () -> ConvoyActor.read(tag));
        NBTTagCompound oversized = sample().write(); oversized.setInteger("Units", 129);
        assertThrows(IllegalArgumentException.class, () -> ConvoyActor.read(oversized));
        NBTTagCompound duplicate = sample().write(); NBTTagList members = duplicate.getTagList("Members", 10); members.appendTag(members.getCompoundTagAt(0).copy());
        assertThrows(IllegalArgumentException.class, () -> ConvoyActor.read(duplicate));
    }
}

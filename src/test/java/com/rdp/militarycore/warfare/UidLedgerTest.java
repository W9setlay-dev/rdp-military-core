package com.rdp.militarycore.warfare;

import com.google.gson.JsonParser;
import com.rdp.militarycore.warfare.uid.*;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class UidLedgerTest {
    private final UUID sensor = new UUID(1, 1), site = new UUID(2, 2), target = new UUID(3, 3), op = new UUID(4, 4);
    private UidLedger fresh() {
        UidLedger ledger = new UidLedger("test"); ledger.commission(sensor, site, "rdp:rduc", 0, new BlockPos(10, 64, 10), 2, 0); return ledger;
    }
    private UidLedger reserved() { UidLedger ledger = fresh(); ledger.reserve(op, sensor, target, new BlockPos(20, 40, 20), 100, UidPolicy.defaults()); return ledger; }
    @Test public void commissioningCannotReplenishOrRelocateStock() {
        UidLedger ledger = reserved(); assertFalse(ledger.commission(sensor, site, "rdp:rduc", 0, new BlockPos(10, 64, 10), 8, 200));
        assertEquals(1, ledger.sensor(sensor).getInteger("Drills"));
        try { ledger.commission(sensor, site, "rdp:rduc", 0, BlockPos.ORIGIN, 2, 200); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void reservationAndIdentitySurviveColdNbtRoundTrip() {
        UidLedger original = reserved(), reopened = new UidLedger("test"); reopened.readFromNBT(original.writeToNBT(new NBTTagCompound()));
        assertEquals(original.operation(op), reopened.operation(op)); assertEquals(1, reopened.sensor(sensor).getInteger("Charges"));
        try { reopened.reserve(op, sensor, target, BlockPos.ORIGIN, 1000, UidPolicy.defaults()); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void onlyOneActiveUidPerSiteAndCooldownPersists() {
        UidLedger ledger = reserved();
        try { ledger.reserve(UUID.randomUUID(), sensor, target, BlockPos.ORIGIN, 1000, UidPolicy.defaults()); fail(); } catch (IllegalStateException expected) {}
        ledger.state(op, UidLedger.State.CANCELLED, "withdrawn");
        try { ledger.reserve(UUID.randomUUID(), sensor, target, BlockPos.ORIGIN, 200, UidPolicy.defaults()); fail(); } catch (IllegalStateException expected) {}
        ledger.reserve(UUID.randomUUID(), sensor, target, BlockPos.ORIGIN, 700, UidPolicy.defaults()); assertEquals(0, ledger.sensor(sensor).getInteger("Drills"));
    }
    @Test public void stockExhaustionAndCancellationNeverRefund() {
        UidLedger ledger = reserved(); ledger.state(op, UidLedger.State.CANCELLED, "test");
        UUID second = UUID.randomUUID(); ledger.reserve(second, sensor, target, BlockPos.ORIGIN, 700, UidPolicy.defaults()); ledger.state(second, UidLedger.State.FAILED, "destroyed");
        try { ledger.reserve(UUID.randomUUID(), sensor, target, BlockPos.ORIGIN, 1400, UidPolicy.defaults()); fail(); } catch (IllegalStateException expected) {}
        assertEquals(0, ledger.sensor(sensor).getInteger("Charges"));
    }
    @Test public void mutatedTargetAndCrossDimensionOperationAreRejected() {
        UidLedger ledger = reserved(); NBTTagCompound row = ledger.operation(op); row.setUniqueId("Target", UUID.randomUUID());
        try { ledger.update(row); fail(); } catch (IllegalArgumentException expected) {}
        row = ledger.operation(op); row.setInteger("Dimension", -1);
        try { ledger.update(row); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void terminalAndInterruptedEffectsCannotReplay() {
        UidLedger ledger = reserved(); ledger.state(op, UidLedger.State.BURROWING, "launched"); ledger.state(op, UidLedger.State.ARMED, "opening");
        ledger.state(op, UidLedger.State.DETONATING, "intent"); ledger.state(op, UidLedger.State.RECONCILE_NEEDED, "crash");
        try { ledger.state(op, UidLedger.State.BURROWING, "replay"); fail(); } catch (IllegalArgumentException expected) {}
        assertTrue(UidLedger.holds(ledger.operation(op)));
    }
    @Test public void fuseCountdownCannotBeResetOrDischargeBeforeArming() {
        UidLedger ledger = reserved();
        try { ledger.state(op, UidLedger.State.DETONATED, "skip"); fail(); } catch (IllegalArgumentException expected) {}
        NBTTagCompound row = ledger.operation(op); row.setInteger("Fuse", 10); ledger.update(row);
        row.setInteger("Fuse", 40); try { ledger.update(row); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void gettersCannotMutateStockOrOperation() {
        UidLedger ledger = reserved(); ledger.sensor(sensor).setInteger("Drills", 64); ledger.operation(op).setString("State", "DETONATED");
        assertEquals(1, ledger.sensor(sensor).getInteger("Drills")); assertEquals("RESERVED", ledger.operation(op).getString("State"));
    }
    @Test public void malformedNbtIsHeldAndNotOverwritten() {
        NBTTagCompound data = reserved().writeToNBT(new NBTTagCompound()); NBTTagList wrong = new NBTTagList(); wrong.appendTag(new NBTTagString("broken")); data.setTag("Operations", wrong);
        UidLedger ledger = new UidLedger("test"); try { ledger.readFromNBT(data); fail(); } catch (IllegalArgumentException expected) {}
        try { ledger.writeToNBT(new NBTTagCompound()); fail(); } catch (IllegalStateException expected) {}
    }
    @Test public void missingSensorAndDuplicateRecordsAreRejected() {
        NBTTagCompound data = reserved().writeToNBT(new NBTTagCompound()); data.getTagList("Sensors", 10).removeTag(0);
        try { new UidLedger("test").readFromNBT(data); fail(); } catch (IllegalArgumentException expected) {}
        data = reserved().writeToNBT(new NBTTagCompound()); data.getTagList("Sensors", 10).appendTag(data.getTagList("Sensors", 10).getCompoundTagAt(0).copy());
        try { new UidLedger("test").readFromNBT(data); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void restockIsBoundedAndRequiresCommissionedSensor() {
        UidLedger ledger = fresh(); ledger.restock(sensor, 62); assertEquals(64, ledger.sensor(sensor).getInteger("Charges"));
        try { ledger.restock(sensor, 1); fail(); } catch (IllegalArgumentException expected) {}
        try { ledger.restock(UUID.randomUUID(), 1); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void policyAndAnchorDefaultsAreCompatibleAndStrict() {
        assertEquals(48, UidPolicy.defaults().range); assertEquals(40, UidPolicy.defaults().fuse);
        List<UidAnchor> anchors = UidAnchor.parse(new JsonParser().parse("[{\"id\":\"north\",\"offset\":[1,0,2]}]").getAsJsonArray()); assertEquals(2, anchors.get(0).stock);
        for (String bad : Arrays.asList("{\"range\":-1}", "{\"fuse\":2.5}", "{\"extra\":1}"))
            try { new UidPolicy(new JsonParser().parse(bad).getAsJsonObject()); fail(bad); } catch (IllegalArgumentException expected) {}
    }
    @Test public void duplicateAndFractionalAnchorsAreRejected() {
        for (String bad : Arrays.asList("[{\"id\":\"a\",\"offset\":[1,0,2]},{\"id\":\"b\",\"offset\":[1,0,2]}]", "[{\"id\":\"a\",\"offset\":[1.5,0,2]}]"))
            try { UidAnchor.parse(new JsonParser().parse(bad).getAsJsonArray()); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void twoActiveOperationsInOneSiteAreRejectedOnRead() {
        NBTTagCompound data = reserved().writeToNBT(new NBTTagCompound());
        NBTTagCompound duplicate = data.getTagList("Operations", 10).getCompoundTagAt(0).copy();
        duplicate.setUniqueId("Id", UUID.randomUUID()); data.getTagList("Operations", 10).appendTag(duplicate);
        try { new UidLedger("test").readFromNBT(data); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void coldFuseAndTravelProgressArePreservedWithoutTimerRefill() {
        UidLedger ledger = reserved(); ledger.state(op, UidLedger.State.BURROWING, "launched"); ledger.state(op, UidLedger.State.ARMED, "tunnel reached");
        NBTTagCompound row = ledger.operation(op); row.setInteger("Fuse", 17); row.setInteger("Travel", 921); ledger.update(row);
        UidLedger reopened = new UidLedger("test"); reopened.readFromNBT(ledger.writeToNBT(new NBTTagCompound()));
        assertEquals(17, reopened.operation(op).getInteger("Fuse")); assertEquals(921, reopened.operation(op).getInteger("Travel"));
        reopened.state(op, UidLedger.State.DETONATING, "intent"); reopened.state(op, UidLedger.State.DETONATED, "native effect");
        assertFalse(UidLedger.holds(reopened.operation(op)));
        try { reopened.state(op, UidLedger.State.ARMED, "replay"); fail(); } catch (IllegalArgumentException expected) {}
    }
    @Test public void entryGrantDoesNotOverrideHostilityAndExemptPlayersRemainExcluded() {
        assertFalse(UidPolicy.playerThreat(false, false, true));
        assertTrue(UidPolicy.playerThreat(false, false, false));
        assertTrue(UidPolicy.playerThreat(false, true, true));
        assertTrue(UidPolicy.playerThreat(false, true, false));
        assertFalse(UidPolicy.playerThreat(true, true, false));
        assertFalse(UidPolicy.playerThreat(true, false, false));
    }
}

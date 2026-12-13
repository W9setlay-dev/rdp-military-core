package com.rdp.militarycore.testing;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.Assert.*;

public class TestHarnessRecoveryTest {
    @org.junit.Test public void quickCombatRetainsItsExactActorsForCleanupAfterRestart() {
        FactionTests.Run run = new FactionTests.Run(QuickCombatTest.ID, "quick", 10, 1200, null, null, false, 0);
        run.fixtureActors = new java.util.UUID[]{java.util.UUID.randomUUID(), java.util.UUID.randomUUID()};
        run.fixtureDimension = 7;
        run.fixtureVictim = run.fixtureActors[1];
        run.fixtureHealth = 18;
        run.stop = true;
        FactionTests.Run recovered = new FactionTests.Run(run.write());
        org.junit.Assert.assertArrayEquals(run.fixtureActors, recovered.fixtureActors);
        org.junit.Assert.assertEquals(run.fixtureVictim, recovered.fixtureVictim);
        org.junit.Assert.assertEquals(7, recovered.fixtureDimension);
        org.junit.Assert.assertTrue(recovered.stop);
    }
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test public void stoppingAndAttributionSurviveAtomicReopen() throws Exception {
        FactionTests.Run run = run();
        run.operator = UUID.randomUUID();
        run.revision = "abc123";
        run.nativeEvidence = "attributed native receipt";
        run.stop = true;
        run.status = "STOPPING";
        run.observe(12);
        TestJournal journal = new TestJournal(temporary.newFolder().toPath());
        journal.replace(run.write());
        FactionTests.Run reopened = new FactionTests.Run(journal.read());
        assertFalse(reopened.terminal());
        assertTrue(reopened.needsAttention());
        assertTrue(reopened.stop);
        assertEquals(run.operator, reopened.operator);
        assertEquals(run.id, reopened.id);
        assertEquals("abc123", reopened.revision);
        assertEquals(run.nativeEvidence, reopened.nativeEvidence);
        assertEquals(1, reopened.observations.size());
        assertTrue(reopened.report().contains("STOPPING"));
    }

    @Test public void timelineDeduplicatesAndRetainsOnlyLatest128Transitions() {
        FactionTests.Run run = run();
        assertTrue(run.observe(11));
        assertFalse(run.observe(12));
        for (int i = 0; i < 150; i++) { run.step = "step-" + i; run.observe(20 + i); }
        assertEquals(128, run.observations.size());
        assertEquals("step-22", run.observations.get(0).step);
        assertEquals("step-149", new FactionTests.Run(run.write()).observations.get(127).step);
    }

    @Test public void campaignSitesAndOperatorSurviveHistoryReplacement() {
        FactionTests.History history = new FactionTests.History("test");
        history.campaign = true;
        history.boundBy = UUID.randomUUID();
        UUID site = UUID.randomUUID();
        history.areas.put(site, new BlockPos(-17, 301, 90));
        FactionTests.History reopened = new FactionTests.History("test");
        reopened.readFromNBT(history.writeToNBT(new NBTTagCompound()));
        assertTrue(reopened.campaign);
        assertEquals(history.boundBy, reopened.boundBy);
        assertEquals(new BlockPos(-17, 301, 90), reopened.areas.get(site));
        reopened.readFromNBT(new NBTTagCompound());
        assertFalse(reopened.campaign);
        assertTrue(reopened.areas.isEmpty());
    }

    @Test public void incompleteLegacyRunIsRetainedForReconciliation() {
        FactionTests.Run run = new FactionTests.Run("legacy", "manual", 10, 100, null, null, false, 0);
        NBTTagList rows = new NBTTagList(); rows.appendTag(run.write());
        NBTTagCompound snapshot = new NBTTagCompound(); snapshot.setTag("Runs", rows);
        FactionTests.History history = new FactionTests.History("test"); history.readFromNBT(snapshot);
        NBTTagCompound saved = history.writeToNBT(new NBTTagCompound()).getTagList("Runs", 10).getCompoundTagAt(0);
        FactionTests.Run reopened = new FactionTests.Run(saved);
        assertEquals(run.id, reopened.id);
        assertEquals("RECONCILIATION_REQUIRED", reopened.status);
        assertTrue(reopened.needsAttention());
    }

    @Test public void failedJournalCannotAdmitWork() throws Exception {
        Path world = temporary.newFolder().toPath();
        Files.write(world.resolve("data"), new byte[]{1}); // The data directory cannot be created.
        FactionTests.History history = new FactionTests.History("test");
        history.journal = new TestJournal(world);
        try { history.add(run()); fail("Admission must fail before provider dispatch"); }
        catch (net.minecraft.command.CommandException expected) { assertTrue(expected.getMessage().contains("write failed")); }
        assertFalse(history.storageError.isEmpty());
        try { history.flush(); fail("A failed journal must remain closed"); }
        catch (net.minecraft.command.CommandException expected) { assertFalse(history.storageError.isEmpty()); }
    }

    @Test public void truncatedJournalIsNotTreatedAsAnEmptySave() throws Exception {
        Path world = temporary.newFolder().toPath();
        Files.createDirectories(world.resolve("data"));
        Files.write(world.resolve("data/rdp_faction_test_journal.dat"), new byte[]{10, 0});
        try { new TestJournal(world).read(); fail("Corrupt journal must block recovery"); }
        catch (java.io.IOException expected) { /* Explicit read failure. */ }
    }

    @Test public void reconciliationAndCancellationNeverReportPass() {
        FactionTests.Run run = run();
        run.finish("RECONCILIATION_REQUIRED", "Native recovery required", "flight");
        assertTrue(run.terminal());
        assertTrue(run.needsAttention());
        run.finish("CANCELLED", "Stopped", "");
        assertTrue(run.terminal());
        assertFalse(run.needsAttention());
        assertFalse(run.summary().startsWith("PASS"));
    }

    @Test public void futureStateRequiresVisibleReconciliation() {
        NBTTagCompound saved = run().write(); saved.setString("Status", "FUTURE_STATE");
        FactionTests.Run reopened = new FactionTests.Run(saved);
        assertEquals("RECONCILIATION_REQUIRED", reopened.status);
        assertTrue(reopened.needsAttention());
    }

    @Test(expected = IllegalArgumentException.class) public void missingIdentityCannotOverwriteAnotherRun() {
        new FactionTests.Run(new NBTTagCompound());
    }

    @Test(expected = IllegalArgumentException.class) public void newerHistorySchemaFailsClosed() {
        NBTTagCompound saved = new NBTTagCompound(); saved.setInteger("Schema", 3);
        new FactionTests.History("test").readFromNBT(saved);
    }

    private static FactionTests.Run run() {
        return new FactionTests.Run("test-contact", "manual", 10, 100, UUID.randomUUID(), UUID.randomUUID(), false, 0);
    }
}

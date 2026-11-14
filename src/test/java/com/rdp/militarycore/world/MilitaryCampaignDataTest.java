package com.rdp.militarycore.world;

import com.rdp.militarycore.world.MilitaryCampaignData.Faction;
import com.rdp.militarycore.world.MilitaryCampaignData.ReactionResult;
import com.rdp.militarycore.world.MilitaryCampaignData.Standing;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class MilitaryCampaignDataTest {
    @Test
    public void keepsEachStandingAxisIndependentAcrossReload() {
        MilitaryCampaignData data = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
        UUID player = UUID.randomUUID();
        assertEquals(0, data.getStanding(player, Faction.RDUC).trust);
        assertFalse(data.isDirty());

        data.adjustStanding(player, Faction.RDUC, Integer.MAX_VALUE, 5, -1, 30);
        data.adjustStanding(player, Faction.RDUC, Integer.MAX_VALUE, 0, 25, 0);
        data.adjustStanding(player, Faction.CHAOS, -150, 1, 0, 0);
        assertTrue(data.isDirty());
        MilitaryCampaignData restored = reload(data);
        Standing rduc = restored.getStanding(player, Faction.RDUC);
        assertEquals(100, rduc.trust);
        assertEquals(4, rduc.access);
        assertEquals(25, rduc.suspicion);
        assertEquals(30, rduc.obligation);
        assertEquals(-100, restored.getStanding(player, Faction.CHAOS).trust);
        assertEquals(0, restored.getStanding(UUID.randomUUID(), Faction.CHAOS).trust);
        assertFalse(restored.isDirty());
    }

    @Test
    public void recordsOneReactionPerFactionAndCauseAcrossReload() {
        MilitaryCampaignData data = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
        UUID cause = UUID.randomUUID();
        assertEquals(ReactionResult.RECORDED, data.recordReaction(cause, Faction.RDUC, "rdp:repair_relay"));
        assertEquals(ReactionResult.RECORDED,
                data.recordReaction(cause, Faction.FOUNDATION, "rdp:collect_evidence"));
        MilitaryCampaignData restored = reload(data);
        assertEquals(ReactionResult.DUPLICATE,
                restored.recordReaction(cause, Faction.RDUC, "rdp:alternate"));
        assertEquals("rdp:repair_relay", restored.getReaction(cause, Faction.RDUC));
        assertEquals("rdp:collect_evidence", restored.getReaction(cause, Faction.FOUNDATION));
        assertNull(restored.getReaction(cause, Faction.CULTISTS));
        assertFalse(restored.isDirty());
    }

    @Test
    public void fullLedgerRetainsEarlierReplayProtection() {
        MilitaryCampaignData data = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
        for (int i = 0; i < MilitaryCampaignData.MAX_REACTIONS; i++) {
            assertEquals(ReactionResult.RECORDED,
                    data.recordReaction(new UUID(0, i), Faction.RDUC, "rdp:repair_relay"));
        }
        MilitaryCampaignData restored = reload(data);
        assertEquals(ReactionResult.CAPACITY,
                restored.recordReaction(new UUID(1, 0), Faction.RDUC, "rdp:repair_relay"));
        assertEquals(ReactionResult.DUPLICATE,
                restored.recordReaction(new UUID(0, 0), Faction.RDUC, "rdp:repair_relay"));
    }

    @Test
    public void preservesAnUnsupportedSaveAndRefusesWrites() {
        MilitaryCampaignData data = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
        NBTTagCompound future = data.writeToNBT(new NBTTagCompound());
        future.setInteger("SchemaVersion", 2);
        future.setString("FutureData", "preserve me");
        data.readFromNBT(future);
        assertThrows(IllegalStateException.class,
                () -> data.adjustStanding(UUID.randomUUID(), Faction.CHAOS, 1, 0, 0, 0));
        assertEquals(future, data.writeToNBT(new NBTTagCompound()));
        assertFalse(data.isDirty());
    }

    private static MilitaryCampaignData reload(MilitaryCampaignData data) {
        MilitaryCampaignData restored = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
        restored.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        return restored;
    }
}

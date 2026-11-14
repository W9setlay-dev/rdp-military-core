package com.rdp.militarycore.world;

import com.rdp.militarycore.world.MilitaryCampaignData.Faction;
import com.rdp.militarycore.world.MilitaryCampaignData.ReactionResult;
import net.minecraft.nbt.NBTTagCompound;
import net.vas.rdpcore.phenomenon.CausalIncidentRequest;
import net.vas.rdpcore.phenomenon.IncidentRegistry;
import net.vas.rdpcore.phenomenon.InfluenceSource;
import org.junit.Test;

import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CoreIncidentReactionsTest {
    private static final String OWNER = "rdpchunkrewriter";
    private static final String DEFINITION = "rdp:incident/site_unstable";
    private final MilitaryCampaignData data = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
    private final IncidentRegistry incidents = new IncidentRegistry();
    private final InfluenceSource source = new InfluenceSource(
            new UUID(1, 0), 0, 0, 0, 32, "test", "fixture", 1, new double[7]);

    @Test
    public void onlyCompletedMatchingOwnerEntriesProduceReactions() {
        UUID id = admit(DEFINITION, OWNER);
        assertNull(CoreIncidentReactions.record(data, incidents.get(id)));
        assertTrue(incidents.start(id, OWNER, 1));
        assertNull(CoreIncidentReactions.record(data, incidents.get(id)));
        assertFalse(incidents.finish(id, "wrong", IncidentRegistry.Status.COMPLETED, 2, "spoof"));
        assertNull(CoreIncidentReactions.record(data, incidents.get(id)));
        assertTrue(incidents.finish(id, OWNER, IncidentRegistry.Status.FAILED, 2, "blocked revision"));
        assertNull(CoreIncidentReactions.record(data, incidents.get(id)));

        assertNull(CoreIncidentReactions.record(data, complete(DEFINITION, "wrong")));
        assertNull(CoreIncidentReactions.record(data, complete("rdp:incident/other", OWNER)));
        assertFalse(data.isDirty());
    }

    @Test
    public void reconcilesCoreSavedAheadAndDeduplicatesAfterBothReload() {
        UUID cause = complete(DEFINITION, OWNER).request.id;
        IncidentRegistry recoveredCore = IncidentRegistry.read(incidents.write(), 3);
        assertEquals(ReactionResult.RECORDED, CoreIncidentReactions.record(data, recoveredCore.get(cause)));

        MilitaryCampaignData recoveredMilitary = new MilitaryCampaignData(MilitaryCampaignData.DATA_NAME);
        recoveredMilitary.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(ReactionResult.DUPLICATE,
                CoreIncidentReactions.record(recoveredMilitary, recoveredCore.get(cause)));
        assertEquals("rdp:reaction/site_unstable/foundation_assessment",
                recoveredMilitary.getReaction(cause, Faction.FOUNDATION));
        assertEquals("rdp:reaction/site_unstable/rduc_assessment",
                recoveredMilitary.getReaction(cause, Faction.RDUC));
        assertNull(recoveredMilitary.getReaction(cause, Faction.CHAOS));
        assertFalse(recoveredMilitary.isDirty());
    }

    @Test
    public void capacityCannotSplitTwoFactionResponses() {
        for (int i = 0; i < MilitaryCampaignData.MAX_REACTIONS - 1; i++) {
            data.recordReaction(new UUID(0, i), Faction.FOUNDATION, "rdp:existing");
        }
        IncidentRegistry.Entry entry = complete(DEFINITION, OWNER);
        assertEquals(ReactionResult.CAPACITY, CoreIncidentReactions.record(data, entry));
        assertNull(data.getReaction(entry.request.id, Faction.FOUNDATION));
        assertNull(data.getReaction(entry.request.id, Faction.RDUC));
    }

    private UUID admit(String definition, String owner) {
        UUID id = new UUID(2, incidents.getEntries().size());
        CausalIncidentRequest request = new CausalIncidentRequest(id, definition, owner, "test",
                0, 0, 0, false, 20, Collections.singletonList(source.id));
        assertEquals(IncidentRegistry.Admission.ACCEPTED,
                incidents.request(request, Collections.singletonList(source), 0, false));
        return id;
    }

    private IncidentRegistry.Entry complete(String definition, String owner) {
        UUID id = admit(definition, owner);
        assertTrue(incidents.start(id, owner, 1));
        assertTrue(incidents.finish(id, owner, IncidentRegistry.Status.COMPLETED, 2, "test completion"));
        return incidents.get(id);
    }
}

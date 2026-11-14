package com.rdp.militarycore.world;

import com.rdp.militarycore.world.MilitaryCampaignData.Faction;
import com.rdp.militarycore.world.MilitaryCampaignData.ReactionResult;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.vas.rdpcore.api.IncidentCompletedEvent;
import net.vas.rdpcore.config.RDPConfig;
import net.vas.rdpcore.phenomenon.CampaignSavedData;
import net.vas.rdpcore.phenomenon.IncidentRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Projects Core's saved owner outcomes into Military's faction history. */
public final class CoreIncidentReactions {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_campaign");
    private static final String DEFINITION = "rdp:incident/site_unstable";
    private static final String OWNER = "rdpchunkrewriter";
    private static final Map<Faction, String> SITE_RESPONSES;

    static {
        Map<Faction, String> responses = new EnumMap<>(Faction.class);
        responses.put(Faction.FOUNDATION, "rdp:reaction/site_unstable/foundation_assessment");
        responses.put(Faction.RDUC, "rdp:reaction/site_unstable/rduc_assessment");
        SITE_RESPONSES = Collections.unmodifiableMap(responses);
    }

    public static boolean isAvailable() {
        try {
            IncidentCompletedEvent.class.getName();
            return true;
        } catch (NoClassDefFoundError missingEvent) {
            LOGGER.warn("Installed RDP Core has no typed incident completion API");
            return false;
        }
    }

    @SubscribeEvent
    public void onIncidentCompleted(IncidentCompletedEvent event) {
        WorldServer world = event.getWorld();
        CampaignSavedData core = findCoreData(world);
        if (core != null) {
            apply(world, core.getIncidents().get(event.getIncidentId()));
        }
    }

    /** Recovers receipts when Core's saved ledger got ahead of Military's save. */
    public void reconcile(WorldServer world) {
        CampaignSavedData core = findCoreData(world);
        if (core != null) {
            for (IncidentRegistry.Entry entry : core.getIncidents().getEntries()) {
                apply(world, entry);
            }
        }
    }

    private static CampaignSavedData findCoreData(WorldServer world) {
        if (!RDPConfig.ENABLE_V3_CAMPAIGN || world == null
                || !world.getMinecraftServer().isCallingFromMinecraftThread()) {
            return null;
        }
        return CampaignSavedData.find(world);
    }

    private static void apply(WorldServer world, IncidentRegistry.Entry entry) {
        if (!matches(entry)) return;
        try {
            ReactionResult result = record(MilitaryCampaignData.get(world), entry);
            if (result == ReactionResult.CAPACITY) {
                LOGGER.error("Military reaction ledger is full. Unrecorded Core incident {}", entry.request.id);
            }
        } catch (IllegalStateException exception) {
            LOGGER.error("Could not record Military reactions for Core incident {}", entry.request.id, exception);
        }
    }

    private static boolean matches(IncidentRegistry.Entry entry) {
        return entry != null && entry.getStatus() == IncidentRegistry.Status.COMPLETED
                && DEFINITION.equals(entry.request.definition) && OWNER.equals(entry.request.owner);
    }

    static ReactionResult record(MilitaryCampaignData data, IncidentRegistry.Entry entry) {
        return matches(entry) ? data.recordReactions(entry.request.id, SITE_RESPONSES) : null;
    }
}

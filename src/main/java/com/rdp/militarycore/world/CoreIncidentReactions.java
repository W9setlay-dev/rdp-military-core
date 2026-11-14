package com.rdp.militarycore.world;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.world.MilitaryCampaignData.Faction;
import com.rdp.militarycore.world.MilitaryCampaignData.ReactionResult;
import net.minecraft.world.WorldServer;
import net.minecraft.world.World;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.gameevent.TickEvent;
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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.UUID;

/** Projects Core's saved owner outcomes into Military's faction history. */
public final class CoreIncidentReactions {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_campaign");
    private static final String DEFINITION = "rdp:incident/site_unstable";
    private static final String OWNER = "rdpchunkrewriter";
    private static final Map<Faction, String> SITE_RESPONSES;
    private final Map<UUID, Integer> pending = new LinkedHashMap<>();
    private java.lang.reflect.Method rewriterStatus;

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
            observe(world, core.getIncidents().get(event.getIncidentId()));
        }
    }

    /** Recovers receipts when Core's saved ledger got ahead of Military's save. */
    public void reconcile(WorldServer world) {
        CampaignSavedData core = findCoreData(world);
        if (core != null) {
            for (IncidentRegistry.Entry entry : core.getIncidents().getEntries()) {
                observe(world, entry);
            }
        }
    }

    private void observe(WorldServer world, IncidentRegistry.Entry entry) {
        apply(world, entry);
        if (matches(entry) && "old_factory_revision_2".equals(entry.request.rule)) {
            pending.putIfAbsent(entry.request.id, entry.request.dimension);
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (pending.isEmpty() || event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 40 != 0) return;
        WorldServer world = (WorldServer) event.world;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || runtime.isWritePending() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null) return;
        CampaignSavedData core = findCoreData(world);
        if (core == null) return;
        Iterator<Map.Entry<UUID, Integer>> rows = pending.entrySet().iterator();
        while (rows.hasNext()) {
            Map.Entry<UUID, Integer> row = rows.next();
            if (row.getValue() != world.provider.getDimension()) continue;
            UUID incidentId = row.getKey();
            IncidentRegistry.Entry entry = core.getIncidents().get(incidentId);
            if (!matches(entry)) {
                rows.remove();
                return;
            }
            try {
                if (rewriterStatus == null) {
                    rewriterStatus = Class.forName("com.rdp.chunkrewriter.api.AuthoredStructureAPI")
                            .getMethod("status", World.class, UUID.class);
                }
                NBTTagCompound receipt = (NBTTagCompound) rewriterStatus.invoke(null, world, incidentId);
                UUID siteId = factorySite(incidentId, entry.getReason(), receipt);
                if (siteId == null) {
                    rows.remove();
                    return;
                }
                SimulationData.Site site = runtime.data().getSite(siteId);
                if (site != null && site.bounds.dimension == row.getValue()) {
                    long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
                    runtime.submit(() -> runtime.data().applySiteIncident(incidentId, siteId,
                            SimulationData.SiteCondition.DAMAGED, 0, now)).thenAccept(applied -> {
                        pending.remove(incidentId);
                        if (applied) LOGGER.info("Applied old factory owner receipt {} to {}", incidentId, siteId);
                    });
                } else {
                    // Rotate unmatched receipts so a pending claim cannot starve another site.
                    int dimension = row.getValue();
                    rows.remove();
                    pending.put(incidentId, dimension);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                rows.remove();
                LOGGER.error("Could not reconcile old factory incident {}", incidentId, failure);
            }
            return;
        }
    }

    static UUID factorySite(UUID incidentId, String ownerReason, NBTTagCompound receipt) {
        String hash = receipt.getString("receipt");
        if (!"COMPLETE".equals(receipt.getString("status")) || receipt.getInteger("revision") != 2
                || !incidentId.toString().equals(receipt.getString("id")) || !hash.matches("[0-9a-f]{64}")
                || !("Verified owner receipt " + hash).equals(ownerReason)) return null;
        UUID site = UUID.fromString(receipt.getString("facility"));
        UUID revision = UUID.nameUUIDFromBytes((site + ":2").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return incidentId.equals(revision) ? site : null;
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

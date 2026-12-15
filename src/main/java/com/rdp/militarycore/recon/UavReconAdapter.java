package com.rdp.militarycore.recon;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.events.FactionReconReportEvent;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.player.FactionReconReport;
import com.wartec.wartecmod.port.entity.EntityCustomUav;
import com.wartec.wartecmod.port.uav.UavReconReport;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class UavReconAdapter {
    private static final String FACTION_KEY = "RdpReconFaction";

    private UavReconAdapter() {
    }

    public static void onMissionCompleted(EntityCustomUav uav) {
        if (uav == null || uav.world == null || uav.world.isRemote) {
            return;
        }
        FactionCore owner = FactionCore.INSTANCE;
        if (owner != null && owner.getEventScheduler() != null && owner.getEventScheduler().isCounterstrikeRecon(uav)) return;

        NBTTagCompound entityData = uav.getEntityData();
        if (!entityData.hasKey(FACTION_KEY, 8)
                || !entityData.hasKey("RdpReconReporter", 8)
                || !entityData.hasKey("RdpReconReporterName", 8)
                || !entityData.getBoolean("RdpReconSatRecon")
                || entityData.getBoolean("RdpReconPublished")) {
            return;
        }
        UUID ownerId;
        try {
            ownerId = UUID.fromString(entityData.getString("RdpReconReporter"));
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Custom UAV has an invalid recon reporter UUID.", exception);
        }
        String factionId = entityData.getString(FACTION_KEY);
        FactionIds.requireValid(factionId);
        String reporterName = entityData.getString("RdpReconReporterName");
        if (reporterName.trim().isEmpty() || reporterName.length() > 64) {
            throw new IllegalStateException("Custom UAV has an invalid recon reporter name.");
        }
        if (!(uav.world instanceof WorldServer)) {
            throw new IllegalStateException("Custom UAV recon reports require a server WorldServer.");
        }
        UavReconReport source = uav.getReconReport();
        if (source == null || !source.hasDimension()
                || source.getCellCount() == 0 && source.getContactCount() == 0) {
            return;
        }

        List<FactionReconReport.Cell> cells = new ArrayList<>();
        for (UavReconReport.SurveyCell cell : source.getCells()) {
            if (cells.size() >= FactionReconReport.MAX_CELLS) {
                break;
            }
            cells.add(new FactionReconReport.Cell(cell.x, cell.z, cell.height, cell.color));
        }

        List<FactionReconReport.Contact> contacts = Collections.emptyList();
        if (entityData.getBoolean("RdpReconSatRecon")) {
            contacts = new ArrayList<>();
            boolean deepRecon = entityData.getBoolean("RdpReconDeep");
            for (UavReconReport.ReconContact contact : source.getContacts()) {
                if (contacts.size() >= FactionReconReport.MAX_CONTACTS) {
                    break;
                }
                int x = deepRecon ? contact.x : (contact.x >> 4) * 16 + 8;
                int y = deepRecon ? contact.y : 0;
                int z = deepRecon ? contact.z : (contact.z >> 4) * 16 + 8;
                contacts.add(new FactionReconReport.Contact(
                        deepRecon ? contact.uuid : null,
                        contact.name,
                        contact.type,
                        x,
                        y,
                        z,
                        contact.friendly,
                        contact.relation,
                        contact.quality,
                        contact.lastSeen));
            }
        }

        FactionReconReport report = new FactionReconReport(source.getDimension(), source.getUpdatedAt(), cells,
                contacts, entityData.getBoolean("RdpReconTargeting"));
        assert uav.world.getMinecraftServer() != null;
        long createdAt = uav.world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        FactionCore core = FactionCore.INSTANCE;
        if (core == null) {
            throw new IllegalStateException("RDP Military Core is not initialized for UAV recon completion.");
        }
        core.getEventBus().post(new FactionReconReportEvent(factionId, ownerId, reporterName,
                createdAt, report));
        entityData.setBoolean("RdpReconPublished", true);
    }
}

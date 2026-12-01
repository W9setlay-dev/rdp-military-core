package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Objects;
import java.util.UUID;

/** A facility request attached to the authoritative operation journal. */
final class ServiceRequest {
    static final String SOURCE = "military_service";
    static final String TEMPLATE = "facility_request";

    enum Type { SUPPLIES, PERSONNEL, TRANSPORT, MAINTENANCE, CONSTRUCTION, RECOVERY, RESEARCH, ANOMALY, NATIVE_SCENARIO }

    final Type type;
    final String faction;
    final String objective;
    final UUID providerOperation;

    ServiceRequest(Type type, String faction, String objective, UUID providerOperation) {
        this.type = Objects.requireNonNull(type);
        this.faction = FactionIds.requireValid(faction);
        if (objective == null || !objective.matches("[a-z0-9][a-z0-9_./:-]{0,95}")) {
            throw new IllegalArgumentException("Use a bounded gameplay objective ID");
        }
        this.objective = objective;
        this.providerOperation = providerOperation;
    }

    boolean supports(UUID requestingSite, OperationRecord provider) {
        switch (type) {
            case MAINTENANCE:
            case RECOVERY:
                return requestingSite.equals(provider.site) && SiteRepair.ownsOperation(provider.sourceOwner);
            case TRANSPORT:
            case PERSONNEL:
                return provider.aviation != null && requestingSite.equals(provider.aviation.destination)
                        && (type != Type.PERSONNEL || !provider.aviation.passengers.isEmpty());
            default:
                return false;
        }
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Type", type.name());
        tag.setString("Faction", faction);
        tag.setString("Objective", objective);
        if (providerOperation != null) tag.setUniqueId("ProviderOperation", providerOperation);
        return tag;
    }

    static ServiceRequest read(NBTTagCompound tag) {
        UUID provider = (tag.hasKey("ProviderOperationMost") || tag.hasKey("ProviderOperationLeast"))
                ? SimulationData.requireUuid(tag, "ProviderOperation") : null;
        return new ServiceRequest(Type.valueOf(tag.getString("Type")), tag.getString("Faction"),
                tag.getString("Objective"), provider);
    }
}

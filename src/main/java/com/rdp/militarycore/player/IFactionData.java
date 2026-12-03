package com.rdp.militarycore.player;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.INBTSerializable;
import java.util.Map;

public interface IFactionData extends INBTSerializable<NBTTagCompound> {
    String getFactionId();

    void setFactionId(String factionId);

    String getPendingFactionId();

    void applyToFaction(String factionId);

    boolean withdrawFactionApplication();

    boolean approveFactionApplication(String factionId);

    int getReputation(String factionId);

    void setReputation(String factionId, int reputation);

    Map<String, Integer> getReputationSnapshot();

    long getLastReconReportSequence(String factionId);

    void setLastReconReportSequence(String factionId, long sequence);
}

package com.rdp.militarycore.ai.actor;

import com.rdp.militarycore.simulation.SimulationData.AssetState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** AI-specific metadata for a UUID in the authoritative Military asset registry. */
public final class FactionActorRecord {
    private static final int HISTORY_LIMIT = 32;

    public final UUID entity;
    public final SpawnProvenance provenance;
    public final List<Observation> history;
    public final RoutineSchedule schedule;
    public final ActorLoss loss;
    public final boolean siteSquadInitialized;

    public FactionActorRecord(UUID entity, SpawnProvenance provenance, int dimension) {
        this(entity, provenance, Collections.singletonList(new Observation(AssetState.ACTIVE, dimension)), null, null, false);
    }

    private FactionActorRecord(UUID entity, SpawnProvenance provenance, List<Observation> history,
                               RoutineSchedule schedule, ActorLoss loss, boolean siteSquadInitialized) {
        this.entity = Objects.requireNonNull(entity);
        this.provenance = Objects.requireNonNull(provenance);
        this.history = Collections.unmodifiableList(history);
        this.schedule = schedule;
        if (loss != null && history.get(history.size() - 1).state != AssetState.RETIRED) {
            throw new IllegalArgumentException("Loss evidence requires a retired actor");
        }
        this.loss = loss;
        this.siteSquadInitialized = siteSquadInitialized;
    }

    public FactionActorRecord observe(AssetState state, int dimension) {
        return observe(state, dimension, null);
    }

    public FactionActorRecord observe(AssetState state, int dimension, ActorLoss loss) {
        List<Observation> updated = new ArrayList<>(history);
        if (updated.size() == HISTORY_LIMIT) updated.remove(0);
        updated.add(new Observation(state, dimension));
        return new FactionActorRecord(entity, provenance, updated, schedule, loss, siteSquadInitialized);
    }

    public FactionActorRecord withSchedule(RoutineSchedule next) {
        return new FactionActorRecord(entity, provenance, history, next, loss, siteSquadInitialized);
    }

    public FactionActorRecord withSiteSquadInitialized() {
        return siteSquadInitialized ? this : new FactionActorRecord(entity, provenance, history, schedule, loss, true);
    }

    public boolean agreesWith(AssetState state, int dimension) {
        Observation last = history.get(history.size() - 1);
        return last.state == state && last.dimension == dimension;
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Entity", entity);
        tag.setTag("Provenance", provenance.write());
        NBTTagList rows = new NBTTagList();
        for (Observation observation : history) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("State", observation.state.name());
            row.setInteger("Dimension", observation.dimension);
            rows.appendTag(row);
        }
        tag.setTag("History", rows);
        if (schedule != null) tag.setTag("Routine", schedule.write());
        if (loss != null) tag.setTag("Loss", loss.write());
        if (siteSquadInitialized) tag.setBoolean("SiteSquadInitialized", true);
        return tag;
    }

    public static FactionActorRecord read(NBTTagCompound tag) {
        if (!tag.hasUniqueId("Entity") || !tag.hasKey("Provenance", 10) || !tag.hasKey("History", 9)) {
            throw new IllegalArgumentException("Invalid actor record");
        }
        NBTTagList rows = tag.getTagList("History", 10);
        if (rows.tagCount() == 0 || rows.tagCount() > HISTORY_LIMIT) {
            throw new IllegalArgumentException("Invalid actor history length");
        }
        List<Observation> history = new ArrayList<>();
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasKey("Dimension", 3)) throw new IllegalArgumentException("Missing actor dimension");
            AssetState state = AssetState.valueOf(row.getString("State"));
            if ((state != AssetState.ACTIVE && state != AssetState.UNLOADED && state != AssetState.RETIRED)
                    || (!history.isEmpty()
                    && history.get(history.size() - 1).state == AssetState.RETIRED)) {
                throw new IllegalArgumentException("Invalid actor lifecycle");
            }
            history.add(new Observation(state, row.getInteger("Dimension")));
        }
        return new FactionActorRecord(tag.getUniqueId("Entity"),
                SpawnProvenance.read(tag.getCompoundTag("Provenance")), history, tag.hasKey("Routine")
                ? RoutineSchedule.read(tag.getCompoundTag("Routine")) : null,
                tag.hasKey("Loss") ? ActorLoss.read(tag.getCompoundTag("Loss")) : null,
                tag.getBoolean("SiteSquadInitialized"));
    }

    public static final class Observation {
        public final AssetState state;
        public final int dimension;

        private Observation(AssetState state, int dimension) {
            this.state = state;
            this.dimension = dimension;
        }
    }
}

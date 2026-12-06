package com.rdp.militarycore.world;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Server-owned campaign state shared by all dimensions of a single world. */
public final class MilitaryCampaignData extends WorldSavedData {
    public static final String DATA_NAME = "rdp_military_campaign";
    private static final Logger LOGGER = LogManager.getLogger(DATA_NAME);
    private static final int SCHEMA_VERSION = 1;
    static final int MAX_REACTIONS = 16384;

    public enum Faction {
        FOUNDATION("rdp.faction.foundation"),
        RDUC(FactionIds.CAMPAIGN_RDUC),
        CHAOS("rdp.faction.chaos"),
        CULTISTS("rdp.faction.cultists");

        private final String id;

        Faction(String id) {
            this.id = id;
        }

        public String getId() {
            return id;
        }
    }

    public enum ReactionResult {
        RECORDED, DUPLICATE, CAPACITY
    }

    public static final class Standing {
        private static final Standing INITIAL = new Standing(0, 0, 0, 0);
        public final int trust;
        public final int access;
        public final int suspicion;
        public final int obligation;

        private Standing(long trust, long access, long suspicion, long obligation) {
            this.trust = clamp(trust, -100, 100);
            this.access = clamp(access, 0, 4);
            this.suspicion = clamp(suspicion, 0, 100);
            this.obligation = clamp(obligation, 0, 100);
        }

        private static int clamp(long value, int min, int max) {
            return (int) Math.max(min, Math.min(max, value));
        }

        private boolean sameAs(Standing other) {
            return trust == other.trust && access == other.access
                    && suspicion == other.suspicion && obligation == other.obligation;
        }
    }

    private final Map<UUID, EnumMap<Faction, Standing>> players = new LinkedHashMap<>();
    private final Map<UUID, EnumMap<Faction, String>> reactions = new LinkedHashMap<>();
    private int reactionCount;
    private NBTTagCompound unreadable;

    public MilitaryCampaignData(String name) {
        super(name);
    }

    public static MilitaryCampaignData get(WorldServer world) {
        assert world.getMinecraftServer() != null;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Military campaign access requires the server thread");
        }
        WorldServer overworld = world.getMinecraftServer().getWorld(0);
        MapStorage storage = overworld.getPerWorldStorage();
        MilitaryCampaignData data = (MilitaryCampaignData) storage.getOrLoadData(
                MilitaryCampaignData.class, DATA_NAME);
        if (data == null) {
            data = new MilitaryCampaignData(DATA_NAME);
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    public Standing getStanding(UUID player, Faction faction) {
        requireReadable();
        EnumMap<Faction, Standing> standings = players.get(Objects.requireNonNull(player, "player"));
        Objects.requireNonNull(faction, "faction");
        return standings == null ? Standing.INITIAL : standings.getOrDefault(faction, Standing.INITIAL);
    }

    public Standing adjustStanding(UUID player, Faction faction, int trust, int access,
                                   int suspicion, int obligation) {
        Standing prior = getStanding(player, faction);
        Standing next = new Standing((long) prior.trust + trust, (long) prior.access + access,
                (long) prior.suspicion + suspicion, (long) prior.obligation + obligation);
        if (!next.sameAs(prior)) {
            players.computeIfAbsent(player, id -> new EnumMap<>(Faction.class)).put(faction, next);
            markDirty();
        }
        return next;
    }

    /** Stores the faction's chosen reaction as the receipt for this cause. */
    public ReactionResult recordReaction(UUID cause, Faction faction, String reactionId) {
        return recordReactions(cause, Collections.singletonMap(faction, reactionId));
    }

    /** Admits all missing responses together so a capacity limit cannot split an incident. */
    ReactionResult recordReactions(UUID cause, Map<Faction, String> incoming) {
        requireReadable();
        EnumMap<Faction, String> responses = reactions.get(Objects.requireNonNull(cause, "cause"));
        EnumMap<Faction, String> missing = new EnumMap<>(Faction.class);
        for (Map.Entry<Faction, String> response : incoming.entrySet()) {
            Faction faction = Objects.requireNonNull(response.getKey(), "faction");
            String reactionId = FactionIds.requireValid(response.getValue());
            if (reactionId.length() > 128) {
                throw new IllegalArgumentException("Campaign reaction ID exceeds 128 characters");
            }
            if (responses == null || !responses.containsKey(faction)) {
                missing.put(faction, reactionId);
            }
        }
        if (missing.isEmpty()) {
            return ReactionResult.DUPLICATE;
        }
        if (missing.size() > MAX_REACTIONS - reactionCount) {
            return ReactionResult.CAPACITY;
        }
        reactions.computeIfAbsent(cause, id -> new EnumMap<>(Faction.class)).putAll(missing);
        reactionCount += missing.size();
        markDirty();
        return ReactionResult.RECORDED;
    }

    public String getReaction(UUID cause, Faction faction) {
        requireReadable();
        EnumMap<Faction, String> responses = reactions.get(cause);
        return responses == null ? null : responses.get(faction);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (unreadable != null) {
            tag.merge(unreadable);
            return tag;
        }
        tag.setInteger("SchemaVersion", SCHEMA_VERSION);
        NBTTagList playerList = new NBTTagList();
        players.forEach((player, standings) -> {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Player", player);
            standings.forEach((faction, standing) -> {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setInteger("Trust", standing.trust);
                entry.setInteger("Access", standing.access);
                entry.setInteger("Suspicion", standing.suspicion);
                entry.setInteger("Obligation", standing.obligation);
                row.setTag(faction.id, entry);
            });
            playerList.appendTag(row);
        });
        tag.setTag("Players", playerList);
        NBTTagList reactionList = new NBTTagList();
        reactions.forEach((cause, responses) -> {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Cause", cause);
            responses.forEach((faction, reactionId) -> row.setString(faction.id, reactionId));
            reactionList.appendTag(row);
        });
        tag.setTag("Reactions", reactionList);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        try {
            load(tag);
            unreadable = null;
        } catch (IllegalArgumentException exception) {
            unreadable = tag.copy();
            LOGGER.error("Cannot read military campaign state. Preserving the saved data.", exception);
        }
    }

    private void requireReadable() {
        if (unreadable != null) {
            throw new IllegalStateException("Military campaign save requires recovery");
        }
    }

    private void load(NBTTagCompound tag) {
        if (!tag.hasKey("SchemaVersion", Constants.NBT.TAG_INT)
                || tag.getInteger("SchemaVersion") != SCHEMA_VERSION
                || !tag.hasKey("Players", Constants.NBT.TAG_LIST)
                || !tag.hasKey("Reactions", Constants.NBT.TAG_LIST)) {
            throw new IllegalArgumentException("Unsupported military campaign save");
        }
        MilitaryCampaignData loaded = new MilitaryCampaignData(DATA_NAME);
        NBTTagList playerList = readRows(tag, "Players");
        for (int i = 0; i < playerList.tagCount(); i++) {
            NBTTagCompound row = playerList.getCompoundTagAt(i);
            if (!row.hasUniqueId("Player") || loaded.players.containsKey(row.getUniqueId("Player"))) {
                throw new IllegalArgumentException("Invalid military campaign player row");
            }
            UUID player = row.getUniqueId("Player");
            EnumMap<Faction, Standing> standings = new EnumMap<>(Faction.class);
            for (Faction faction : Faction.values()) {
                if (row.hasKey(faction.id, Constants.NBT.TAG_COMPOUND)) {
                    NBTTagCompound entry = row.getCompoundTag(faction.id);
                    standings.put(faction, new Standing(entry.getInteger("Trust"), entry.getInteger("Access"),
                            entry.getInteger("Suspicion"), entry.getInteger("Obligation")));
                }
            }
            loaded.players.put(player, standings);
        }
        NBTTagList reactionList = readRows(tag, "Reactions");
        for (int i = 0; i < reactionList.tagCount(); i++) {
            NBTTagCompound row = reactionList.getCompoundTagAt(i);
            if (!row.hasUniqueId("Cause") || loaded.reactions.containsKey(row.getUniqueId("Cause"))) {
                throw new IllegalArgumentException("Invalid military campaign incident row");
            }
            UUID cause = row.getUniqueId("Cause");
            for (Faction faction : Faction.values()) {
                if (row.hasKey(faction.id, Constants.NBT.TAG_STRING)
                        && loaded.recordReaction(cause, faction, row.getString(faction.id))
                        != ReactionResult.RECORDED) {
                    throw new IllegalArgumentException("Invalid military campaign reaction history");
                }
            }
        }
        players.clear();
        players.putAll(loaded.players);
        reactions.clear();
        reactions.putAll(loaded.reactions);
        reactionCount = loaded.reactionCount;
    }

    private static NBTTagList readRows(NBTTagCompound tag, String key) {
        NBTTagList list = (NBTTagList) tag.getTag(key);
        if (!list.isEmpty() && list.getTagType() != Constants.NBT.TAG_COMPOUND) {
            throw new IllegalArgumentException("Invalid military campaign rows: " + key);
        }
        return list;
    }
}

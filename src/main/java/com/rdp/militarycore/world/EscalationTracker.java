package com.rdp.militarycore.world;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class EscalationTracker extends com.rdp.militarycore.persistence.ValidatedSavedData {
    public static final String DATA_NAME = "rdp_military_core_escalation";
    private static final int SCHEMA_VERSION = 2;
    private static final String VERSION_KEY = "SchemaVersion";
    private static final String OPERATIONS_KEY = "Operations";
    private static final String FACTIONS_KEY = "Factions";
    private static final String CONTACTS_KEY = "Contacts";
    private static final String STAGES_KEY = "UnlockedStages";

    private final Map<UUID, OperationProgress> operations =
            new HashMap<>();
    private final Map<String, FactionProgress> factions =
            new HashMap<>();
    private final Map<Integer, Long> contactsByDimension = new HashMap<Integer, Long>();
    private final Set<Integer> importedDimensions = new HashSet<Integer>();
    private com.rdp.militarycore.warfare.FactionWarPolicy warPolicy = new com.rdp.militarycore.warfare.FactionWarPolicy();

    public synchronized boolean recordFactionAction(String faction, UUID receipt,
            com.rdp.militarycore.warfare.FactionWarPolicy.Action action, long now) {
        boolean changed = warPolicy.action(faction, receipt, action, now); if (changed) markDirty(); return changed;
    }
    public synchronized boolean recordObservedForce(String faction, UUID receipt,
            com.rdp.militarycore.warfare.FactionWarPolicy.Force force, long now) {
        boolean changed = warPolicy.force(faction, receipt, force, now); if (changed) markDirty(); return changed;
    }
    public synchronized int factionTier(String faction) { return warPolicy.tier(FactionIds.requireValid(faction)); }
    public synchronized int factionActionPoints(String faction) { return warPolicy.points(FactionIds.requireValid(faction)); }
    public synchronized Map<com.rdp.militarycore.warfare.FactionWarPolicy.Force, Double> responseWeights(String faction, long now) {
        return warPolicy.responses(FactionIds.requireValid(faction), now);
    }

    public EscalationTracker(String name) {
        super(name);
    }

    public static EscalationTracker get(WorldServer world) {
        Objects.requireNonNull(world, "world");
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Escalation access requires the server thread");
        }
        WorldServer overworld = world.getMinecraftServer().getWorld(0);
        if (overworld == null) throw new IllegalStateException("Overworld is unavailable");
        EscalationTracker tracker = load(overworld, EscalationTracker.class, DATA_NAME, () -> new EscalationTracker(DATA_NAME));
        List<WorldServer> loadedWorlds = new ArrayList<WorldServer>();
        Collections.addAll(loadedWorlds, world.getMinecraftServer().worlds);
        loadedWorlds.sort(Comparator.comparingInt(loaded -> loaded.provider.getDimension()));
        for (WorldServer loaded : loadedWorlds) {
            int dimension = loaded.provider.getDimension();
            if (dimension == 0 || tracker.importedDimensions.contains(dimension)) continue;
            EscalationTracker legacy = (EscalationTracker) loaded.getPerWorldStorage()
                    .getOrLoadData(EscalationTracker.class, DATA_NAME);
            if (legacy != null) legacy.requireReadable();
            tracker.importLegacy(dimension, legacy);
        }
        return tracker;
    }

    /** Existing global reputation wins. Monotone counters merge by maximum to avoid double credit. */
    public synchronized boolean importLegacy(int dimension, EscalationTracker legacy) {
        if (dimension == 0 || importedDimensions.contains(dimension)) return false;
        if (legacy != null && legacy != this) {
            for (Map.Entry<UUID, OperationProgress> entry : legacy.operations.entrySet()) {
                OperationProgress current = operations.get(entry.getKey());
                if (current == null || current.escalation < entry.getValue().escalation) {
                    OperationProgress copy = new OperationProgress();
                    copy.currentPhase = entry.getValue().currentPhase;
                    copy.escalation = entry.getValue().escalation;
                    operations.put(entry.getKey(), copy);
                }
            }
            for (Map.Entry<String, FactionProgress> entry : legacy.factions.entrySet()) {
                FactionProgress source = entry.getValue();
                boolean absent = !factions.containsKey(entry.getKey());
                FactionProgress target = getFactionProgress(entry.getKey());
                if (absent) target.reputation = source.reputation;
                target.assetOperations = Math.max(target.assetOperations, source.assetOperations);
                target.tamperIncidents = Math.max(target.tamperIncidents, source.tamperIncidents);
                target.unlockedStages.addAll(source.unlockedStages);
            }
            legacy.contactsByDimension.forEach((id, count) -> contactsByDimension.merge(id, count, Math::max));
        }
        importedDimensions.add(dimension);
        markDirty();
        return true;
    }

    public synchronized boolean advanceOperation(UUID operationId, String previousPhase,
                                                 String nextPhase) {
        Objects.requireNonNull(operationId, "operationId");
        String previous = requireText(previousPhase, "previousPhase");
        String next = requireText(nextPhase, "nextPhase");
        OperationProgress progress = operations.get(operationId);
        if (progress == null) {
            progress = new OperationProgress();
            operations.put(operationId, progress);
        } else if (next.equals(progress.currentPhase)
                || !previous.equals(progress.currentPhase)) {
            return false;
        }
        progress.currentPhase = next;
        progress.escalation = Math.addExact(progress.escalation, 1);
        markDirty();
        return true;
    }

    public synchronized String getCurrentPhase(UUID operationId) {
        OperationProgress progress = operations.get(Objects.requireNonNull(operationId, "operationId"));
        return progress == null ? null : progress.currentPhase;
    }

    public synchronized int getEscalation(UUID operationId) {
        OperationProgress progress = operations.get(Objects.requireNonNull(operationId, "operationId"));
        return progress == null ? 0 : progress.escalation;
    }

    public synchronized void recordCoordinatedContact(int dimension) {
        Long count = contactsByDimension.get(dimension);
        contactsByDimension.put(dimension, Math.addExact(count == null ? 0L : count.longValue(), 1L));
        markDirty();
    }

    public synchronized long getCoordinatedContactCount(int dimension) {
        Long count = contactsByDimension.get(dimension);
        return count == null ? 0L : count.longValue();
    }

    public synchronized void recordAssetOperation(String factionId) {
        FactionProgress progress = getFactionProgress(factionId);
        progress.assetOperations = Math.addExact(progress.assetOperations, 1);
        markDirty();
    }

    public synchronized int getAssetOperationCount(String factionId) {
        FactionProgress progress = factions.get(FactionIds.requireValid(factionId));
        return progress == null ? 0 : progress.assetOperations;
    }

    public synchronized void recordTamperIncident(String actorFactionId) {
        if (actorFactionId == null) {
            return;
        }
        FactionProgress progress = getFactionProgress(actorFactionId);
        progress.tamperIncidents = Math.addExact(progress.tamperIncidents, 1);
        markDirty();
    }

    public synchronized int getTamperIncidentCount(String factionId) {
        FactionProgress progress = factions.get(FactionIds.requireValid(factionId));
        return progress == null ? 0 : progress.tamperIncidents;
    }

    public synchronized int getReputation(String factionId) {
        FactionProgress progress = factions.get(FactionIds.requireValid(factionId));
        return progress == null ? 0 : progress.reputation;
    }

    public synchronized void setReputation(String factionId, int reputation) {
        getFactionProgress(factionId).reputation = reputation;
        markDirty();
    }

    public synchronized int adjustReputation(String factionId, int delta) {
        FactionProgress progress = getFactionProgress(factionId);
        progress.reputation = Math.addExact(progress.reputation, delta);
        markDirty();
        return progress.reputation;
    }

    public synchronized boolean unlockStage(String factionId, String stage) {
        FactionProgress progress = getFactionProgress(factionId);
        String validStage = requireText(stage, "stage");
        boolean added = progress.unlockedStages.add(validStage);
        if (added) {
            markDirty();
        }
        return added;
    }

    public synchronized List<String> getUnlockedStages(String factionId) {
        FactionProgress progress = factions.get(FactionIds.requireValid(factionId));
        if (progress == null) {
            return Collections.emptyList();
        }
        List<String> stages = new ArrayList<String>(progress.unlockedStages);
        Collections.sort(stages);
        return Collections.unmodifiableList(stages);
    }

    @Override
    protected synchronized void readValidated(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        if (compound.hasKey(VERSION_KEY)
                && compound.getInteger(VERSION_KEY) != 1
                && compound.getInteger(VERSION_KEY) != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported escalation tracker schema version: "
                    + compound.getInteger(VERSION_KEY));
        }

        Map<UUID, OperationProgress> loadedOperations = readOperations(compound);
        Map<String, FactionProgress> loadedFactions = readFactions(compound);
        Map<Integer, Long> loadedContacts = readContacts(compound);
        com.rdp.militarycore.warfare.FactionWarPolicy loadedPolicy = compound.hasKey("WarPolicy")
                ? com.rdp.militarycore.warfare.FactionWarPolicy.read(compound.getCompoundTag("WarPolicy"))
                : new com.rdp.militarycore.warfare.FactionWarPolicy();
        if (compound.hasKey("ImportedDimensions") && !compound.hasKey("ImportedDimensions", 11)) {
            throw new IllegalArgumentException("ImportedDimensions must be an int array");
        }
        Set<Integer> imports = new HashSet<Integer>();
        for (int dimension : compound.getIntArray("ImportedDimensions")) {
            if (dimension == 0 || !imports.add(dimension)) {
                throw new IllegalArgumentException("Invalid imported dimension");
            }
        }
        importedDimensions.clear();
        warPolicy = loadedPolicy;
        importedDimensions.addAll(imports);
        operations.clear();
        operations.putAll(loadedOperations);
        factions.clear();
        factions.putAll(loadedFactions);
        contactsByDimension.clear();
        contactsByDimension.putAll(loadedContacts);
    }

    @Override
    protected synchronized NBTTagCompound writeValidated(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        compound.setInteger(VERSION_KEY, SCHEMA_VERSION);
        compound.setTag("WarPolicy", warPolicy.write());
        compound.setIntArray("ImportedDimensions", importedDimensions.stream().mapToInt(Integer::intValue).sorted().toArray());

        NBTTagList operationList = new NBTTagList();
        List<UUID> operationIds = new ArrayList<UUID>(operations.keySet());
        Collections.sort(operationIds, Comparator.comparing(UUID::toString));
        for (UUID id : operationIds) {
            OperationProgress progress = operations.get(id);
            NBTTagCompound entry = new NBTTagCompound();
            entry.setLong("OperationUUIDMost", id.getMostSignificantBits());
            entry.setLong("OperationUUIDLeast", id.getLeastSignificantBits());
            entry.setString("CurrentPhase", progress.currentPhase);
            entry.setInteger("Escalation", progress.escalation);
            operationList.appendTag(entry);
        }
        compound.setTag(OPERATIONS_KEY, operationList);

        NBTTagList factionList = new NBTTagList();
        List<String> factionIds = new ArrayList<String>(factions.keySet());
        Collections.sort(factionIds);
        for (String id : factionIds) {
            FactionProgress progress = factions.get(id);
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString("FactionId", id);
            entry.setInteger("Reputation", progress.reputation);
            entry.setInteger("AssetOperations", progress.assetOperations);
            entry.setInteger("TamperIncidents", progress.tamperIncidents);
            NBTTagList stages = new NBTTagList();
            List<String> stageNames = new ArrayList<String>(progress.unlockedStages);
            Collections.sort(stageNames);
            for (String stage : stageNames) {
                stages.appendTag(new net.minecraft.nbt.NBTTagString(stage));
            }
            entry.setTag(STAGES_KEY, stages);
            factionList.appendTag(entry);
        }
        compound.setTag(FACTIONS_KEY, factionList);

        NBTTagList contacts = new NBTTagList();
        List<Integer> dimensions = new ArrayList<Integer>(contactsByDimension.keySet());
        Collections.sort(dimensions);
        for (Integer dimension : dimensions) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("Dimension", dimension.intValue());
            entry.setLong("Count", contactsByDimension.get(dimension).longValue());
            contacts.appendTag(entry);
        }
        compound.setTag(CONTACTS_KEY, contacts);
        return compound;
    }

    private FactionProgress getFactionProgress(String factionId) {
        String validId = FactionIds.requireValid(factionId);
        FactionProgress progress = factions.get(validId);
        if (progress == null) {
            progress = new FactionProgress();
            factions.put(validId, progress);
        }
        return progress;
    }

    private static Map<UUID, OperationProgress> readOperations(NBTTagCompound root) {
        Map<UUID, OperationProgress> result = new HashMap<UUID, OperationProgress>();
        NBTTagList list = getList(root, OPERATIONS_KEY);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            requireLong(entry, "OperationUUIDMost");
            requireLong(entry, "OperationUUIDLeast");
            requireString(entry, "CurrentPhase");
            requireInteger(entry, "Escalation");
            int escalation = entry.getInteger("Escalation");
            if (escalation < 1) {
                throw new IllegalArgumentException("Escalation must be positive at entry " + index + ".");
            }
            UUID id = new UUID(entry.getLong("OperationUUIDMost"),
                    entry.getLong("OperationUUIDLeast"));
            OperationProgress progress = new OperationProgress();
            progress.currentPhase = requireText(entry.getString("CurrentPhase"), "CurrentPhase");
            progress.escalation = escalation;
            if (result.put(id, progress) != null) {
                throw new IllegalArgumentException("Duplicate operation at NBT entry " + index + ".");
            }
        }
        return result;
    }

    private static Map<String, FactionProgress> readFactions(NBTTagCompound root) {
        Map<String, FactionProgress> result = new HashMap<String, FactionProgress>();
        NBTTagList list = getList(root, FACTIONS_KEY);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            String id = FactionIds.requireValid(requireString(entry, "FactionId"));
            requireInteger(entry, "Reputation");
            requireInteger(entry, "AssetOperations");
            requireInteger(entry, "TamperIncidents");
            FactionProgress progress = new FactionProgress();
            progress.reputation = entry.getInteger("Reputation");
            progress.assetOperations = requireNonNegative(entry.getInteger("AssetOperations"),
                    "AssetOperations", index);
            progress.tamperIncidents = requireNonNegative(entry.getInteger("TamperIncidents"),
                    "TamperIncidents", index);
            if (entry.hasKey(STAGES_KEY) && !entry.hasKey(STAGES_KEY, 9)) {
                throw new IllegalArgumentException(STAGES_KEY + " must be an NBT list.");
            }
            NBTTagList stages = entry.getTagList(STAGES_KEY, 8);
            for (int stageIndex = 0; stageIndex < stages.tagCount(); stageIndex++) {
                String stage = requireText(stages.getStringTagAt(stageIndex), "stage");
                if (!progress.unlockedStages.add(stage)) {
                    throw new IllegalArgumentException("Duplicate stage at NBT entry " + index + ".");
                }
            }
            if (result.put(id, progress) != null) {
                throw new IllegalArgumentException("Duplicate faction at NBT entry " + index + ".");
            }
        }
        return result;
    }

    private static Map<Integer, Long> readContacts(NBTTagCompound root) {
        Map<Integer, Long> result = new HashMap<Integer, Long>();
        NBTTagList list = getList(root, CONTACTS_KEY);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            requireInteger(entry, "Dimension");
            requireLong(entry, "Count");
            long count = entry.getLong("Count");
            if (count < 0L || result.put(entry.getInteger("Dimension"), count) != null) {
                throw new IllegalArgumentException("Invalid or duplicate contact count at entry " + index + ".");
            }
        }
        return result;
    }

    private static NBTTagList getList(NBTTagCompound root, String key) {
        if (!root.hasKey(key)) {
            return new NBTTagList();
        }
        if (!root.hasKey(key, 9)) {
            throw new IllegalArgumentException(key + " must be an NBT list.");
        }
        return root.getTagList(key, 10);
    }

    private static String requireString(NBTTagCompound compound, String key) {
        if (!compound.hasKey(key, 8)) {
            throw new IllegalArgumentException("Missing string tag " + key + ".");
        }
        return compound.getString(key);
    }

    private static void requireInteger(NBTTagCompound compound, String key) {
        if (!compound.hasKey(key, 3)) {
            throw new IllegalArgumentException("Missing integer tag " + key + ".");
        }
    }

    private static void requireLong(NBTTagCompound compound, String key) {
        if (!compound.hasKey(key, 4)) {
            throw new IllegalArgumentException("Missing long tag " + key + ".");
        }
    }

    private static int requireNonNegative(int value, String field, int index) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must not be negative at entry " + index + ".");
        }
        return value;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }

    private static final class OperationProgress {
        private String currentPhase;
        private int escalation;
    }

    private static final class FactionProgress {
        private int reputation;
        private int assetOperations;
        private int tamperIncidents;
        private final Set<String> unlockedStages = new HashSet<String>();
    }
}

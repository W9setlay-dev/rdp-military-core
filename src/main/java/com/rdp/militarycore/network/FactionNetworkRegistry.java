package com.rdp.militarycore.network;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.entity.Entity;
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

public final class FactionNetworkRegistry extends WorldSavedData {
    public static final String DATA_NAME = "rdp_military_core_networks";
    private static final int SCHEMA_VERSION = 1;
    private static final String VERSION_KEY = "SchemaVersion";
    private static final String NETWORKS_KEY = "Networks";

    private final Map<UUID, NetworkRecord> networks = new HashMap<UUID, NetworkRecord>();
    private transient Integer boundDimension;

    public FactionNetworkRegistry(String name) {
        super(name);
    }

    public static FactionNetworkRegistry get(WorldServer world) {
        Objects.requireNonNull(world, "world");
        MapStorage storage = world.getPerWorldStorage();
        FactionNetworkRegistry registry = (FactionNetworkRegistry) storage.getOrLoadData(
                FactionNetworkRegistry.class, DATA_NAME);
        if (registry == null) {
            registry = new FactionNetworkRegistry(DATA_NAME);
            storage.setData(DATA_NAME, registry);
        }
        registry.bindToDimension(world.provider.getDimension());
        return registry;
    }

    public void registerNetwork(WorldServer world, UUID networkId, String factionId,
                                List<FactionNetworkNode> definitions,
                                List<FactionNetworkLink> links,
                                List<Entity> entities) {
        requireBoundWorld(world);
        Objects.requireNonNull(networkId, "networkId");
        String owner = FactionIds.requireValid(factionId);
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(links, "links");
        Objects.requireNonNull(entities, "entities");
        if (definitions.size() != entities.size() || definitions.isEmpty()) {
            throw new IllegalArgumentException("Network definitions and spawned entities must match.");
        }
        if (networks.containsKey(networkId)) {
            throw new IllegalArgumentException("Network ID is already registered: " + networkId);
        }

        Map<String, NodeRecord> nodes = new HashMap<String, NodeRecord>();
        Set<UUID> entityIds = new HashSet<UUID>();
        for (int index = 0; index < definitions.size(); index++) {
            FactionNetworkNode definition =
                    Objects.requireNonNull(definitions.get(index), "network node definition");
            Entity entity = Objects.requireNonNull(entities.get(index), "network entity");
            if (entity.world != world || entity.isDead) {
                throw new IllegalArgumentException("Network entities must be live in the supplied world.");
            }
            UUID entityId = entity.getUniqueID();
            if (!entityIds.add(entityId) || isEntityRegistered(entityId)) {
                throw new IllegalArgumentException("Entity is already assigned to a network: " + entityId);
            }
            NodeRecord node = new NodeRecord(definition.getId(), definition.getRole(), entityId, definition.getCoverageBlocks());
            if (nodes.put(node.id, node) != null) {
                throw new IllegalArgumentException("Duplicate network node ID: " + node.id);
            }
        }

        Set<EdgeRecord> edges = new HashSet<EdgeRecord>();
        for (FactionNetworkLink link : links) {
            Objects.requireNonNull(link, "network link");
            if (!nodes.containsKey(link.getFrom()) || !nodes.containsKey(link.getTo())) {
                throw new IllegalArgumentException("Network link references an unknown node.");
            }
            EdgeRecord edge = new EdgeRecord(link.getFrom(), link.getTo());
            if (!edges.add(edge)) {
                throw new IllegalArgumentException("Duplicate network link: "
                        + edge.from + " -> " + edge.to);
            }
        }

        networks.put(networkId, new NetworkRecord(networkId, world.provider.getDimension(),
                owner, nodes, edges));
        markDirty();
    }

    public List<NetworkSnapshot> getNetworks() {
        List<NetworkSnapshot> snapshots = new ArrayList<>();
        networks.values().forEach(network -> snapshots.add(new NetworkSnapshot(network)));
        snapshots.sort(Comparator.comparing(NetworkSnapshot::getId));
        return Collections.unmodifiableList(snapshots);
    }

    public NetworkSnapshot getNetwork(UUID networkId) {
        NetworkRecord network = networks.get(Objects.requireNonNull(networkId, "networkId"));
        return network == null ? null : new NetworkSnapshot(network);
    }

    public NetworkSnapshot getNetworkForEntity(UUID entityId) {
        Objects.requireNonNull(entityId, "entityId");
        for (NetworkRecord network : networks.values()) {
            for (NodeRecord node : network.nodes.values()) {
                if (node.entityId.equals(entityId)) {
                    return new NetworkSnapshot(network);
                }
            }
        }
        return null;
    }

    public boolean areNodesLinked(UUID networkId, String firstNodeId, String secondNodeId) {
        NetworkRecord network = networks.get(Objects.requireNonNull(networkId, "networkId"));
        if (network == null) {
            return false;
        }
        return network.edges.contains(new EdgeRecord(firstNodeId, secondNodeId));
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        if (!compound.hasKey(VERSION_KEY, 3)
                || compound.getInteger(VERSION_KEY) != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported faction network registry schema version.");
        }
        if (!compound.hasKey(NETWORKS_KEY, 9)) {
            throw new IllegalArgumentException("Faction network registry is missing its Networks list.");
        }

        Map<UUID, NetworkRecord> loaded = new HashMap<UUID, NetworkRecord>();
        Set<UUID> entityIds = new HashSet<UUID>();
        NBTTagList list = compound.getTagList(NETWORKS_KEY, 10);
        for (int index = 0; index < list.tagCount(); index++) {
            NetworkRecord network = readNetwork(list.getCompoundTagAt(index), entityIds);
            if (loaded.put(network.id, network) != null) {
                throw new IllegalArgumentException("Duplicate network ID at NBT entry " + index + ".");
            }
        }
        networks.clear();
        networks.putAll(loaded);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        compound.setInteger(VERSION_KEY, SCHEMA_VERSION);
        NBTTagList list = new NBTTagList();
        List<NetworkRecord> sortedNetworks = new ArrayList<NetworkRecord>(networks.values());
        sortedNetworks.sort(Comparator.comparing(network -> network.id.toString()));
        for (NetworkRecord network : sortedNetworks) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setLong("IdMost", network.id.getMostSignificantBits());
            entry.setLong("IdLeast", network.id.getLeastSignificantBits());
            entry.setInteger("Dimension", network.dimension);
            entry.setString("FactionId", network.factionId);

            NBTTagList nodes = new NBTTagList();
            List<NodeRecord> sortedNodes = new ArrayList<NodeRecord>(network.nodes.values());
            sortedNodes.sort(Comparator.comparing(node -> node.id));
            for (NodeRecord node : sortedNodes) {
                NBTTagCompound nodeTag = new NBTTagCompound();
                nodeTag.setString("Id", node.id);
                nodeTag.setString("Role", node.role.name());
                if (node.coverageBlocks > 0) nodeTag.setInteger("CoverageBlocks", node.coverageBlocks);
                nodeTag.setLong("EntityUUIDMost", node.entityId.getMostSignificantBits());
                nodeTag.setLong("EntityUUIDLeast", node.entityId.getLeastSignificantBits());
                nodes.appendTag(nodeTag);
            }
            entry.setTag("Nodes", nodes);

            NBTTagList links = new NBTTagList();
            List<EdgeRecord> sortedEdges = new ArrayList<EdgeRecord>(network.edges);
            sortedEdges.sort(Comparator.comparing((EdgeRecord edge) -> edge.from)
                    .thenComparing(edge -> edge.to));
            for (EdgeRecord edge : sortedEdges) {
                NBTTagCompound linkTag = new NBTTagCompound();
                linkTag.setString("From", edge.from);
                linkTag.setString("To", edge.to);
                links.appendTag(linkTag);
            }
            entry.setTag("Links", links);
            list.appendTag(entry);
        }
        compound.setTag(NETWORKS_KEY, list);
        return compound;
    }

    private boolean isEntityRegistered(UUID entityId) {
        for (NetworkRecord network : networks.values()) {
            for (NodeRecord node : network.nodes.values()) {
                if (node.entityId.equals(entityId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void bindToDimension(int dimension) {
        if (boundDimension != null && boundDimension.intValue() != dimension) {
            throw new IllegalStateException("Faction network registry is bound to another dimension.");
        }
        for (NetworkRecord network : networks.values()) {
            if (network.dimension != dimension) {
                throw new IllegalStateException(
                        "Faction network data contains an entry for another dimension.");
            }
        }
        boundDimension = dimension;
    }

    private void requireBoundWorld(WorldServer world) {
        Objects.requireNonNull(world, "world");
        int dimension = world.provider.getDimension();
        if (boundDimension == null || boundDimension.intValue() != dimension) {
            throw new IllegalStateException(
                    "Load this registry with FactionNetworkRegistry.get(world) before mutation.");
        }
    }

    private static NetworkRecord readNetwork(NBTTagCompound tag, Set<UUID> allEntityIds) {
        requireLong(tag, "IdMost");
        requireLong(tag, "IdLeast");
        requireInteger(tag, "Dimension");
        String factionId = FactionIds.requireValid(requireString(tag, "FactionId"));
        UUID networkId = new UUID(tag.getLong("IdMost"), tag.getLong("IdLeast"));
        Map<String, NodeRecord> nodes = new HashMap<String, NodeRecord>();
        if (!tag.hasKey("Nodes", 9)) {
            throw new IllegalArgumentException("Network is missing its Nodes list.");
        }
        NBTTagList nodeList = tag.getTagList("Nodes", 10);
        for (int index = 0; index < nodeList.tagCount(); index++) {
            NBTTagCompound nodeTag = nodeList.getCompoundTagAt(index);
            String id = requireString(nodeTag, "Id");
            FactionNetworkRole role;
            try {
                role = FactionNetworkRole.valueOf(requireString(nodeTag, "Role"));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Unsupported faction network node role.", exception);
            }
            requireLong(nodeTag, "EntityUUIDMost");
            requireLong(nodeTag, "EntityUUIDLeast");
            UUID entityId = new UUID(nodeTag.getLong("EntityUUIDMost"),
                    nodeTag.getLong("EntityUUIDLeast"));
            if (!allEntityIds.add(entityId)) {
                throw new IllegalArgumentException("Duplicate network entity UUID: " + entityId);
            }
            NodeRecord node = new NodeRecord(id, role, entityId, nodeTag.getInteger("CoverageBlocks"));
            if (nodes.put(id, node) != null) {
                throw new IllegalArgumentException("Duplicate network node ID: " + id);
            }
        }
        if (nodes.isEmpty()) {
            throw new IllegalArgumentException("Faction networks must contain at least one node.");
        }

        if (!tag.hasKey("Links", 9)) {
            throw new IllegalArgumentException("Network is missing its Links list.");
        }
        Set<EdgeRecord> edges = new HashSet<EdgeRecord>();
        NBTTagList linkList = tag.getTagList("Links", 10);
        for (int index = 0; index < linkList.tagCount(); index++) {
            NBTTagCompound linkTag = linkList.getCompoundTagAt(index);
            String from = requireString(linkTag, "From");
            String to = requireString(linkTag, "To");
            if (!nodes.containsKey(from) || !nodes.containsKey(to) || from.equals(to)) {
                throw new IllegalArgumentException("Faction network link references invalid node IDs.");
            }
            if (!edges.add(new EdgeRecord(from, to))) {
                throw new IllegalArgumentException("Duplicate faction network link.");
            }
        }
        return new NetworkRecord(networkId, tag.getInteger("Dimension"), factionId, nodes, edges);
    }

    private static String requireString(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 8) || tag.getString(key).trim().isEmpty()) {
            throw new IllegalArgumentException("Faction network is missing string tag " + key + ".");
        }
        return tag.getString(key);
    }

    private static void requireInteger(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 3)) {
            throw new IllegalArgumentException("Faction network is missing integer tag " + key + ".");
        }
    }

    private static void requireLong(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 4)) {
            throw new IllegalArgumentException("Faction network is missing long tag " + key + ".");
        }
    }

    private static final class NetworkRecord {
        private final UUID id;
        private final int dimension;
        private final String factionId;
        private final Map<String, NodeRecord> nodes;
        private final Set<EdgeRecord> edges;

        private NetworkRecord(UUID id, int dimension, String factionId,
                              Map<String, NodeRecord> nodes, Set<EdgeRecord> edges) {
            this.id = id;
            this.dimension = dimension;
            this.factionId = factionId;
            this.nodes = new HashMap<String, NodeRecord>(nodes);
            this.edges = new HashSet<EdgeRecord>(edges);
        }
    }

    private static final class NodeRecord {
        private final String id;
        private final FactionNetworkRole role;
        private final UUID entityId;

        private final int coverageBlocks;

        private NodeRecord(String id, FactionNetworkRole role, UUID entityId, int coverageBlocks) {
            if (id == null || id.trim().isEmpty()) {
                throw new IllegalArgumentException("Faction network node ID must not be empty.");
            }
            this.id = id;
            this.role = Objects.requireNonNull(role, "role");
            this.entityId = Objects.requireNonNull(entityId, "entityId");
            if (coverageBlocks < 0 || coverageBlocks > 4096) {
                throw new IllegalArgumentException("Invalid faction network coverageBlocks " + coverageBlocks);
            }
            this.coverageBlocks = coverageBlocks;
        }
    }

    private static final class EdgeRecord {
        private final String from;
        private final String to;

        private EdgeRecord(String first, String second) {
            if (first == null || first.trim().isEmpty()
                    || second == null || second.trim().isEmpty() || first.equals(second)) {
                throw new IllegalArgumentException("Invalid faction network link.");
            }
            if (first.compareTo(second) <= 0) {
                this.from = first;
                this.to = second;
            } else {
                this.from = second;
                this.to = first;
            }
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof EdgeRecord)) {
                return false;
            }
            EdgeRecord edge = (EdgeRecord) other;
            return from.equals(edge.from) && to.equals(edge.to);
        }

        @Override
        public int hashCode() {
            return 31 * from.hashCode() + to.hashCode();
        }
    }

    public static final class NetworkSnapshot {
        private final UUID id;
        private final int dimension;
        private final String factionId;
        private final List<NodeSnapshot> nodes;
        private final List<LinkSnapshot> links;

        private NetworkSnapshot(NetworkRecord record) {
            this.id = record.id;
            this.dimension = record.dimension;
            this.factionId = record.factionId;
            List<NodeSnapshot> nodeSnapshots = new ArrayList<NodeSnapshot>();
            for (NodeRecord node : record.nodes.values()) {
                nodeSnapshots.add(new NodeSnapshot(node.id, node.role, node.entityId, node.coverageBlocks));
            }
            nodeSnapshots.sort(Comparator.comparing(NodeSnapshot::getId));
            this.nodes = Collections.unmodifiableList(nodeSnapshots);
            List<LinkSnapshot> linkSnapshots = new ArrayList<LinkSnapshot>();
            for (EdgeRecord edge : record.edges) {
                linkSnapshots.add(new LinkSnapshot(edge.from, edge.to));
            }
            linkSnapshots.sort(Comparator.comparing(LinkSnapshot::getFrom)
                    .thenComparing(LinkSnapshot::getTo));
            this.links = Collections.unmodifiableList(linkSnapshots);
        }

        public UUID getId() {
            return id;
        }

        public int getDimension() {
            return dimension;
        }

        public String getFactionId() {
            return factionId;
        }

        public List<NodeSnapshot> getNodes() {
            return nodes;
        }

        public List<LinkSnapshot> getLinks() {
            return links;
        }
    }

    public static final class NodeSnapshot {
        private final String id;
        private final FactionNetworkRole role;
        private final UUID entityId;

        private final int coverageBlocks;

        private NodeSnapshot(String id, FactionNetworkRole role, UUID entityId, int coverageBlocks) {
            this.id = id;
            this.role = role;
            this.entityId = entityId;
            this.coverageBlocks = coverageBlocks;
        }

        public int getCoverageBlocks() {
            return coverageBlocks;
        }

        public String getId() {
            return id;
        }

        public FactionNetworkRole getRole() {
            return role;
        }

        public UUID getEntityId() {
            return entityId;
        }
    }

    public static final class LinkSnapshot {
        private final String from;
        private final String to;

        private LinkSnapshot(String from, String to) {
            this.from = from;
            this.to = to;
        }

        public String getFrom() {
            return from;
        }

        public String getTo() {
            return to;
        }
    }
}

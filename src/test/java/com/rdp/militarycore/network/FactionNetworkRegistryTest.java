package com.rdp.militarycore.network;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.Test;

import java.util.Objects;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class FactionNetworkRegistryTest {
    @Test
    public void persistsFactionNodeIdentityAndUndirectedLinks() {
        UUID networkId = UUID.fromString("b934fa8a-2c6a-4c95-a2cb-4c24008db49e");
        UUID commandEntity = UUID.fromString("6f11117a-2264-494c-948f-3e583f3c17dd");
        NBTTagCompound sourceData = new NBTTagCompound();
        NBTTagList networks = new NBTTagList();
        networks.appendTag(networkTag(networkId, commandEntity, true));
        sourceData.setInteger("SchemaVersion", 1);
        sourceData.setTag("Networks", networks);

        FactionNetworkRegistry source = new FactionNetworkRegistry(
                FactionNetworkRegistry.DATA_NAME);
        source.readFromNBT(sourceData);
        NBTTagCompound serialized = source.writeToNBT(new NBTTagCompound());
        FactionNetworkRegistry restored = new FactionNetworkRegistry(
                FactionNetworkRegistry.DATA_NAME);
        restored.readFromNBT(serialized);

        FactionNetworkRegistry.NetworkSnapshot network = restored.getNetwork(networkId);
        assertNotNull(network);
        assertEquals("rdp:remnant", network.getFactionId());
        assertEquals(0, network.getDimension());
        assertEquals(3, network.getNodes().size());
        assertEquals(2, network.getLinks().size());
        assertEquals(commandEntity, network.getNodes().get(0).getEntityId());
        assertTrue(restored.areNodesLinked(networkId, "command", "radar"));
        assertTrue(restored.areNodesLinked(networkId, "radar", "command"));
        assertNull(restored.getNetworkForEntity(UUID.randomUUID()));
        assertEquals(networkId,
                Objects.requireNonNull(restored.getNetworkForEntity(commandEntity)).getId());
    }

    @Test
    public void rejectsEntityUuidSharedByDistinctNetworkNodes() {
        UUID networkId = UUID.randomUUID();
        UUID sharedEntityId = UUID.randomUUID();
        NBTTagCompound data = new NBTTagCompound();
        NBTTagList networks = new NBTTagList();
        networks.appendTag(networkTag(networkId, sharedEntityId, false));
        data.setInteger("SchemaVersion", 1);
        data.setTag("Networks", networks);

        FactionNetworkRegistry registry = new FactionNetworkRegistry(
                FactionNetworkRegistry.DATA_NAME);
        try {
            registry.readFromNBT(data);
            fail("One entity cannot be assigned to multiple network nodes.");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Duplicate network entity UUID"));
        }
    }

    private static NBTTagCompound networkTag(UUID networkId, UUID commandEntity,
                                              boolean distinctEntities) {
        NBTTagCompound network = new NBTTagCompound();
        network.setLong("IdMost", networkId.getMostSignificantBits());
        network.setLong("IdLeast", networkId.getLeastSignificantBits());
        network.setInteger("Dimension", 0);
        network.setString("FactionId", "rdp:remnant");
        NBTTagList nodes = new NBTTagList();
        addNode(nodes, "command", FactionNetworkRole.COMMAND_TRUCK,
                commandEntity);
        addNode(nodes, "radar", FactionNetworkRole.S400_RADAR,
                distinctEntities ? UUID.randomUUID() : commandEntity);
        addNode(nodes, "launcher", FactionNetworkRole.MOBILE_AIR_DEFENSE,
                distinctEntities ? UUID.randomUUID() : commandEntity);
        network.setTag("Nodes", nodes);

        NBTTagList links = new NBTTagList();
        addLink(links, "command", "radar");
        addLink(links, "command", "launcher");
        network.setTag("Links", links);
        return network;
    }

    private static void addNode(NBTTagList nodes, String id,
                                FactionNetworkRole role, UUID entityId) {
        NBTTagCompound node = new NBTTagCompound();
        node.setString("Id", id);
        node.setString("Role", role.name());
        node.setLong("EntityUUIDMost", entityId.getMostSignificantBits());
        node.setLong("EntityUUIDLeast", entityId.getLeastSignificantBits());
        nodes.appendTag(node);
    }

    private static void addLink(NBTTagList links, String from, String to) {
        NBTTagCompound link = new NBTTagCompound();
        link.setString("From", from);
        link.setString("To", to);
        links.appendTag(link);
    }
}

package com.rdp.militarycore.claims;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ClaimRegistryPersistenceTest {
    @Test
    public void blockAndEntityClaimsRoundTripWithDimensionScopedIdentity() {
        ClaimRegistry original = new ClaimRegistry(ClaimRegistry.DATA_NAME);
        BlockPos position = new BlockPos(-14, 72, 301);
        UUID entityId = UUID.fromString("0ce9b163-fb11-4f6e-914a-b260a7d41ed7");

        original.putBlockClaim(new ClaimRegistry.BlockClaimKey(-1, position), "rdp:blue");
        original.putBlockClaim(new ClaimRegistry.BlockClaimKey(2, position), "rdp:red");
        original.putBlockClaim(new ClaimRegistry.BlockClaimKey(-1,
                new BlockPos(1, 2, 3)), "rdp:blue");
        original.putEntityClaim(new ClaimRegistry.EntityClaimKey(-1, entityId), "rdp:blue");
        original.putEntityClaim(new ClaimRegistry.EntityClaimKey(2, entityId), "rdp:red");

        NBTTagCompound saved = original.writeToNBT(new NBTTagCompound());
        ClaimRegistry loaded = new ClaimRegistry(ClaimRegistry.DATA_NAME);
        loaded.readFromNBT(saved);

        assertEquals("rdp:blue", loaded.getBlockOwner(-1, position));
        assertEquals("rdp:red", loaded.getBlockOwner(2, position));
        assertEquals("rdp:blue", loaded.getEntityOwner(-1, entityId));
        assertEquals("rdp:red", loaded.getEntityOwner(2, entityId));
        assertNull(loaded.getEntityOwner(0, entityId));
        assertEquals(2, loaded.countBlockClaims(-1, "rdp:blue"));
        assertEquals(0, loaded.countBlockClaims(2, "rdp:blue"));
        assertEquals(1, loaded.countEntityClaims(-1, "rdp:blue"));
        assertEquals(0, loaded.countEntityClaims(2, "rdp:blue"));
        SiteBounds footprint = new SiteBounds(-1, position.down(), position);
        assertTrue(loaded.intersects(footprint));
        assertTrue(loaded.intersectsForeignClaim(footprint, "rdp:red"));
        assertFalse(loaded.intersectsForeignClaim(footprint, "rdp:blue"));
        assertFalse(loaded.intersects(new SiteBounds(0, position.down(), position)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedSchemaVersion() {
        NBTTagCompound saved = new NBTTagCompound();
        saved.setInteger("SchemaVersion", 99);
        new ClaimRegistry(ClaimRegistry.DATA_NAME).readFromNBT(saved);
    }
}

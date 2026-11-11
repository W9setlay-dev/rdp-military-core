package com.rdp.militarycore.projectile;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CoreGuidedProjectileNbtTest {
    @Test
    public void persistsOwnerAndTargetUuids() {
        UUID owner = UUID.fromString("c992c285-a87e-4e0d-9cab-6e197a2b0b8d");
        UUID target = UUID.fromString("4e5f280d-b503-488e-bf0b-1f3b6c8ad48b");
        NBTTagCompound compound = new NBTTagCompound();

        CoreGuidedProjectile.writeUuid(compound, "OwnerMost", "OwnerLeast", owner);
        CoreGuidedProjectile.writeUuid(compound, "TargetMost", "TargetLeast", target);

        assertEquals(owner, CoreGuidedProjectile.readUuid(compound, "OwnerMost", "OwnerLeast"));
        assertEquals(target, CoreGuidedProjectile.readUuid(compound, "TargetMost", "TargetLeast"));
    }

    @Test
    public void ignoresIncompleteUuidData() {
        NBTTagCompound compound = new NBTTagCompound();
        compound.setLong("OwnerMost", 12L);

        assertNull(CoreGuidedProjectile.readUuid(compound, "OwnerMost", "OwnerLeast"));
    }
}

package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import com.wartec.wartecmod.port.garrison.GarrisonData;
import com.wartec.wartecmod.port.garrison.GarrisonRole;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.JobSpawner;

import java.util.UUID;

final class NativeSiteNpc {
    private NativeSiteNpc() {}

    static Entity createCustomNpc(WorldServer world, RcSiteConfig.Slot slot) {
        if (slot.cloneName.isEmpty() || ServerCloneController.Instance == null) return null;
        NBTTagCompound data = ServerCloneController.Instance.getCloneData(null, slot.cloneName, slot.cloneTab);
        if (data == null || !slot.type.equals(data.getString("id"))) return null;
        data = data.copy();
        data.removeTag("UUIDMost");
        data.removeTag("UUIDLeast");
        data.removeTag("ForgeData");
        data.removeTag("Passengers");
        Entity entity = EntityList.createEntityFromNBT(data, world);
        return entity instanceof EntityCustomNpc ? entity : null;
    }

    static boolean validGarrisonRole(String role) {
        if (!WarTechProvider.garrisonVerified()) return false;
        if (role.isEmpty()) return true;
        for (GarrisonRole candidate : GarrisonRole.values()) {
            if (candidate.name().equals(role)) return true;
        }
        return false;
    }

    static boolean matchesGarrison(Entity entity, UUID siteIdentity, String faction, String role) {
        if (!WarTechProvider.garrisonVerified() || !(entity instanceof EntityGarrisonNpc)) return false;
        EntityGarrisonNpc recruit = (EntityGarrisonNpc) entity;
        return siteIdentity.equals(recruit.owner) && faction.equals(recruit.getOwnerTeam())
                && (role.isEmpty() || role.equals(recruit.role().name()));
    }

    static Entity createGarrison(WorldServer world, RcSiteConfig.Slot slot, BlockPos position,
                                 String faction, UUID siteIdentity) {
        if (slot.garrisonRole.isEmpty() || !validGarrisonRole(slot.garrisonRole)) return null;
        EntityGarrisonNpc recruit = new EntityGarrisonNpc(world);
        recruit.recruitIdentity(siteIdentity, faction, position);
        GarrisonRole role = GarrisonRole.valueOf(slot.garrisonRole);
        recruit.career().qualify(role);
        recruit.role(role);
        if (!slot.existingName.isEmpty()) recruit.setCustomNameTag(slot.existingName);
        return GarrisonData.get(world).room(recruit.scope()) ? recruit : null;
    }

    static void observeGarrison(Entity entity) {
        if (WarTechProvider.garrisonVerified() && entity instanceof EntityGarrisonNpc) {
            GarrisonData.get(entity.world).observe((EntityGarrisonNpc) entity);
        }
    }

    static boolean hasSpawner(WorldServer world, SiteBounds bounds) {
        for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
            for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk == null) throw new IllegalStateException("NPC roster requires fully loaded site bounds");
                for (TileEntity tile : chunk.getTileEntityMap().values()) {
                    if (tile.isInvalid() || !bounds.contains(tile.getPos())) continue;
                    String provider = tile.getClass().getName();
                    if (tile instanceof TileEntityMobSpawner || "techguns.tileentities.TGSpawnerTileEnt".equals(provider)
                            || "ivorius.reccomplex.block.legacy.BlockSpawnCommand$TileEntitySpawnCommand".equals(provider)) {
                        return true;
                    }
                }
            }
        }
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("customnpcs")) return false;
        AxisAlignedBB area = new AxisAlignedBB(bounds.min, bounds.max.add(1, 1, 1));
        return world.getEntitiesWithinAABB(EntityNPCInterface.class, area).stream()
                .anyMatch(npc -> !npc.isDead && bounds.contains(npc.getPosition())
                        && npc.advanced.jobInterface instanceof JobSpawner);
    }
}

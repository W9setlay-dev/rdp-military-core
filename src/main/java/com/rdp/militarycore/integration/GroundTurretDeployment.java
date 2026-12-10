package com.rdp.militarycore.integration;

import com.hbm.blocks.turret.TurretSentry;
import com.hbm.tileentity.turret.TileEntityTurretBaseNT;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import com.rdp.militarycore.simulation.TurretDeploymentData;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.Objects;
import java.util.UUID;

/** Places the verified single-block sentry using a nearby enrolled unit's held item. */
public final class GroundTurretDeployment {
    public static final String TAG = "RdpHbmTurretDeployment";
    private static final String UNIT_RECEIPT = "RdpTurretDeploymentReceipt";
    private GroundTurretDeployment() {}

    public static String deploy(WorldServer world, EntityLivingBase unit, BlockPos position, UUID request) {
        SimulationRuntime runtime = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world) || !HbmMissileDefense.verified()
                || !Objects.requireNonNull(world.getMinecraftServer()).isCallingFromMinecraftThread()) throw new IllegalArgumentException("Verified server deployment unavailable");
        SimulationData.Asset asset = runtime.activeAsset(unit);
        if (unit.world != world || !unit.isEntityAlive() || !unit.isAddedToWorld() || !unit.onGround
                || asset == null || asset.owner == null || runtime.data().getActor(asset.id) == null
                || runtime.verifiedActorHash(unit) == null
                || com.rdp.militarycore.ai.adapters.NativeActorProviders.hasCallOfTheHive(unit)
                || unit instanceof net.minecraft.entity.EntityLiving && ((net.minecraft.entity.EntityLiving) unit).isAIDisabled()
                || !groundProvider(runtime, unit, asset.owner)) {
            throw new IllegalArgumentException("Choose a live enrolled native ground unit");
        }
        if (unit.getDistanceSqToCenter(position) > 16
                || (unit.getPosition().getX() >> 4) != (position.getX() >> 4)
                || (unit.getPosition().getZ() >> 4) != (position.getZ() >> 4)) {
            throw new IllegalArgumentException("Unit must be within four blocks in the placement chunk");
        }
        SimulationData.Site home = runtime.data().getSite(asset.siteId);
        if (home == null || !home.owner.equals(asset.owner) || !world.isBlockLoaded(position)
                || !world.isBlockLoaded(position.down())
                || !InterceptionAuthority.protects(runtime, world, home, position)
                || !runtime.permitsClaimFootprint(world, new SiteBounds(unit.dimension, position, position), asset.owner)
                || !StationedDefenseCrew.authorizesAt(world, asset.owner, position)) {
            throw new IllegalArgumentException("Owned loaded airspace and live local crew required");
        }
        TurretDeploymentData data = TurretDeploymentData.get(world);
        NBTTagCompound row = data.find(request);
        NBTTagCompound receipts = unit.getEntityData().getCompoundTag(UNIT_RECEIPT);
        NBTTagCompound receipt = receipts.getCompoundTag(request.toString());
        if (row != null && (!unit.getUniqueID().equals(row.getUniqueId("Actor"))
                || row.getLong("Position") != position.toLong() || !asset.owner.equals(row.getString("Owner")))) {
            throw new IllegalArgumentException("Deployment ID belongs to another request");
        }
        if (row != null && row.getBoolean("Committed")) return matches(world.getTileEntity(position), request)
                ? "Deployment already committed " + request : "Committed deployment turret unavailable " + request;
        if (request.equals(receipt.getUniqueId("Deployment")) && receipt.getBoolean("Spent")) {
            if (row == null || !matches(world.getTileEntity(position), request)) throw new IllegalArgumentException("Spent deployment receipt unavailable");
            data.commit(request);
            return "Deployment reconciled " + request;
        }
        ItemStack held = unit.getHeldItemMainhand();
        if (held.isEmpty() || !(held.getItem() instanceof ItemBlock)
                || !(((ItemBlock) held.getItem()).getBlock() instanceof TurretSentry)) {
            throw new IllegalArgumentException("Unit must hold a native HBM Sentry item");
        }
        Block block = ((ItemBlock) held.getItem()).getBlock();
        if (row == null) {
            if (!world.isAirBlock(position) || !world.isSideSolid(position.down(), EnumFacing.UP)) throw new IllegalArgumentException("Empty space and solid support required");
            UUID registeredSite = runtime.data().getSites().stream().filter(site -> asset.owner.equals(site.owner)
                    && site.bounds.dimension == unit.dimension && site.bounds.contains(position))
                    .map(site -> site.id).findFirst().orElse(null);
            UUID marker = registeredSite == null ? request : registeredSite;
            row = new NBTTagCompound();
            row.setUniqueId("Actor", unit.getUniqueID()); row.setUniqueId("HomeSite", home.id);
            row.setUniqueId("Marker", marker); row.setString("Owner", asset.owner);
            row.setInteger("Dimension", unit.dimension); row.setLong("Position", position.toLong());
            row.setString("Item", held.getItem().getRegistryName().toString());
            row.setInteger("Metadata", held.getMetadata()); row.setInteger("InitialCount", held.getCount());
            row.setBoolean("ClaimOnly", registeredSite == null);
            data.prepare(request, row); row = data.find(request);
            receipt = new NBTTagCompound(); receipt.setUniqueId("Deployment", request);

        }
        if (!row.getString("Item").equals(held.getItem().getRegistryName().toString())
                || row.getInteger("Metadata") != held.getMetadata() || row.getInteger("InitialCount") != held.getCount()) {
            throw new IllegalArgumentException("Held resource changed during deployment");
        }
        TileEntity tile = world.getTileEntity(position);
        if (!matches(tile, request)) {
            if (!world.isAirBlock(position)) throw new IllegalArgumentException("Deployment position occupied");
            IBlockState state = block.getStateForPlacement(world, position, EnumFacing.UP, .5F, 0, .5F,
                    held.getMetadata(), unit, EnumHand.MAIN_HAND);
            if (!world.setBlockState(position, state, 3)) throw new IllegalArgumentException("Native placement denied");
            tile = world.getTileEntity(position);
            if (!(tile instanceof TileEntityTurretBaseNT)) throw new IllegalArgumentException("Native sentry tile missing");
            tile.getTileData().setUniqueId(TAG, request);
            tile.getTileData().setUniqueId("RdpHbmTurretSite", row.getUniqueId("Marker"));
            tile.getTileData().setString("RdpHbmTurretOwner", asset.owner);
            tile.markDirty();
            block.onBlockPlacedBy(world, position, state, unit, held.copy());
        }
        held.shrink(1);
        unit.setHeldItem(EnumHand.MAIN_HAND, held);
        if (unit.getHeldItemMainhand().getCount() != row.getInteger("InitialCount") - 1) {
            throw new IllegalStateException("Native held-item debit could not be verified");
        }
        receipt.setUniqueId("Deployment", request);
        receipt.setBoolean("Spent", true);
        receipts.setTag(request.toString(), receipt);
        unit.getEntityData().setTag(UNIT_RECEIPT, receipts);
        data.commit(request);
        tile.markDirty();
        return "Deployment committed " + request + " at " + position;
    }

    private static boolean matches(TileEntity tile, UUID request) {
        return tile instanceof TileEntityTurretBaseNT && request.equals(tile.getTileData().getUniqueId(TAG));
    }

    /** Pin an explicitly enrolled CustomNPC's native faction before accepting its deployment orders. */
    public static void bindActor(net.minecraft.entity.Entity actor, String owner) {
        if (!(actor instanceof noppes.npcs.entity.EntityNPCInterface)) return;
        noppes.npcs.entity.EntityNPCInterface npc = (noppes.npcs.entity.EntityNPCInterface) actor;
        if (npc.getFaction() == null || npc.isKilled()) return;
        NBTTagCompound binding = new NBTTagCompound();
        binding.setString("Owner", owner);
        binding.setInteger("NativeFaction", npc.getFaction().id);
        actor.getEntityData().setTag("RdpTurretDeploymentActor", binding);
    }
    private static boolean groundProvider(SimulationRuntime runtime, EntityLivingBase unit, String owner) {
        if (unit instanceof com.wartec.wartecmod.port.garrison.EntityGarrisonNpc) return WarTechProvider.garrisonVerified()
                && owner.equals(((com.wartec.wartecmod.port.garrison.EntityGarrisonNpc) unit).getOwnerTeam());
        if (unit instanceof noppes.npcs.entity.EntityNPCInterface) {
            noppes.npcs.entity.EntityNPCInterface npc = (noppes.npcs.entity.EntityNPCInterface) unit;
            NBTTagCompound binding = unit.getEntityData().getCompoundTag("RdpTurretDeploymentActor");
            return runtime.isVerifiedCustomNpc(unit) && !npc.isKilled() && npc.ais != null && !npc.ais.aiDisabled
                    && npc.getFaction() != null && owner.equals(binding.getString("Owner"))
                    && binding.hasKey("NativeFaction", 3) && npc.getFaction().id == binding.getInteger("NativeFaction");
        }
        if (!(unit instanceof techguns.entities.npcs.ITGSpawnerNPC)) return false;
        techguns.capabilities.TGSpawnerNPCData data = techguns.capabilities.TGSpawnerNPCData.get((techguns.entities.npcs.ITGSpawnerNPC) unit);
        return data != null && data.hasSpawner();
    }
}

package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/** Faction targeting for authored HBM turrets and exact native turret block claims. */
public final class HbmStructureTurrets {
    private static final String SITE = "RdpHbmTurretSite";

    private HbmStructureTurrets() {}

    public static void registerAirTargets() {
        HbmAirTargetRegistration.register();
    }

    static void enroll(WorldServer world, BlockPos position, UUID id) {
        if (!world.isBlockLoaded(position)) return;
        TileEntity tile = world.getTileEntity(position);
        if (tile instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT
                && !tile.isInvalid() && !tile.getTileData().hasUniqueId(SITE)
                && !tile.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) {
            tile.getTileData().setUniqueId(SITE, id);
            tile.markDirty();
        }
    }

    /** Enrolls exact HBM turret tiles that are already inside a military faction-owned site footprint. */
    public static int enrollLoadedFactionTurrets(WorldServer world) {
        if (world == null || world.isRemote || FactionCore.INSTANCE == null
                || !net.minecraftforge.fml.common.Loader.isModLoaded("hbm")) return 0;
        net.minecraft.server.MinecraftServer server = world.getMinecraftServer();
        if (server == null || !server.isCallingFromMinecraftThread()) return 0;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.belongsToServer(world) || !runtime.isLoaded()
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return 0;

        int enrolled = 0;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (!(tile instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT)
                    || tile.isInvalid() || tile.getWorld() != world
                    || tile.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) continue;
            SimulationData.Site owner = runtime.data().findSite(world.provider.getDimension(), tile.getPos());
            if (!ownsFactionStructure(owner)) continue;
            UUID existing = tile.getTileData().hasUniqueId(SITE)
                    ? tile.getTileData().getUniqueId(SITE) : null;
            if (existing != null && !existing.equals(owner.id)) continue;
            if (existing == null) {
                enroll(world, tile.getPos(), owner.id);
                enrolled++;
            }
        }
        return enrolled;
    }

    static boolean ownsFactionStructure(SimulationData.Site site) {
        if (site == null || site.owner == null) return false;
        return "rdp:rduc".equals(site.owner)
                || "rdp:chaos_insurgency".equals(site.owner)
                || "rdp:local_military_group".equals(site.owner);
    }

    public static boolean deniesInteraction(WorldServer world, BlockPos position,
                                            net.minecraft.entity.player.EntityPlayer player) {
        if (!world.isBlockLoaded(position)) return false;
        net.minecraft.block.Block block = world.getBlockState(position).getBlock();
        TileEntity tile = block instanceof com.hbm.blocks.BlockDummyable
                ? ((com.hbm.blocks.BlockDummyable) block).findCoreTE(world, position)
                : world.getTileEntity(position);
        return tile instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT && !permitsControl(tile, player);
    }
    /** Managed turrets fail closed when their ownership or player membership cannot be resolved. */
    public static boolean permitsControl(TileEntity turret, net.minecraft.entity.player.EntityPlayer player) {
        if (turret == null || !turret.getTileData().hasUniqueId(SITE)) return true;
        if (!(turret.getWorld() instanceof WorldServer)
                || !(player instanceof net.minecraft.entity.player.EntityPlayerMP)
                || player instanceof net.minecraftforge.common.util.FakePlayer
                || player.world != turret.getWorld() || !player.isEntityAlive() || player.isSpectator()) return false;
        WorldServer world = (WorldServer) turret.getWorld();
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()
                || ((net.minecraft.entity.player.EntityPlayerMP) player).connection == null
                || world.getMinecraftServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) != player) return false;
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.belongsToServer(world) || !runtime.isLoaded()
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return false;
        if (turret.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) {
            String owner = deployedOwner(turret, runtime, world);
            if (owner == null || com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY == null) return false;
            com.rdp.militarycore.player.IFactionData member = player.getCapability(
                    com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY, null);
            return member != null && owner.equals(member.getFactionId());
        }
        SimulationData.Site site = runtime.data().getSite(turret.getTileData().getUniqueId(SITE));
        if (site == null || site.bounds.dimension != world.provider.getDimension()
                || !site.bounds.contains(turret.getPos())) return false;
        if (com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY == null) return false;
        com.rdp.militarycore.player.IFactionData membership = player.getCapability(
                com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY, null);
        return membership != null && site.owner.equals(membership.getFactionId());
    }
    public static boolean permitsFire(TileEntity turret) {
        if (!turret.getTileData().hasUniqueId(SITE)) return true;
        if (!(turret.getWorld() instanceof WorldServer) || FactionCore.INSTANCE == null) return false;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded()) return false;
        if (turret.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) {
            WorldServer world = (WorldServer) turret.getWorld();
            String owner = deployedOwner(turret, runtime, world);
            return owner != null && StationedDefenseCrew.authorizesAt(world, owner, turret.getPos());
        }
        SimulationData.Site site = runtime.data().getSite(turret.getTileData().getUniqueId(SITE));
        return site != null && site.bounds.contains(turret.getPos())
                && StationedDefenseCrew.authorizes((WorldServer) turret.getWorld(), site, null);
    }
    private static String deployedOwner(TileEntity turret, SimulationRuntime runtime, WorldServer world) {
        if (!turret.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) return null;
        net.minecraft.nbt.NBTTagCompound row = com.rdp.militarycore.simulation.TurretDeploymentData.get(world)
                .find(turret.getTileData().getUniqueId(GroundTurretDeployment.TAG));
        if (row == null || !row.getBoolean("Committed") || row.getLong("Position") != turret.getPos().toLong()
                || row.getInteger("Dimension") != world.provider.getDimension()) return null;
        String owner = row.getString("Owner");
        if (!owner.equals(turret.getTileData().getString("RdpHbmTurretOwner"))
                || !runtime.permitsClaimFootprint(world, new com.rdp.militarycore.simulation.SiteBounds(
                        world.provider.getDimension(), turret.getPos(), turret.getPos()), owner)) return null;
        if (row.getBoolean("ClaimOnly")) return owner.equals(runtime.territoryOwner(world, turret.getPos())) ? owner : null;
        SimulationData.Site site = runtime.data().getSite(row.getUniqueId("Marker"));
        return site != null && owner.equals(site.owner) && site.bounds.contains(turret.getPos()) ? owner : null;
    }
    /** Ordinary player-built turrets keep their native policy; managed assets use faction authority. */
    public static boolean permitsTarget(TileEntity turret, Entity target) {
        if (!turret.getTileData().hasUniqueId(SITE)) return !friendly(turret, target);
        if (!(turret.getWorld() instanceof WorldServer) || target == null || target.isDead
                || !target.isEntityAlive() || !target.isAddedToWorld() || target.world != turret.getWorld()
                || target instanceof com.norwood.mcheli.aircraft.MCH_EntityAircraft
                    && ((com.norwood.mcheli.aircraft.MCH_EntityAircraft) target).isDestroyed()
                || !permitsFire(turret) || FactionCore.INSTANCE == null) return false;
        WorldServer world = (WorldServer) turret.getWorld();
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        SimulationData.Site site;
        if (turret.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) {
            net.minecraft.nbt.NBTTagCompound deployment = com.rdp.militarycore.simulation.TurretDeploymentData.get(world)
                    .find(turret.getTileData().getUniqueId(GroundTurretDeployment.TAG));
            site = deployment == null ? null : runtime.data().getSite(deployment.getUniqueId("HomeSite"));
            if (site == null || !site.owner.equals(deployedOwner(turret, runtime, world))) return false;
        } else site = runtime.data().getSite(turret.getTileData().getUniqueId(SITE));
        if (site == null || !InterceptionAuthority.protects(runtime, world, site, target.getPosition())
                || !SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(), site.owner, target)
                || friendly(turret, target) || WarTechProvider.hasDefenseReservation(target)
                || HbmMissileDefense.hasActiveInterceptor(world, target, site.owner)
                || McHeliInterceptorCombat.reserved(target)) return false;
        if (target instanceof net.minecraft.entity.player.EntityPlayer
                && !SiteCombat.permitsPlayerEngagement(FactionCore.INSTANCE, world, site, target)) return false;
        return !McHeliVehicleProvider.radarInvisible(target)
                || StationedDefenseCrew.visualAuthorizes(world, site, target, null);
    }
    public static boolean friendly(TileEntity turret, Entity target) {
        if (target == null || !(turret.getWorld() instanceof WorldServer) || target.world != turret.getWorld()) return false;
        WorldServer world = (WorldServer) turret.getWorld();
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.belongsToServer(world) || !runtime.isLoaded()
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return false;
        int dimension = world.provider.getDimension();
        SimulationData.Site site = turret.getTileData().hasUniqueId(SITE)
                ? runtime.data().getSite(turret.getTileData().getUniqueId(SITE)) : null;
        String owner = site != null && site.bounds.dimension == dimension && site.bounds.contains(turret.getPos())
                ? site.owner : ClaimRegistry.get(world).getBlockOwner(dimension, turret.getPos());
        if (turret.getTileData().hasUniqueId(GroundTurretDeployment.TAG)) owner = deployedOwner(turret, runtime, world);
        if (owner == null) return false;
        if (target instanceof net.minecraft.entity.player.EntityPlayer
                && com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY != null) {
            com.rdp.militarycore.player.IFactionData membership = target.getCapability(
                    com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY, null);
            String playerFaction = membership == null ? null : membership.getFactionId();
            if (playerFaction != null && !playerFaction.isEmpty() && core.getRelation(owner, playerFaction)
                    == com.rdp.militarycore.faction.FactionRelation.ALLIED) return true;
        }
        ResourceLocation affiliation = core.getEntityFaction(target);
        return affiliation != null && core.getRelation(owner, affiliation.toString())
                == com.rdp.militarycore.faction.FactionRelation.ALLIED;
    }
}

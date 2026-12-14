package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;
import java.util.UUID;

/** Live authority for explicitly enrolled air-defense personnel. */
public final class StationedDefenseCrew {
    public static final String ROLE = "air_defense_crew";
    public static final String MISSILE_LAUNCHER_CREW = "missile_launcher_crew";
    public static final String MISSILE_LAUNCH_CONTROL = "missile_launch_control";
    public static final String FRONTLINE_RIFLEMAN = "frontline_rifleman";
    private static final String BINDING = "RdpAirDefenseCrew";

    private StationedDefenseCrew() {}

    public static void bind(Entity entity, UUID site, String owner, String role) {
        if (!ROLE.equals(role) && !MISSILE_LAUNCHER_CREW.equals(role)
                && !MISSILE_LAUNCH_CONTROL.equals(role) && !FRONTLINE_RIFLEMAN.equals(role)) return;
        boolean garrison = net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod") && entity instanceof EntityGarrisonNpc;
        boolean custom = net.minecraftforge.fml.common.Loader.isModLoaded("customnpcs") && entity instanceof EntityNPCInterface;
        if (!garrison && !custom) {
            throw new IllegalArgumentException("Air-defense crew requires a garrison NPC or CustomNPC");
        }
        NBTTagCompound binding = new NBTTagCompound();
        binding.setUniqueId("Site", site);
        binding.setString("Owner", owner);
        if (custom) {
            EntityNPCInterface npc = (EntityNPCInterface) entity;
            if (npc.getFaction() == null || npc.advanced == null || npc.isKilled()) throw new IllegalArgumentException("Crew is incapacitated");
            binding.setInteger("NativeFaction", npc.getFaction().id);
            binding.setString("NativeRole", npc.advanced.roleInterface == null ? "" : npc.advanced.roleInterface.getClass().getName());
        } else {
            EntityGarrisonNpc npc = (EntityGarrisonNpc) entity;
            if (!owner.equals(npc.getOwnerTeam())) throw new IllegalArgumentException("Crew native faction mismatch");
            binding.setString("NativeRole", npc.role().name());
        }
        entity.getEntityData().setTag(BINDING, binding);
    }

    public static boolean authorizes(WorldServer world, SimulationData.Site site, Entity shooter) {
        return findAuthority(world, site, shooter, actor -> true);
    }

    public static boolean visualAuthorizes(WorldServer world, SimulationData.Site site, Entity target, Entity shooter) {
        if (target == null || target.world != world || target.isDead || !target.isAddedToWorld()) return false;
        return findAuthority(world, site, shooter, actor -> actor.getDistanceSq(target) <= 64 * 64
                && ((EntityLivingBase) actor).canEntityBeSeen(target));
    }

    private static boolean findAuthority(WorldServer world, SimulationData.Site site, Entity shooter,
                                         java.util.function.Predicate<Entity> observation) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (site == null || runtime == null || !runtime.belongsToServer(world) || !runtime.isLoaded()
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null
                || !world.getMinecraftServer().isCallingFromMinecraftThread()) return false;
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            if (!ROLE.equals(asset.role) || !site.owner.equals(asset.owner) || asset.dimension != world.provider.getDimension()) continue;
            SimulationData.Site station = runtime.data().getSite(asset.siteId);
            Entity actor = world.getEntityFromUuid(asset.id);
            if (station == null || !station.owner.equals(asset.owner) || actor == null
                    || !station.bounds.contains(actor.getPosition()) || !ready(runtime, actor, asset, station) || !observation.test(actor)) continue;
            if (site.id.equals(station.id)) return true;
            if (shooter == null) continue;
            for (SimulationData.Asset sensorAsset : runtime.data().getAssets()) {
                if (station.id.equals(sensorAsset.siteId) && site.owner.equals(sensorAsset.owner)) {
                    Entity sensor = world.getEntityFromUuid(sensorAsset.id);
                    if (sensor != null && WarTechProvider.mobileDefenseReadiness(sensor, site.owner, 1, true).coverage > 0
                            && InterceptionAuthority.linked(world, site.owner, sensor, shooter)) return true;
                }
            }
        }
        return false;
    }

    public static boolean authorizesAt(WorldServer world, String owner, net.minecraft.util.math.BlockPos position) {
        SimulationRuntime runtime = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world)
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return false;
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            if (!ROLE.equals(asset.role) || !owner.equals(asset.owner) || asset.dimension != world.provider.getDimension()) continue;
            Entity actor = world.getEntityFromUuid(asset.id);
            SimulationData.Site station = runtime.data().getSite(asset.siteId);
            if (station != null && station.owner.equals(owner) && actor != null
                    && InterceptionAuthority.protects(runtime, world, station, actor.getPosition())
                    && ready(runtime, actor, asset, station)
                    && actor.getDistanceSqToCenter(position) <= 64 * 64) return true;
        }
        return false;
    }

    public static boolean missileCrewReady(WorldServer world, SimulationData.Site site) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (site == null || runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world)
                || !runtime.data().canUseSite(site.id)) return false;
        int operators = 0;
        int controllers = 0;
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            if (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)
                    || asset.dimension != world.provider.getDimension()) continue;
            Entity actor = world.getEntityFromUuid(asset.id);
            if (actor == null || !ready(runtime, actor, asset, site)) continue;
            if (MISSILE_LAUNCHER_CREW.equals(asset.role)) operators++;
            if (MISSILE_LAUNCH_CONTROL.equals(asset.role)) controllers++;
        }
        return operators >= 3 && controllers >= 1;
    }

    public static boolean frontlineRiflemenReady(WorldServer world, SimulationData.Site site) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (site == null || runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world)
                || !runtime.data().canUseSite(site.id)) return false;
        int riflemen = 0;
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            if (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)
                    || asset.dimension != world.provider.getDimension()) continue;
            Entity actor = world.getEntityFromUuid(asset.id);
            if (FRONTLINE_RIFLEMAN.equals(asset.role) && ready(runtime, actor, asset, site)) riflemen++;
        }
        return riflemen >= 3;
    }

    private static boolean ready(SimulationRuntime runtime, Entity actor, SimulationData.Asset asset,
                                 SimulationData.Site station) {
        if (!(actor instanceof EntityLivingBase) || !actor.isEntityAlive() || !actor.isAddedToWorld()
                || runtime.activeAsset(actor) == null
                || NativeActorProviders.hasCallOfTheHive(actor)
                || actor instanceof net.minecraft.entity.EntityLiving
                && ((net.minecraft.entity.EntityLiving) actor).isAIDisabled()) return false;
        FactionActorRecord record = runtime.data().getActor(asset.id);
        if (record == null || record.loss != null) return false;
        try {
            if (actor.world instanceof WorldServer && !com.rdp.militarycore.warfare.PersonnelSavedData.get((WorldServer) actor.world)
                    .ready(actor.getUniqueID(), actor.world.getTotalWorldTime())) return false;
        } catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { return false; }
        NBTTagCompound binding = actor.getEntityData().getCompoundTag(BINDING);
        if (!station.id.equals(binding.getUniqueId("Site")) || !asset.owner.equals(binding.getString("Owner"))) return false;
        if (net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod") && actor instanceof EntityGarrisonNpc) {
            EntityGarrisonNpc npc = (EntityGarrisonNpc) actor;
            return WarTechProvider.garrisonVerified() && asset.owner.equals(npc.getOwnerTeam())
                    && npc.suppressedUntil <= actor.world.getTotalWorldTime()
                    && npc.role().name().equals(binding.getString("NativeRole"));
        }
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("customnpcs") || !(actor instanceof EntityNPCInterface) || !runtime.isVerifiedCustomNpc(actor)) return false;
        EntityNPCInterface npc = (EntityNPCInterface) actor;
        return !npc.isKilled() && npc.ais != null && !npc.ais.aiDisabled
                && npc.advanced != null && npc.getFaction() != null
                && npc.getFaction().id == binding.getInteger("NativeFaction")
                && (npc.advanced.roleInterface == null ? "" : npc.advanced.roleInterface.getClass().getName())
                        .equals(binding.getString("NativeRole"));
    }
}

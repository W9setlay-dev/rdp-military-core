package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.*;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.PersonnelSavedData;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;
import java.util.*;

/** Opt-in boarding of an existing enrolled CustomNPC, with no generated replacement crew. */
public final class CustomNpcCrew {
    private static final String TAG = "RdpCustomCrew";
    private CustomNpcCrew() {}
    public static String board(Entity npcEntity, Entity vehicleEntity, int seatNumber) {
        if (!(npcEntity instanceof EntityNPCInterface) || !(vehicleEntity instanceof MCH_EntityAircraft)
                || !(vehicleEntity.world instanceof WorldServer) || npcEntity.world != vehicleEntity.world) throw new IllegalArgumentException("Choose a loaded CustomNPC and McHeli aircraft in the same world");
        WorldServer world = (WorldServer)vehicleEntity.world; FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !world.getMinecraftServer().isCallingFromMinecraftThread()
                || runtime.isWritePending() || !runtime.isVerifiedCustomNpc(npcEntity)) throw new IllegalArgumentException("Verified server crew provider required");
        SimulationData.Asset crew = runtime.activeAsset(npcEntity), vehicle = runtime.activeAsset(vehicleEntity);
        EntityNPCInterface npc = (EntityNPCInterface)npcEntity; MCH_EntityAircraft aircraft = (MCH_EntityAircraft)vehicleEntity;
        if (crew == null || vehicle == null || !crew.owner.equals(vehicle.owner) || !crew.siteId.equals(vehicle.siteId)
                || runtime.data().getActor(crew.id) == null || runtime.data().getActor(crew.id).loss != null
                || !("pilot".equals(crew.role) || "air_defense_crew".equals(crew.role) || "uav_operator".equals(crew.role))
                || !runtime.data().canUseSite(crew.siteId) || aircraft.isDestroyed() || !aircraft.onGround
                || aircraft.getCurrentThrottle() > .01 || npc.isRiding() || npc.getDistanceSq(aircraft) > 8 * 8
                || npc.getFaction() == null || npc.isKilled() || NativeActorProviders.hasCallOfTheHive(npc)
                || npc.advanced == null || npc.ais == null || npc.ais.aiDisabled
                || !ParkedVehicleAccess.mcheliAssigned(aircraft) || seatNumber < 0 || seatNumber > aircraft.getSeatNum()) throw new IllegalArgumentException("Crew must be available, nearby and share the parked aircraft's operating home site");
        Entity seat = seatNumber == 0 ? aircraft : aircraft.getSeat(seatNumber - 1);
        if (seat == null || seat.isDead || seat.isBeingRidden()) throw new IllegalArgumentException("Native seat unavailable; disembark its existing crew first");
        PersonnelSavedData people = PersonnelSavedData.get(world);
        if (people.find(crew.id) == null) people.enroll(crew.id, crew.owner, crew.siteId, crew.role,
                npc.getName().substring(0, Math.min(128, npc.getName().length())), world.getTotalWorldTime());
        NBTTagCompound career = people.find(crew.id);
        if (!crew.owner.equals(career.getString("Faction")) || !crew.siteId.equals(career.getUniqueId("Site"))
                || !"AVAILABLE".equals(career.getString("State")) || career.getInteger("Fatigue") >= 80) throw new IllegalArgumentException("Crew career is unavailable or belongs to another site");
        NBTTagCompound binding = new NBTTagCompound(); binding.setUniqueId("Aircraft", aircraft.getUniqueID());
        binding.setUniqueId("Site", vehicle.siteId); binding.setString("Faction", vehicle.owner); binding.setInteger("Seat", seatNumber);
        binding.setInteger("NativeFaction", npc.getFaction().id);
        binding.setString("NativeRole", npc.advanced.roleInterface == null ? "" : npc.advanced.roleInterface.getClass().getName());
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        NBTTagCompound before = assignment.copy();
        net.minecraft.nbt.NBTBase oldBinding = npc.getEntityData().getTag(TAG);
        if (oldBinding != null) oldBinding = oldBinding.copy();
        assignment.setBoolean("Crew" + seatNumber, true); assignment.setUniqueId("CustomCrew" + seatNumber, npc.getUniqueID());
        npc.getEntityData().setTag(TAG, binding);
        try { if (!npc.startRiding(seat, true)) throw new IllegalArgumentException("Native boarding rejected"); }
        catch (RuntimeException | LinkageError rejected) {
            for (String key : new String[]{"Crew" + seatNumber, "CustomCrew" + seatNumber + "Most", "CustomCrew" + seatNumber + "Least"}) {
                if (before.hasKey(key)) assignment.setTag(key, before.getTag(key).copy()); else assignment.removeTag(key);
            }
            if (oldBinding == null) npc.getEntityData().removeTag(TAG); else npc.getEntityData().setTag(TAG, oldBinding);
            throw rejected;
        }
        world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData();
        return "CustomNPC crew boarded; entity and career UUID " + crew.id;
    }
    public static boolean permitted(Entity rider, MCH_EntityAircraft aircraft, int seat) {
        if (!(rider instanceof EntityNPCInterface) || rider.world != aircraft.world || !rider.isEntityAlive()
                || !(aircraft.world instanceof WorldServer)) return false;
        FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.isVerifiedCustomNpc(rider) || NativeActorProviders.hasCallOfTheHive(rider)) return false;
        SimulationData.Asset person = runtime.activeAsset(rider), vehicle = runtime.activeAsset(aircraft);
        // Forge restores passenger links before adding either body to the loaded entity table.
        if ((person == null || vehicle == null) && !rider.isAddedToWorld() && !aircraft.isAddedToWorld()) {
            WorldServer world = (WorldServer)aircraft.world;
            Entity otherPerson = world.getEntityFromUuid(rider.getUniqueID()), otherVehicle = world.getEntityFromUuid(aircraft.getUniqueID());
            if (otherPerson != null && otherPerson != rider || otherVehicle != null && otherVehicle != aircraft) return false;
            person = runtime.data().getAsset(rider.getUniqueID()); vehicle = runtime.data().getAsset(aircraft.getUniqueID());
            if (person == null || vehicle == null || !(person.status == SimulationData.AssetState.ACTIVE || person.status == SimulationData.AssetState.UNLOADED)
                    || !(vehicle.status == SimulationData.AssetState.ACTIVE || vehicle.status == SimulationData.AssetState.UNLOADED)
                    || !"customnpcs:customnpc".equals(person.registryId)
                    || !String.valueOf(net.minecraft.entity.EntityList.getKey(aircraft)).equals(vehicle.registryId)) return false;
        }
        if (person == null || vehicle == null || !person.owner.equals(vehicle.owner) || !person.siteId.equals(vehicle.siteId)) return false;
        SimulationData.Site home = runtime.data().getSite(vehicle.siteId);
        if (home == null || !home.owner.equals(vehicle.owner) || !runtime.data().canUseSite(home.id) || !runtime.data().serviceAvailable(home.id)) return false;
        NBTTagCompound binding = rider.getEntityData().getCompoundTag(TAG);
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        EntityNPCInterface npc = (EntityNPCInterface)rider;
        return aircraft.getUniqueID().equals(binding.getUniqueId("Aircraft")) && vehicle.siteId.equals(binding.getUniqueId("Site"))
                && vehicle.owner.equals(binding.getString("Faction")) && binding.getInteger("Seat") == seat
                && rider.getUniqueID().equals(assignment.getUniqueId("CustomCrew" + seat)) && npc.getFaction() != null
                && !npc.isKilled() && npc.ais != null && !npc.ais.aiDisabled && npc.advanced != null && npc.getFaction().id == binding.getInteger("NativeFaction")
                && (npc.advanced.roleInterface == null ? "" : npc.advanced.roleInterface.getClass().getName()).equals(binding.getString("NativeRole"));
    }
    public static String disembark(Entity vehicle, int seatNumber) {
        if (!(vehicle instanceof MCH_EntityAircraft) || !(vehicle.world instanceof WorldServer)) throw new IllegalArgumentException("Choose a loaded native aircraft");
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)vehicle; WorldServer world = (WorldServer)vehicle.world;
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.getSimulation() == null || !Objects.requireNonNull(world.getMinecraftServer()).isCallingFromMinecraftThread()
                || !ParkedVehicleAccess.mcheliAssigned(aircraft) || !aircraft.onGround || aircraft.isDestroyed()
                || aircraft.getCurrentThrottle() > .01 || seatNumber < 0 || seatNumber > aircraft.getSeatNum()) throw new IllegalArgumentException("Aircraft must be assigned and parked");
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        if (assignment.hasUniqueId("AirSortie")) throw new IllegalArgumentException("Recall and recover the active sortie before disembarking crew");
        Entity seat = seatNumber == 0 ? aircraft : aircraft.getSeat(seatNumber - 1);
        if (seat == null || seat.getPassengers().size() != 1) throw new IllegalArgumentException("Choose one occupied native seat");
        Entity rider = seat.getPassengers().get(0);
        if (rider instanceof net.minecraft.entity.player.EntityPlayer || !McHeliGround.permittedCrewMount(rider, seat)) throw new IllegalArgumentException("Seat does not contain authorized faction crew");
        SimulationData.Asset asset = core.getSimulation().activeAsset(aircraft);
        SimulationData.Site site = asset == null ? null : core.getSimulation().data().getSite(asset.siteId);
        net.minecraft.util.math.BlockPos exit = null;
        for (net.minecraft.util.math.BlockPos p : net.minecraft.util.math.BlockPos.getAllInBox(aircraft.getPosition().add(-4, -1, -4), aircraft.getPosition().add(4, 1, 4))) {
            if (site != null && site.bounds.contains(p) && world.isBlockLoaded(p.up()) && world.isAirBlock(p) && world.isAirBlock(p.up())
                    && world.getBlockState(p.down()).isFullBlock() && world.getCollisionBoxes(rider, rider.getEntityBoundingBox().offset(p.getX() + .5 - rider.posX, p.getY() - rider.posY, p.getZ() + .5 - rider.posZ)).isEmpty()) { exit = p.toImmutable(); break; }
        }
        if (exit == null) throw new IllegalArgumentException("No safe disembark position inside the home site");
        rider.dismountRidingEntity(); rider.setPosition(exit.getX() + .5, exit.getY(), exit.getZ() + .5);
        rider.getEntityData().removeTag(TAG); assignment.removeTag("CustomCrew" + seatNumber);
        assignment.removeTag("CustomCrew" + seatNumber + "Most"); assignment.removeTag("CustomCrew" + seatNumber + "Least");
        // Keep commission receipt: an empty seat cannot spawn a replacement gunner for free.
        assignment.setBoolean("Crew" + seatNumber, true);
        return "Crew disembarked; retained entity UUID " + rider.getUniqueID();
    }
}

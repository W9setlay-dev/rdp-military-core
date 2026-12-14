package com.rdp.militarycore.integration;

import com.google.gson.JsonParser;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.weapon.MCH_WeaponSet;
import com.norwood.mcheli.wingman.McHeliWingman;
import com.norwood.mcheli.wingman.block.*;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import com.rdp.militarycore.world.EscalationTracker;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import net.minecraft.entity.*;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Real native CAS takeoff, finite weapon use, return and career recovery. No phase or damage is forced. */
final class NativeCasFixture {
    private static final String OWNER = "rdp:rduc", ENEMY = "rdp:chaos_insurgency";
    private static final UUID SITE = new UUID(20261213L, 710), ENEMY_SITE = new UUID(20261213L, 711);
    private BlockPos origin, pad;
    private MCH_EntityAircraft aircraft;
    private EntityGarrisonNpc crew, target;
    private UUID mission, pilot;
    private int stage, initialAmmo;
    private boolean airborne, fired;
    private noppes.npcs.entity.EntityCustomNpc customPilot;
    private Entity formerPilot;
    private boolean boarding, customBoarded;
    private Throwable enrollmentFailure;
    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (Boolean.getBoolean("rdp.airDefense.fixtureCasResume")) return resume(runtime, world, tick);
        SimulationData data = runtime.data();
        if (enrollmentFailure != null) throw new IllegalStateException("CustomNPC enrollment failed", enrollmentFailure);
        if (boarding) return false;
        if (stage == 0) {
            if (tick < 40) return false;
            origin = new BlockPos(world.getSpawnPoint().getX() + 32, 64, world.getSpawnPoint().getZ() + 32); pad = origin.add(20, 1, 20);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false"); world.getGameRules().setOrCreateGameRule("randomTickSpeed", "0");
            for (int x = 0; x <= 128; x += 16) for (int z = 0; z <= 96; z += 16) world.getChunkProvider().provideChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
            for (BlockPos p : BlockPos.getAllInBox(origin.add(3, 0, 3), origin.add(70, 0, 70))) world.setBlockState(p, Blocks.STONE.getDefaultState());
            world.setBlockState(pad.down(), McHeliWingman.MARKER_BLOCK.getDefaultState());
            ((WingmanMarkerTileEntity)world.getTileEntity(pad.down())).setMarkerType(MarkerType.HELIPAD);
            check(data.registerSite(new SimulationData.Site(SITE, new SiteBounds(0, origin, origin.add(96, 36, 96)), "rpuc_forward_base", OWNER, 32)) == SimulationData.Registration.CREATED, "owned airfield registered");
            check(data.registerSite(new SimulationData.Site(ENEMY_SITE, new SiteBounds(0, origin.add(112, 0, 60), origin.add(120, 36, 70)), "rpuc_forward_base", ENEMY, 4)) == SimulationData.Registration.CREATED, "separate hostile actor home registered");
            data.setSiteDefenseArmed(SITE, OWNER, true); data.setRelation(OWNER, ENEMY, FactionRelation.HOSTILE);
            for (int i = 0; i < 3; i++) EscalationTracker.get(world).recordFactionAction(OWNER, new UUID(20261213, 720 + i), FactionWarPolicy.Action.RESEARCH, world.getTotalWorldTime());
            crew = actor(runtime, world, SITE, OWNER, StationedDefenseCrew.ROLE, origin.add(8, 1, 8));
            stage++; return false;
        }
        SimulationData.Site site = data.getSite(SITE);
        if (stage == 1) {
            RcSiteConfig.Slot slot = new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"cas\",\"type\":\"mcheli:ah-6\",\"offset\":[20,1,20],\"frontline\":[20,17,28],\"facing\":\"south\",\"duty\":\"AIR_PATROL\",\"gunnerSeat\":0,\"rounds\":32,\"fuel\":1000}").getAsJsonObject(), false, false, true);
            check(McHeliGround.diagnose(slot) == null, "native crewed CAS model available");
            aircraft = (MCH_EntityAircraft)McHeliGround.create(world, slot, pad, origin.add(20, 17, 28), EnumFacing.SOUTH);
            check(aircraft != null, "native CAS aircraft created");
            aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT).setBoolean("SortieAttempted", true);
            data.bindAsset(aircraft.getUniqueID(), SITE, 0, String.valueOf(EntityList.getKey(aircraft)), "mcheli_air_patrol", SITE);
            aircraft.getEntityData().setUniqueId(SiteDeployment.VEHICLE_SITE, SITE); check(world.spawnEntity(aircraft), "native CAS aircraft spawned"); stage++; return false;
        }
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        if (stage == 3) assignment.setBoolean("SortieAttempted", true);
        McHeliGround.tick(aircraft);
        crew.setPosition(origin.getX() + 8, 65, origin.getZ() + 8);
        if (stage == 2) {
            if (runtime.activeAsset(aircraft) == null || !aircraft.onGround) return false;
            if (Boolean.getBoolean("rdp.airDefense.fixtureCustomCrew")) {
                if (customPilot == null) {
                    formerPilot = aircraft.getRiddenByEntity(); if (formerPilot == null) return false;
                    CustomNpcCrew.disembark(aircraft, 0); check(formerPilot.isEntityAlive() && !formerPilot.isRiding(), "original native pilot safely disembarked without deletion");
                    customPilot = new noppes.npcs.entity.EntityCustomNpc(world); customPilot.reset(); customPilot.setPosition(pad.getX() + 3, pad.getY(), pad.getZ() + 3);
                    customPilot.ais.setStartPos(customPilot.getPosition());
                    check(customPilot.getHealth() > 0 && !customPilot.isKilled(), "native CustomNPC reset initializes a living fixture actor");
                    check(customPilot.getFaction() != null && world.spawnEntity(customPilot), "actual CustomNPC pilot spawned with native faction");
                    boarding = true;
                    runtime.enrollLoadedActor(customPilot, SITE, OWNER, "pilot", SITE).whenComplete((id, failure) -> { enrollmentFailure = failure; boarding = false; }); return false;
                }
                if (!customBoarded) {
                    if (customPilot.isDead || customPilot.isKilled()) throw new AssertionError("Native CustomNPC became unavailable before boarding: health=" + customPilot.getHealth() + " position=" + customPilot.getPosition());
                    if (runtime.activeAsset(customPilot) == null) return false;
                    CustomNpcCrew.board(customPilot, aircraft, 0); customBoarded = true;
                    check(aircraft.getRiddenByEntity() == customPilot && CustomNpcCrew.permitted(customPilot, aircraft, 0), "explicitly enrolled CustomNPC occupies native pilot seat");
                    check(formerPilot.isEntityAlive(), "commission receipt did not delete or replace former pilot");
                }
            }
            if (aircraft.getRiddenByEntity() == null) return false;
            check(McHeliGround.permittedCrewMount(aircraft.getRiddenByEntity(), aircraft), "actual native pilot boarded"); pilot = aircraft.getRiddenByEntity().getUniqueID();
            target = actor(runtime, world, ENEMY_SITE, ENEMY, "infantry", origin.add(20, 1, 60)); target.setNoAI(true);
            assignment.setBoolean("SortieAttempted", true); initialAmmo = ammunition(aircraft);
            check(initialAmmo > 0, "finite native gun load exists"); stage++; return false;
        }
        if (stage == 3) {
            if (runtime.activeAsset(target) == null || FactionCore.INSTANCE.warfare().board().contacts(OWNER, 0, world.getTotalWorldTime()).isEmpty()) return false;
            check(McHeliStrikeCombat.request(aircraft, target, "CAS").startsWith("Queued native CAS"), "CAS admitted from actual reconnaissance"); stage++; return false;
        }
        if (assignment.hasUniqueId("StrikeLedger")) mission = assignment.getUniqueId("StrikeLedger");
        airborne |= !aircraft.onGround && aircraft.getPosition().getY() >= pad.getY() + 4;
        fired |= assignment.getInteger("WarReleases") > 0;
        if (tick % 100 == 0) System.out.println("[cas-fixture] tick=" + tick + " position=" + aircraft.getPosition() + " state=" + assignment.getString("State") + " releases=" + assignment.getInteger("WarReleases"));
        NBTTagCompound operation = mission == null ? null : StrikeLedgerSavedData.get(world).find(mission);
        if (operation == null || !"RECOVERED".equals(operation.getString("Phase"))) return false;
        check(airborne && fired, "native CAS flew and released its real weapon");
        check(ammunition(aircraft) < initialAmmo, "native ammunition decreased without refill");
        NBTTagCompound person = PersonnelSavedData.get(world).find(pilot);
        check(person != null && "AVAILABLE".equals(person.getString("State")) && person.getInteger("Missions") == 1 && person.getInteger("Experience") == 1, "native pilot career settled once after home recovery");
        if (customBoarded) check(pilot.equals(customPilot.getUniqueID()) && CustomNpcCrew.permitted(customPilot, aircraft, 0), "same CustomNPC career and native assignment retained after recovery");
        check(StrikeLedgerSavedData.get(world).airframe(aircraft.getUniqueID()).getInteger("Missions") == 1, "same reusable airframe retained");
        check(!McHeliStrikeCombat.assigned(aircraft) && !assignment.hasUniqueId("AirSortie"), "completed flight clears both native UUID request halves");
        NBTTagCompound receipt = RegisteredSites.Journal.get(world).operation(SITE, "cas-fixture", true);
        receipt.setUniqueId("Aircraft", aircraft.getUniqueID()); receipt.setUniqueId("Mission", mission); receipt.setUniqueId("Pilot", pilot); receipt.setInteger("Ammo", ammunition(aircraft));
        ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty(); world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
        System.out.println("[cas-fixture] PASS native CAS flight, finite release, return and career recovery"); return true;
    }
    void observeCrewDamage(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntityLiving() == customPilot) System.out.println("[cas-fixture] CustomNPC damage=" + event.getSource().getDamageType()
                + " amount=" + event.getAmount() + " author=" + event.getSource().getTrueSource());
    }
    private boolean resume(SimulationRuntime runtime, WorldServer world, int tick) {
        if (tick < 60) return false;
        NBTTagCompound receipt = RegisteredSites.Journal.get(world).operation(SITE, "cas-fixture", false);
        Entity entity = world.getEntityFromUuid(receipt.getUniqueId("Aircraft")); if (!(entity instanceof MCH_EntityAircraft) || runtime.activeAsset(entity) == null) return false;
        check("RECOVERED".equals(StrikeLedgerSavedData.get(world).find(receipt.getUniqueId("Mission")).getString("Phase")), "recovered CAS mission survives restart");
        check(ammunition((MCH_EntityAircraft)entity) <= receipt.getInteger("Ammo"), "parked CAS ammunition cannot refill on restart");
        NBTTagCompound person = PersonnelSavedData.get(world).find(receipt.getUniqueId("Pilot"));
        check(person.getInteger("Missions") == 1 && person.getInteger("Experience") == 1, "no duplicate career credit on restart");
        if (Boolean.getBoolean("rdp.airDefense.fixtureCustomCrew")) {
            Entity restoredPilot = world.getEntityFromUuid(receipt.getUniqueId("Pilot"));
            check(restoredPilot instanceof noppes.npcs.entity.EntityCustomNpc && ((MCH_EntityAircraft)entity).getRiddenByEntity() == restoredPilot
                    && CustomNpcCrew.permitted(restoredPilot, (MCH_EntityAircraft)entity, 0), "cold reopen restores same native CustomNPC pilot and faction binding");
        }
        System.out.println("[cas-fixture] PASS process-restart CAS airframe, ammunition and career reconciliation"); return true;
    }
    private EntityGarrisonNpc actor(SimulationRuntime runtime, WorldServer world, UUID home, String owner, String role, BlockPos position) throws Exception {
        RcSiteConfig.Slot slot = new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"actor\",\"type\":\"wartecmod:garrison_npc\",\"role\":\"" + role + "\",\"garrisonRole\":\"RIFLEMAN\",\"offset\":[0,1,0],\"facing\":\"south\"}").getAsJsonObject(), false, false);
        EntityGarrisonNpc npc = (EntityGarrisonNpc)NativeSiteNpc.createGarrison(world, slot, position, owner, home);
        npc.setPosition(position.getX(), position.getY(), position.getZ()); npc.rotationYaw = 0;
        runtime.data().enrollActor(npc.getUniqueID(), home, 0, "wartecmod:garrison_npc", owner, role, new SpawnProvenance(UUID.randomUUID(), home, npc.getClass().getName(), WarTechProvider.activeHash()));
        StationedDefenseCrew.bind(npc, home, owner, role); check(world.spawnEntity(npc), "native enrolled " + role + " spawned"); return npc;
    }
    private static int ammunition(MCH_EntityAircraft aircraft) { int result = 0; for (MCH_WeaponSet weapon : aircraft.getWeapons()) if (weapon != null) result += weapon.getAmmo() + weapon.getRestAllAmmoNum(); return result; }
    private static void check(boolean test, String detail) { if (!test) throw new AssertionError(detail); System.out.println("[cas-fixture] PASS " + detail); }
}

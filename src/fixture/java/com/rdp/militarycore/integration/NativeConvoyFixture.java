package com.rdp.militarycore.integration;

import com.google.gson.JsonParser;
import com.norwood.mcheli.tank.MCH_EntityTank;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import com.rdp.militarycore.world.EscalationTracker;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.*;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Existing native vehicles drive, stop at a real obstacle, and finish the interrupted cargo run after cold reopen. */
final class NativeConvoyFixture {
    private static final UUID ORIGIN = new UUID(20261213L, 810), DESTINATION = new UUID(20261213L, 811), REQUEST = new UUID(20261213L, 812);
    private static final String OWNER = "rdp:rduc";
    private final LinkedHashMap<UUID, ConvoyActor.Role> members = new LinkedHashMap<>();
    private BlockPos base; private MCH_EntityTank command; private int stage; private boolean busy; private Throwable failure;
    void observeCrewDamage(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        Entity vehicle = McHeliGround.mountedVehicle(event.getEntityLiving().getRidingEntity());
        if (vehicle != null && members.containsKey(vehicle.getUniqueID())) System.out.println("[convoy-fixture] CREW_DAMAGE member=" + vehicle.getUniqueID()
                + " crew=" + event.getEntityLiving().getUniqueID() + " source=" + event.getSource().getDamageType() + " amount=" + event.getAmount());
    }
    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (failure != null) throw new IllegalStateException("Convoy transaction failed", failure);
        if (busy) return false;
        if (Boolean.getBoolean("rdp.airDefense.fixtureConvoyResume")) return reopen(runtime, world, tick);
        if (stage == 0) {
            if (tick < 40) return false;
            boolean highway = Boolean.getBoolean("rdp.airDefense.fixtureHighway");
            base = highway ? NativeHighwayFixture.find(runtime, world) : new BlockPos(world.getSpawnPoint().getX() + 8, 64, world.getSpawnPoint().getZ() + 8);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false"); world.getGameRules().setOrCreateGameRule("randomTickSpeed", "0");
            if (!highway) {
                for (int x = -16; x <= 112; x += 16) for (int z = -16; z <= 48; z += 16) world.getChunkProvider().provideChunk((base.getX() + x) >> 4, (base.getZ() + z) >> 4);
                for (BlockPos p : BlockPos.getAllInBox(base.add(-8, 0, 5), base.add(106, 0, 35))) world.setBlockState(p, Blocks.STONE.getDefaultState());
                for (BlockPos p : BlockPos.getAllInBox(base.add(-8, 1, 5), base.add(106, 6, 35))) world.setBlockState(p, Blocks.AIR.getDefaultState());
            }
            check(runtime.data().registerSite(new SimulationData.Site(ORIGIN, new SiteBounds(0, base.add(-4, 0, 0), base.add(40, 20, 40)), "rpuc_forward_base", OWNER, 32)) == SimulationData.Registration.CREATED, "origin registered");
            check(runtime.data().registerSite(new SimulationData.Site(DESTINATION, new SiteBounds(0, base.add(41, 0, 0), base.add(96, 20, 40)), "rpuc_forward_base", OWNER, 0)) == SimulationData.Registration.CREATED, "destination registered");
            for (int i = 0; i < 3; i++) EscalationTracker.get(world).recordFactionAction(OWNER, new UUID(20261213, 820 + i), FactionWarPolicy.Action.RESEARCH, world.getTotalWorldTime());
            ConvoyActor.Role[] roles = {ConvoyActor.Role.COMMAND, ConvoyActor.Role.ESCORT, ConvoyActor.Role.LOGISTICS, ConvoyActor.Role.LOGISTICS};
            for (int i = 0; i < roles.length; i++) {
                BlockPos pad = base.add(36 - i * 12, 1, 20);
                RcSiteConfig.Slot slot = new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"convoy\",\"type\":\"mcheli:mxtmv\",\"offset\":[0,1,0],\"frontline\":[0,1,0],\"facing\":\"east\",\"duty\":\"FRONTLINE\",\"fuel\":1000}").getAsJsonObject(), false, false, true);
                check(McHeliGround.diagnose(slot) == null, "native ground chassis controller available");
                MCH_EntityTank vehicle = (MCH_EntityTank)McHeliGround.create(world, slot, pad, pad, EnumFacing.EAST); check(vehicle != null, "native ground member created");
                runtime.data().bindAsset(vehicle.getUniqueID(), ORIGIN, 0, String.valueOf(EntityList.getKey(vehicle)), "mcheli_frontline", ORIGIN);
                vehicle.getEntityData().setUniqueId(SiteDeployment.VEHICLE_SITE, ORIGIN); check(world.spawnEntity(vehicle), "native ground member spawned");
                members.put(vehicle.getUniqueID(), roles[i]); if (i == 0) command = vehicle;
            }
            wall(world, true); stage = 1; return false;
        }
        if (stage == 1) {
            for (UUID id : members.keySet()) {
                Entity entity = world.getEntityFromUuid(id); if (!(entity instanceof MCH_EntityTank)) return false;
                McHeliGround.tick(entity); MCH_EntityTank tank = (MCH_EntityTank)entity;
                if (!tank.onGround || runtime.activeAsset(tank) == null || !McHeliGround.permittedCrewMount(tank.getRiddenByEntity(), tank)) return false;
            }
            busy = true;
            McHeliConvoys.start(world, REQUEST, DESTINATION, 8, members).whenComplete((result, error) -> { failure = error; busy = false; stage = 2; }); return false;
        }
        ConvoyActor convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
        if (tick % 100 == 0) System.out.println("[convoy-fixture] tick=" + tick + " position=" + command.getPosition() + " " + McHeliConvoys.status(command)
                + " obstacle=" + world.getBlockState(base.add(66,1,20)) + " body=" + command.getEntityBoundingBox());
        if (convoy.phase != ConvoyActor.Phase.HALT || !"route_blocked".equals(convoy.reason)) return false;
        double movedX = command.posX - convoy.pickup.getX(), movedZ = command.posZ - convoy.pickup.getZ();
        check(movedX * movedX + movedZ * movedZ > 9, "native command vehicle physically moved horizontally");
        check(!command.isDestroyed(), "native command vehicle braked without becoming a wreck");
        check(world.getBlockState(base.add(66,1,20)).getBlock() == Blocks.STONE, "physical obstacle remains intact after braking");
        check(runtime.data().getSite(ORIGIN).stock == 24 && runtime.data().getSite(DESTINATION).stock == 0, "blocked convoy cannot fabricate cargo delivery");
        check(runtime.data().getOperation(SimulationData.convoyOperation(REQUEST)).phase == OperationRecord.Phase.RESERVED, "interrupted cargo reservation retained");
        McHeliConvoys.halt(command);
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(ORIGIN, "convoy-fixture", true);
        journal.setUniqueId("Command", command.getUniqueID()); journal.setLong("Base", base.toLong()); NBTTagList rows = new NBTTagList();
        for (UUID id : members.keySet()) { MCH_EntityTank tank = (MCH_EntityTank)world.getEntityFromUuid(id); NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setInteger("Fuel", tank.getFuel()); rows.appendTag(row); }
        journal.setTag("Members", rows); ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty();
        check(runtime.data().getOperation(SimulationData.convoyOperation(REQUEST)).convoy != null, "original composition durably committed with cargo debit");
        // Model an interrupted entity-region save after the operation snapshot committed.
        command.getEntityData().removeTag(ConvoyActor.TAG);
        UUID interruptedMember = new ArrayList<>(members.keySet()).get(members.size() - 1);
        world.getEntityFromUuid(interruptedMember).getEntityData().removeTag(ConvoyActor.MEMBER_TAG);
        journal.setBoolean("EntityJournalLost", true);
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
        System.out.println("[convoy-fixture] PASS native composite movement, obstacle hold and finite interrupted cargo"); return true;
    }
    private boolean reopen(SimulationRuntime runtime, WorldServer world, int tick) {
        if (tick < 60) return false;
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(ORIGIN, "convoy-fixture", false);
        Entity entity = world.getEntityFromUuid(journal.getUniqueId("Command")); if (!(entity instanceof MCH_EntityTank) || runtime.activeAsset(entity) == null) return false;
        command = (MCH_EntityTank)entity; base = BlockPos.fromLong(journal.getLong("Base"));
        ConvoyActor convoy;
        if (stage == 0) {
            NBTTagList rows = journal.getTagList("Members", 10);
            for (int i = 0; i < rows.tagCount(); i++) {
                NBTTagCompound row = rows.getCompoundTagAt(i); Entity member = world.getEntityFromUuid(row.getUniqueId("Id"));
                if (!(member instanceof MCH_EntityTank) || runtime.activeAsset(member) == null) return false;
                check(!((MCH_EntityTank)member).isDestroyed() && ((MCH_EntityTank)member).getFuel() <= row.getInteger("Fuel"), "intact native member and finite fuel survive restart");
            }
            if (journal.getBoolean("EntityJournalLost")) {
                check(!command.getEntityData().hasKey(ConvoyActor.TAG), "interrupted command entity journal remains absent on cold reopen");
                Entity interruptedMember = world.getEntityFromUuid(rows.getCompoundTagAt(rows.tagCount() - 1).getUniqueId("Id"));
                check(!interruptedMember.getEntityData().hasKey(ConvoyActor.MEMBER_TAG)
                        && "CONVOY_RESTORE_REQUIRED".equals(interruptedMember.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT).getString("State")), "durable reservation holds original member with lost entity lease");
                McHeliConvoys.restore(world, REQUEST);
                check(command.getEntityData().hasKey(ConvoyActor.TAG) && interruptedMember.getEntityData().hasKey(ConvoyActor.MEMBER_TAG), "operator restores same original bodies without replacement or stock write");
            }
            convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
            check(convoy.members.size() == 4 && convoy.id.equals(REQUEST) && "operator_halt".equals(convoy.reason), "same interrupted composite UUIDs and halt survive restart");
            check(runtime.data().getSite(ORIGIN).stock == 24 && runtime.data().getSite(DESTINATION).stock == 0, "reserved cargo not replayed on restart");
            check(world.getBlockState(base.add(66,1,20)).getBlock() == Blocks.STONE, "physical road obstacle survives restart");
            wall(world, false); McHeliConvoys.resume(command); stage = 1; return false;
        }
        convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
        if (tick % 100 == 0) System.out.println("[convoy-fixture] reopen tick=" + tick + " position=" + command.getPosition() + " " + McHeliConvoys.status(command));
        OperationRecord receipt = runtime.data().getOperation(SimulationData.convoyOperation(REQUEST));
        if (receipt.phase != OperationRecord.Phase.COMPLETED) return false;
        OperationRecord recovery = runtime.data().getOperation(SimulationData.convoyRecoveryOperation(REQUEST));
        if (recovery == null || recovery.phase != OperationRecord.Phase.COMPLETED) return false;
        check(runtime.data().getSite(ORIGIN).stock == 24 && runtime.data().getSite(DESTINATION).stock == 8, "actual cargo vehicles arrived and cargo settled once");
        check(convoy.members.keySet().stream().allMatch(id -> world.getEntityFromUuid(id) instanceof MCH_EntityTank), "original four native vehicles retained");
        check(convoy.members.keySet().stream().allMatch(id -> runtime.data().getSite(ORIGIN).bounds.contains(world.getEntityFromUuid(id).getPosition())), "same empty native fleet returned home before releasing its lease");
        if (Boolean.getBoolean("rdp.airDefense.fixtureHighway")) NativeHighwayFixture.verifyReopen(world, base);
        System.out.println("[convoy-fixture] PASS process-restart composite identity, native arrival and exactly-once cargo"); return true;
    }
    private void wall(WorldServer world, boolean present) {
        boolean highway = Boolean.getBoolean("rdp.airDefense.fixtureHighway");
        for (BlockPos p : BlockPos.getAllInBox(base.add(66,1,highway ? 18 : 5), base.add(66,highway ? 3 : 5,highway ? 22 : 35))) {
            if (highway && present && !world.isAirBlock(p)) throw new AssertionError("Fixture obstacle would overwrite native structure " + p);
            world.setBlockState(p, present ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState());
        }
    }
    List<BlockPos> tickingPositions() {
        List<BlockPos> points = new ArrayList<>(); if (base != null) for (int x = 0; x <= 112; x += 16) points.add(base.add(x, 1, 20)); return points;
    }
    private static void check(boolean test, String detail) { if (!test) throw new AssertionError(detail); System.out.println("[convoy-fixture] PASS " + detail); }
}

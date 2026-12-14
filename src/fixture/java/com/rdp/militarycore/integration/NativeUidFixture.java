package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.PostureRegistry;
import com.rdp.militarycore.warfare.uid.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.UUID;

/** Actual sensor, natural-terrain burrow, HBM charge and separate-JVM fuse recovery. */
final class NativeUidFixture {
    private static final UUID SITE = new UUID(20261214, 1101);
    private static final String OWNER = "rdp:rduc";
    private BlockPos origin;
    private EntityZombie target;
    private EntityPig friendly;
    private UUID sensor, operation;
    private int stage, since;
    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (Boolean.getBoolean("rdp.airDefense.fixtureUidResume")) return reopen(runtime, world, tick);
        UidRuntime uid = FactionCore.INSTANCE.uid();
        if (origin == null) {
            if (tick < 40) return false;
            origin = new BlockPos(world.getSpawnPoint().getX() + 32, 64, world.getSpawnPoint().getZ() + 32);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false"); world.getGameRules().setOrCreateGameRule("randomTickSpeed", "0");
            for (BlockPos pos : BlockPos.getAllInBox(origin.add(0, -16, 0), origin.add(24, -1, 12))) world.setBlockState(pos, Blocks.STONE.getDefaultState());
            for (BlockPos pos : BlockPos.getAllInBox(origin.add(13, -14, 2), origin.add(18, -12, 6))) world.setBlockToAir(pos);
            runtime.data().registerSite(new SimulationData.Site(SITE, new SiteBounds(0, origin, origin.add(24, 24, 24)), "rpuc_forward_base", OWNER, 32));
            PostureRegistry.get(world).order(SITE, PostureRegistry.Defense.RED);
            sensor = uid.commission(world, runtime.data().getSite(SITE), runtime.registeredSites().uidAnchors(runtime.data().getSite(SITE)).get(0));
            target = new EntityZombie(world); target.setNoAI(true); target.enablePersistence(); target.setPosition(origin.getX() + 15.5, 50, origin.getZ() + 4.5);
            friendly = new EntityPig(world); friendly.setNoAI(true); friendly.enablePersistence(); friendly.setPosition(origin.getX() + 16.5, 50, origin.getZ() + 4.5);
            check(world.spawnEntity(target) && world.spawnEntity(friendly), "original underground target and friendly control spawned");
            ClaimRegistry.get(world).claimEntity(world, target, OWNER); ClaimRegistry.get(world).claimEntity(world, friendly, OWNER);
            check(HbmUidCharge.ready(), "pinned HBM mining charge and scoped protection hook available");
            dig(uid, world); since = tick; return false;
        }
        UidLedger ledger = UidLedger.get(world);
        if (stage == 0) {
            if (tick - since < 25) return false;
            check(ledger.operations().isEmpty(), "unpowered physical sensor cannot launch");
            world.setBlockState(origin.add(3, 0, 2), Blocks.REDSTONE_BLOCK.getDefaultState());
            dig(uid, world); stage = 1; since = tick; return false;
        }
        if (stage == 1) {
            if (tick - since < 25) return false;
            check(ledger.operations().isEmpty(), "powered sensor does not intercept allied excavation");
            ClaimRegistry.get(world).claimEntity(world, target, "rdp:chaos_insurgency");
            check(uid.eligible(world, runtime.data().getSite(SITE), target), "explicit hostile ownership qualifies without class-wide enrollment");
            // Claim a natural cell and place a structural block beside the expected blast.
            world.setBlockState(origin.add(15, -14, 7), Blocks.IRON_BLOCK.getDefaultState());
            ClaimRegistry.get(world).claimBlock(world, origin.add(14, -14, 7), OWNER);
            dig(uid, world); stage = 2; since = tick; return false;
        }
        if (ledger.operations().isEmpty()) {
            if (tick - since > 400) throw new AssertionError("UID dispatch held: " + uid.describe(world, sensor, null));
            if (tick % 40 == 0) dig(uid, world);
            if (tick % 100 == 0) System.out.println("[uid-fixture] waiting " + uid.describe(world, sensor, null)
                    + " covered=" + uid.covered(world, runtime.data().getSite(SITE), origin.add(2, 0, 2), target.getPosition())
                    + " eligible=" + uid.eligible(world, runtime.data().getSite(SITE), target));
            return false;
        }
        NBTTagCompound op = ledger.operations().get(0); operation = op.getUniqueId("Id");
        if (tick % 100 == 0) System.out.println("[uid-fixture] operation " + op);
        if ("FAILED".equals(op.getString("State")) || "CANCELLED".equals(op.getString("State")) || "RECONCILE_NEEDED".equals(op.getString("State")))
            throw new AssertionError("UID unexpectedly stopped: " + op);
        // Keep fresh seismic readings while the hostile excavator works near its tunnel.
        if (tick % 40 == 0 && "BURROWING".equals(op.getString("State"))) dig(uid, world);
        if (!"ARMED".equals(op.getString("State")) || op.getInteger("Fuse") > 35) return false;
        Entity drill = world.getEntityFromUuid(operation); check(drill instanceof EntityUidDrill, "core drill physically reached intrusion opening");
        check(OWNER.equals(ClaimRegistry.get(world).getEntityOwner(0, operation)), "physical drill has an explicit faction claim");
        check(friendly.isEntityAlive() && friendly.isAddedToWorld(), "friendly control is still present before save");
        check(ledger.sensor(sensor).getInteger("Drills") == 1 && ledger.sensor(sensor).getInteger("Charges") == 1, "exactly one finite drill and mining charge consumed");
        check(world.isAirBlock(origin.add(2, -1, 2)), "launcher excavated its real underground mouth");
        check(world.getBlockState(origin.add(15, -14, 7)).getBlock() == Blocks.IRON_BLOCK, "protected structural control intact before detonation");
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(SITE, "uid-fixture", true);
        // Controlled nearby test actors isolate damage filtering from autonomous target movement.
        BlockPos blast = drill.getPosition();
        for (BlockPos cell : BlockPos.getAllInBox(blast.add(-2, 0, -2), blast.add(2, 1, 2))) world.setBlockToAir(cell);
        target.setPosition(drill.posX + 1, drill.posY, drill.posZ);
        friendly.setPosition(drill.posX, drill.posY, drill.posZ + 1);
        BlockPos structural = blast.west(2), claimed = blast.east(2), ordinary = blast.north();
        world.setBlockState(structural, Blocks.IRON_BLOCK.getDefaultState()); world.setBlockState(claimed, Blocks.STONE.getDefaultState());
        world.setBlockState(ordinary, Blocks.STONE.getDefaultState()); ClaimRegistry.get(world).claimBlock(world, claimed, OWNER);
        journal.setLong("Structural", structural.toLong()); journal.setLong("Claimed", claimed.toLong()); journal.setLong("Ordinary", ordinary.toLong());
        journal.setUniqueId("Operation", operation); journal.setUniqueId("Sensor", sensor); journal.setUniqueId("Target", target.getUniqueID());
        journal.setUniqueId("Friendly", friendly.getUniqueID()); journal.setInteger("Fuse", op.getInteger("Fuse")); journal.setLong("Origin", origin.toLong());
        journal.setFloat("FriendlyHealth", friendly.getHealth()); journal.setFloat("TargetHealth", target.getHealth());
        ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty();
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
        System.out.println("[uid-fixture] PASS physical sensor, finite excavation and interrupted fuse"); return true;
    }
    private void dig(UidRuntime uid, WorldServer world) {
        BlockPos p = origin.add(14, -14, 4); world.setBlockState(p, Blocks.STONE.getDefaultState());
        check(uid.reportExcavation(world, target, p, world.getBlockState(p)), "server digging adapter accepts actual near-actor excavation");
        world.destroyBlock(p, false);
    }
    private boolean reopen(SimulationRuntime runtime, WorldServer world, int tick) {
        if (tick < 5) return false;
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(SITE, "uid-fixture", false);
        if (journal == null) throw new AssertionError("missing UID fixture history");
        UUID id = journal.getUniqueId("Operation"); UidLedger ledger = UidLedger.get(world); NBTTagCompound op = ledger.operation(id);
        if (stage == 0) {
            check(op != null && "ARMED".equals(op.getString("State")), "same armed UID operation restored before native effect");
            check(op.getInteger("Fuse") <= journal.getInteger("Fuse") && op.getInteger("Fuse") > 0, "remaining fuse restored without reset");
            check(world.getEntityFromUuid(id) instanceof EntityUidDrill, "same physical UID UUID restored");
            check(OWNER.equals(ClaimRegistry.get(world).getEntityOwner(0, id)), "drill faction claim survives cold restart");
            stage = 1;
        }
        if (!"DETONATED".equals(op.getString("State"))) return false;
        Entity target = world.getEntityFromUuid(journal.getUniqueId("Target")), friendly = world.getEntityFromUuid(journal.getUniqueId("Friendly"));
        check(target instanceof EntityZombie && ((EntityZombie)target).getHealth() < journal.getFloat("TargetHealth"), "native mining breach plus separately attributed hostile damage observed");
        check(friendly instanceof EntityPig && ((EntityPig)friendly).getHealth() == journal.getFloat("FriendlyHealth"),
                "allied actor receives no UID damage (actual=" + (friendly instanceof EntityPig ? ((EntityPig)friendly).getHealth() : "missing") + ")");
        origin = BlockPos.fromLong(journal.getLong("Origin"));
        check(world.getBlockState(BlockPos.fromLong(journal.getLong("Structural"))).getBlock() == Blocks.IRON_BLOCK, "HBM blast preserves nearby structural block");
        check(world.getBlockState(BlockPos.fromLong(journal.getLong("Claimed"))).getBlock() == Blocks.STONE, "HBM blast preserves nearby exact claimed natural block");
        check(world.isAirBlock(BlockPos.fromLong(journal.getLong("Ordinary"))), "native HBM mining charge actually removes eligible nearby terrain");
        check(ledger.sensor(journal.getUniqueId("Sensor")).getInteger("Drills") == 1 && ledger.operations().size() == 1, "restart creates no stock, replacement drill or duplicate operation");
        UidLedger.flush(world); world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
        System.out.println("[uid-fixture] PASS cold UUID/fuse recovery, native HBM blast and no replay"); return true;
    }
    private static void check(boolean condition, String detail) { if (!condition) throw new AssertionError(detail); System.out.println("[uid-fixture] PASS " + detail); }
}

package com.rdp.militarycore.testing;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** A native two-faction smoke test with no external fixture files. */
public final class QuickCombatTest {
    public static final String ID = "quick-native-combat";
    public static final String TEMPLATE = "rdp.site.quick_native_combat";

    static CompletableFuture<Void> start(FactionCore core, EntityPlayerMP player, FactionTests.Run run) {
        SimulationRuntime runtime = core.getSimulation();
        WorldServer world = player.getServerWorld();
        EntityLiving first = soldier(world), second = soldier(world);
        BlockPos a = freePosition(runtime, world, player.getPosition().add(6, 0, 0));
        BlockPos b = freePosition(runtime, world, player.getPosition().add(-6, 0, 0));
        if (a.distanceSq(b) < 36) throw new IllegalArgumentException("Move to a wider clear area.");
        SimulationData.Site home = site(core, world, a, "rdp:rduc");
        SimulationData.Site enemy = site(core, world, b, "rdp:chaos_insurgency");
        if (!core.areHostile(home.owner, enemy.owner)) throw new IllegalArgumentException("RDUC and Chaos must be hostile in the loaded policy.");
        first.setPosition(a.getX() + .5, a.getY(), a.getZ() + .5);
        second.setPosition(b.getX() + .5, b.getY(), b.getZ() + .5);
        run.fixtureDimension = player.dimension;
        run.fixtureActors = new UUID[]{first.getUniqueID(), second.getUniqueID()};
        run.detail = "Registering two small test sites. No terrain is changed. Test sites persist after Stop.";
        return runtime.submit(() -> {
            SimulationData.Registration one = runtime.data().registerAuthoredSite(home, TEMPLATE, SimulationData.ZoneKind.PERIMETER, a);
            if (one == SimulationData.Registration.CONFLICT) throw new IllegalStateException("First test site overlaps another site.");
            return one;
        }).thenCompose(ignored -> runtime.submit(() -> {
            SimulationData.Registration two = runtime.data().registerAuthoredSite(enemy, TEMPLATE, SimulationData.ZoneKind.PERIMETER, b);
            if (two == SimulationData.Registration.CONFLICT) throw new IllegalStateException("Second test site overlaps another site.");
            return two;
        })).thenCompose(ignored -> {
            if (run.stop || !player.isEntityAlive()) throw new IllegalStateException("Test stopped during setup.");
            spawn(world, first, a);
            spawn(world, second, b);
            run.step = "Native actor enrollment";
            return runtime.enrollLoadedActor(first, home.id, home.owner, "guard", player.getUniqueID());
        }).thenCompose(ignored -> runtime.enrollLoadedActor(second, enemy.id, enemy.owner, "guard", player.getUniqueID()))
                .thenAccept(ignored -> run.detail = "Enrollment committed. Waiting for both native actors to become active.");
    }

    static void stageContact(SimulationRuntime runtime, FactionTests.Run run) {
        if (run.fixtureActors.length != 2 || run.stop || !"Native actor enrollment".equals(run.step)) return;
        WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(run.fixtureDimension);
        if (world == null) return;
        Entity one = world.getEntityFromUuid(run.fixtureActors[0]), two = world.getEntityFromUuid(run.fixtureActors[1]);
        if (!(one instanceof EntityLiving) || !(two instanceof EntityLiving)
                || runtime.activeAsset(one) == null || runtime.activeAsset(two) == null) return;
        // Local guards engage hostile contacts inside their own site. Cross-border combat requires war authority.
        SimulationData.Site home = runtime.data().getSite(runtime.activeAsset(one).siteId);
        BlockPos defender = home.bounds.min.add((home.bounds.max.getX()-home.bounds.min.getX())/2,0,
                (home.bounds.max.getZ()-home.bounds.min.getZ())/2);
        BlockPos entry = defender.east(2);
        if (!world.isAirBlock(defender) || !world.isAirBlock(defender.up())
                || !world.isAirBlock(entry) || !world.isAirBlock(entry.up())
                || !world.getBlockState(entry.down()).isTopSolid()) {
            run.finish("BLOCKED", "The test contact entry is obstructed. Choose clear ground.", "Contact staging");
            return;
        }
        one.setPosition(defender.getX()+.5, defender.getY(), defender.getZ()+.5);
        two.setPosition(entry.getX()+.5, entry.getY(), entry.getZ()+.5);
        if (!runtime.registeredSites().permitsTroopTarget(one,two)) {
            run.finish("BLOCKED", "Faction policy declined this local contact.", "Contact staging");
            return;
        }
        ((EntityLiving) one).setAttackTarget((EntityLiving) two);
        run.step = "Native combat damage";
        run.detail = "Hostile contact staged. Driving one native gun burst and observing attributed damage. AI selection is not asserted.";
        double dx=two.posX-one.posX, dz=two.posZ-one.posZ;
        float yaw=(float)(Math.atan2(dz,dx)*180/Math.PI)-90;
        one.rotationYaw=yaw;
        one.rotationPitch=0;
        ((EntityLiving)one).rotationYawHead=yaw;
        ((EntityLiving)one).renderYawOffset=yaw;
        if (one instanceof net.minecraft.entity.IRangedAttackMob)
            ((net.minecraft.entity.IRangedAttackMob)one).attackEntityWithRangedAttack((EntityLiving)two,1);
    }

    private static EntityLiving soldier(WorldServer world) {
        Entity entity = EntityList.createEntityByIDFromName(new ResourceLocation("techguns", "armysoldier"), world);
        if (!(entity instanceof EntityLiving)) throw new IllegalArgumentException("Techguns army soldier is unavailable.");
        return (EntityLiving) entity;
    }

    private static void spawn(WorldServer world, EntityLiving entity, BlockPos at) {
        entity.onInitialSpawn(world.getDifficultyForLocation(at), null);
        entity.enablePersistence();
        entity.getEntityData().setBoolean("RdpQuickTestActor", true);
        if (!world.spawnEntity(entity)) throw new IllegalStateException("Native soldier spawn was declined.");
    }

    private static SimulationData.Site site(FactionCore core, WorldServer world, BlockPos at, String owner) {
        String archetype = core.getV2Config().current().facilities.entrySet().stream()
                .filter(entry -> owner.equals("rdp:" + entry.getValue().owner))
                .map(java.util.Map.Entry::getKey).sorted().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No facility configured for " + owner));
        return new SimulationData.Site(UUID.randomUUID(), bounds(world, at), archetype, owner, 0);
    }

    private static SiteBounds bounds(WorldServer world, BlockPos at) {
        return new SiteBounds(world.provider.getDimension(), at.add(-2, 0, -2), at.add(2, 3, 2));
    }

    private static BlockPos freePosition(SimulationRuntime runtime, WorldServer world, BlockPos around) {
        for (int radius = 0; radius <= 4; radius++) for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) for (int y = 2; y >= -4; y--) {
                BlockPos at = around.add(x, y, z);
                SiteBounds bounds = bounds(world, at);
                if (!world.isAreaLoaded(bounds.min.down(), bounds.max) || !world.isAirBlock(at)
                        || !world.isAirBlock(at.up()) || !world.getBlockState(at.down()).isTopSolid()
                        || ClaimRegistry.get(world).intersects(bounds)) continue;
                boolean overlap = runtime.data().getSites().stream().anyMatch(site ->
                        site.bounds.dimension == bounds.dimension && site.bounds.min.getX() <= bounds.max.getX()
                        && site.bounds.max.getX() >= bounds.min.getX() && site.bounds.min.getY() <= bounds.max.getY()
                        && site.bounds.max.getY() >= bounds.min.getY() && site.bounds.min.getZ() <= bounds.max.getZ()
                        && site.bounds.max.getZ() >= bounds.min.getZ());
                if (!overlap) return at;
            }
        throw new IllegalArgumentException("Stand in a clear, loaded area outside existing sites and player claims.");
    }

    static void cleanup(FactionTests.Run run) {
        WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(run.fixtureDimension);
        if (world == null) return;
        for (UUID id : run.fixtureActors) {
            Entity entity = world.getEntityFromUuid(id);
            if (entity != null && entity.getEntityData().getBoolean("RdpQuickTestActor")) entity.setDead();
        }
    }
}

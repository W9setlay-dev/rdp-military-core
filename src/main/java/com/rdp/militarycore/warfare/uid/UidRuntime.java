package com.rdp.militarycore.warfare.uid;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Owns sensor authority, evidence and finite dispatch. No client input supplies contacts. */
public final class UidRuntime {
    private final FactionCore core;
    private final SimulationRuntime runtime;
    private final Map<String, Reading> readings = new LinkedHashMap<>();
    private final List<Dig> digs = new ArrayList<>();
    private final Map<Integer, Integer> cursors = new HashMap<>(), siteCursors = new HashMap<>();
    private final Map<UUID, String> holds = new HashMap<>();
    private final Set<Integer> reconciled = new HashSet<>();
    public UidRuntime(FactionCore core, SimulationRuntime runtime) { this.core = core; this.runtime = runtime; }
    public UidPolicy policy() { return core.warfare().policy().uid; }
    public boolean ready(WorldServer world) {
        return world != null && !world.isRemote && world.getMinecraftServer().isCallingFromMinecraftThread()
                && runtime.isLoaded() && runtime.belongsToServer(world) && runtime.data().getReadError() == null
                && !runtime.data().requiresMigration() && core.warfare() != null;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void broken(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getWorld() instanceof WorldServer) || event.getPlayer() instanceof FakePlayer) return;
        reportExcavation((WorldServer)event.getWorld(), event.getPlayer(), event.getPos(), event.getState());
    }
    /** Verified digging adapters call before removal; the next END tick verifies the actual solid-to-air transition. */
    public boolean reportExcavation(WorldServer world, Entity actor, BlockPos position, IBlockState before) {
        if (!ready(world) || actor == null || actor.world != world || !actor.isEntityAlive() || !actor.isAddedToWorld()
                || !world.isBlockLoaded(position, false) || !before.equals(world.getBlockState(position))
                || !before.getMaterial().isSolid() || actor.getDistanceSqToCenter(position) > 36 || digs.size() >= 256) return false;
        digs.add(new Dig(actor.getUniqueID(), world.provider.getDimension(), position.toImmutable(), before, now(world)));
        return true;
    }
    @SubscribeEvent public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer)event.world; if (!ready(world)) return;
        try { tick(world); }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable invalid) { /* Owning ledger reports and holds. */ }
    }
    private void tick(WorldServer world) {
        long now = now(world); int dim = world.provider.getDimension();
        UidLedger ledger = UidLedger.get(world);
        if (reconciled.add(dim)) {
            boolean changed = false;
            for (NBTTagCompound op : ledger.operations()) if (op.getInteger("Dimension") == dim
                    && Arrays.asList("RESERVED", "DETONATING").contains(op.getString("State"))) {
                ledger.state(op.getUniqueId("Id"), UidLedger.State.RECONCILE_NEEDED, "interrupted side effect; no automatic replay"); changed = true;
            }
            if (changed) UidLedger.flush(world);
        }
        Iterator<Dig> digging = digs.iterator(); List<Dig> completed = new ArrayList<>();
        while (digging.hasNext()) {
            Dig dig = digging.next(); if (dig.dimension != dim) continue;
            if (now < dig.tick || now - dig.tick > 2) { digging.remove(); continue; }
            if (world.isBlockLoaded(dig.pos, false) && world.isAirBlock(dig.pos)) { completed.add(dig); digging.remove(); }
        }
        if (now % 20 != 0 && completed.isEmpty()) return;
        if (now % 20 == 0) for (NBTTagCompound op : ledger.operations()) {
            if (op.getInteger("Dimension") == dim && Arrays.asList("BURROWING", "ARMED").contains(op.getString("State"))
                    && world.isBlockLoaded(BlockPos.fromLong(op.getLong("Position")), false) && world.getEntityFromUuid(op.getUniqueId("Id")) == null) {
                ledger.state(op.getUniqueId("Id"), UidLedger.State.RECONCILE_NEEDED, "drill missing from loaded journal position; no replacement");
                UidLedger.flush(world);
            }
        }
        if (now % 100 == 0) commissionOneSite(world);
        List<NBTTagCompound> sensors = ledger.sensors(); int start = cursors.getOrDefault(dim, 0), inspected = 0, processed = 0;
        while (inspected < sensors.size() && processed < policy().sensorBudget) {
            NBTTagCompound sensor = sensors.get((start + inspected++) % sensors.size());
            if (sensor.getInteger("Dimension") != dim || !world.isBlockLoaded(BlockPos.fromLong(sensor.getLong("Pos")), false)) continue; processed++;
            UUID id = sensor.getUniqueId("Id"); String hold = hold(world, sensor);
            if (hold != null) { clearReadings(id); continue; }
            SimulationData.Site site = runtime.data().getSite(sensor.getUniqueId("Site"));
            BlockPos origin = BlockPos.fromLong(sensor.getLong("Pos"));
            Set<UUID> strong = new HashSet<>();
            for (Dig dig : completed) {
                Entity actor = world.getEntityFromUuid(dig.actor);
                if (actor != null && covered(world, site, origin, dig.pos) && eligible(world, site, actor)) {
                    observe(world, ledger, sensor, site, actor, dig.pos, true); strong.add(actor.getUniqueID());
                }
            }
            if (now % 20 == 0) {
                int count = 0;
                for (Entity actor : world.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(origin).grow(policy().range),
                        entity -> !(entity instanceof EntityUidDrill) && entity.isEntityAlive() && entity.isAddedToWorld())) {
                    if (++count > policy().entityBudget) break;
                    if (strong.contains(actor.getUniqueID()) || !eligible(world, site, actor)
                            || !covered(world, site, origin, actor.getPosition())) continue;
                    observe(world, ledger, sensor, site, actor, actor.getPosition(), false);
                }
            }
        }
        cursors.put(dim, sensors.isEmpty() ? 0 : (start + inspected) % sensors.size());
        readings.values().removeIf(row -> now < row.last || now - row.last > policy().contactLifetime);
    }
    private void clearReadings(UUID sensor) { readings.keySet().removeIf(key -> key.startsWith(sensor + "/")); }
    private void observe(WorldServer world, UidLedger ledger, NBTTagCompound sensor, SimulationData.Site site,
                         Entity actor, BlockPos position, boolean strong) {
        long now = now(world); String key = sensor.getUniqueId("Id") + "/" + actor.getUniqueID();
        Reading reading = readings.get(key);
        if (reading == null || now < reading.last || now - reading.last > 40) {
            if (readings.size() >= 4096) return;
            reading = new Reading(position, now); readings.put(key, reading);
        }
        boolean moved = reading.position.distanceSq(position) >= 1;
        if (strong || moved) { if (reading.lastCount != now) { reading.count++; reading.lastCount = now; } reading.last = now; }
        reading.position = position;
        if (!strong && (!moved || reading.count < policy().movementReadings || now - reading.first < policy().movementTicks)) return;
        core.warfare().board().observe(new ThreatBoard.Observation(actor.getUniqueID(), sensor.getUniqueId("Id"), site.owner,
                world.provider.getDimension(), ThreatBoard.Kind.UNDERGROUND, ThreatBoard.Sensor.SEISMIC, ThreatBoard.Iff.HOSTILE,
                new Vec3d(position).add(.5, .5, .5), Vec3d.ZERO, world.getTotalWorldTime(), strong ? .9 : .7), world.getTotalWorldTime());
        for (NBTTagCompound op : ledger.operations()) if (op.getUniqueId("Site").equals(site.id) && UidLedger.holds(op)) {
            if (op.getUniqueId("Target").equals(actor.getUniqueID()) && UidLedger.State.BURROWING.name().equals(op.getString("State"))) {
                op.setLong("Goal", position.toLong()); op.setLong("ContactAt", now); ledger.update(op);
            }
            return;
        }
        dispatch(world, sensor, site, actor, position);
    }
    private void dispatch(WorldServer world, NBTTagCompound sensor, SimulationData.Site site, Entity actor, BlockPos goal) {
        UUID sensorId = sensor.getUniqueId("Id"), id = UUID.randomUUID();
        try {
            if (!HbmUidCharge.ready()) throw new IllegalStateException("verified HBM mining-charge protection unavailable");
            BlockPos mouth = BlockPos.fromLong(sensor.getLong("Pos")).down();
            if (!UidTerrain.passable(world, mouth) && !UidTerrain.permits(world, mouth)) throw new IllegalStateException("launcher mouth protected or blocked");
            if (UidRoute.find(world, mouth, goal).isEmpty()) throw new IllegalStateException("no loaded safe burrow route");
            if (!core.warfare().admit(world, "uid/" + id, site.owner, world.provider.getDimension(), MissionBudget.Category.OTHER, goal, true))
                throw new IllegalStateException("shared faction/dimension admission or target grid busy");
            UidLedger ledger = UidLedger.get(world); ledger.reserve(id, sensorId, actor.getUniqueID(), goal, now(world), policy());
            UidLedger.flush(world);
            if (!UidTerrain.passable(world, mouth) && (!UidTerrain.eventPermits(world, mouth) || !world.destroyBlock(mouth, false))) {
                ledger.state(id, UidLedger.State.FAILED, "launcher excavation denied"); UidLedger.flush(world); return;
            }
            EntityUidDrill drill = new EntityUidDrill(world); drill.bind(id);
            drill.setPosition(mouth.getX() + .5, mouth.getY() + .25, mouth.getZ() + .5);
            if (!world.spawnEntity(drill)) { ledger.state(id, UidLedger.State.FAILED, "entity spawn rejected; stock remains consumed"); }
            else {
                ClaimRegistry.get(world).claimEntity(world, drill, site.owner);
                world.getPerWorldStorage().saveAllData();
                ledger.state(id, UidLedger.State.BURROWING, "physical drill launched");
            }
            UidLedger.flush(world); holds.remove(sensorId);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            if (!Objects.equals(holds.put(sensorId, failure.getMessage()), failure.getMessage()))
                org.apache.logging.log4j.LogManager.getLogger("rdp_military_uid").info("UID sensor {} HOLD {}", sensorId, failure.getMessage());
        }
    }
    public boolean eligible(WorldServer world, SimulationData.Site site, Entity actor) {
        if (site == null || actor == null || actor.world != world || !actor.isEntityAlive() || !actor.isAddedToWorld()
                || actor instanceof FakePlayer || actor instanceof EntityUidDrill || "rdp:civilian_settlements".equals(site.owner)) return false;
        if (actor instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer)actor;
            boolean exempt = player.isSpectator() || player.capabilities.isCreativeMode || player.canUseCommand(4, "faction");
            String faction = com.rdp.militarycore.player.FactionPlayerCapability.get(player).getFactionId();
            boolean hostile = runtime.data().playerConflict(player.getUniqueID(), site.owner).status.isActive()
                    || faction != null && !faction.trim().isEmpty() && core.areHostile(site.owner, faction);
            return UidPolicy.playerThreat(exempt, hostile,
                    core.getSiteAuthorization().authorizedToEnter(player, runtime.data(), site, player.getPosition()));
        }
        if (actor instanceof IEntityOwnable) {
            UUID owner = ((IEntityOwnable)actor).getOwnerId();
            if (owner != null) {
                EntityPlayer player = world.getPlayerEntityByUUID(owner);
                return player != null && eligible(world, site, player);
            }
        }
        String faction = ClaimRegistry.get(world).getEntityOwner(world.provider.getDimension(), actor.getUniqueID());
        SimulationData.Asset asset = runtime.activeAsset(actor); if (asset != null) faction = asset.owner;
        return faction != null && !"rdp:civilian_settlements".equals(faction) && core.areHostile(site.owner, faction);
    }
    public boolean covered(WorldServer world, SimulationData.Site site, BlockPos origin, BlockPos pos) {
        int margin = policy().perimeter;
        if (pos.getY() >= site.bounds.min.getY() || pos.getX() < site.bounds.min.getX() - margin || pos.getX() > site.bounds.max.getX() + margin
                || pos.getZ() < site.bounds.min.getZ() - margin || pos.getZ() > site.bounds.max.getZ() + margin
                || origin.distanceSq(pos) > policy().range * policy().range || !world.isBlockLoaded(pos, false)) return false;
        // A roof above the tunnel distinguishes an underground vibration from open surface movement.
        for (int dy = 1; dy <= 12; dy++) {
            BlockPos roof = pos.up(dy); if (!world.isBlockLoaded(roof, false)) return false;
            if (world.getBlockState(roof).isFullBlock()) return true;
        }
        return false;
    }
    public String hold(WorldServer world, NBTTagCompound sensor) {
        if (!ready(world)) return "server state unavailable";
        SimulationData.Site site = runtime.data().getSite(sensor.getUniqueId("Site"));
        if (site == null || site.bounds.dimension != world.provider.getDimension() || !site.owner.equals(sensor.getString("Owner"))
                || !runtime.data().canUseSite(site.id) || !runtime.data().serviceAvailable(site.id)) return "site ownership/service unavailable";
        if (!core.warfare().weaponsFree(world, site)) return "site defense posture holds interception";
        BlockPos pos = BlockPos.fromLong(sensor.getLong("Pos"));
        if (!world.isBlockLoaded(pos, false)) return "sensor chunk unloaded";
        TileEntity tile = world.getTileEntity(pos);
        if (world.getBlockState(pos).getBlock() != UidBlocks.SENSOR || !(tile instanceof UidBlocks.SensorTile)
                || !sensor.getUniqueId("Id").equals(((UidBlocks.SensorTile)tile).sensor)) return "sensor destroyed or binding invalid";
        if (!world.isBlockPowered(pos)) return "sensor has no redstone power";
        return null;
    }
    public void commissionOneSite(WorldServer world) {
        List<SimulationData.Site> sites = new ArrayList<>(runtime.data().getSites()); if (sites.isEmpty()) return;
        int cursor = siteCursors.getOrDefault(world.provider.getDimension(), 0) % sites.size(); siteCursors.put(world.provider.getDimension(), cursor + 1);
        SimulationData.Site site = sites.get(cursor);
        if (site.bounds.dimension != world.provider.getDimension() || !runtime.data().canUseSite(site.id)
                || !runtime.data().serviceAvailable(site.id)) return;
        for (UidAnchor anchor : runtime.registeredSites().uidAnchors(site)) {
            try { commission(world, site, anchor); }
            catch (IllegalArgumentException | IllegalStateException failure) { holds.put(anchorId(site.id, anchor.id), failure.getMessage()); }
        }
    }
    public UUID commission(WorldServer world, SimulationData.Site site, UidAnchor anchor) {
        if (!ready(world) || site.bounds.dimension != world.provider.getDimension() || !runtime.data().canUseSite(site.id)
                || !runtime.data().serviceAvailable(site.id)) throw new IllegalStateException("site unavailable");
        UUID id = anchorId(site.id, anchor.id); UidLedger ledger = UidLedger.get(world); BlockPos pos = site.bounds.min.add(anchor.offset);
        if (!site.bounds.contains(pos) || !world.isBlockLoaded(pos, false) || !world.getWorldBorder().contains(pos))
            throw new IllegalStateException("sensor anchor outside loaded site");
        NBTTagCompound old = ledger.sensor(id);
        if (old != null) {
            ledger.commission(id, site.id, site.owner, world.provider.getDimension(), pos, anchor.stock, now(world));
            TileEntity tile = world.getTileEntity(pos);
            if (world.getBlockState(pos).getBlock() == UidBlocks.SENSOR && tile instanceof UidBlocks.SensorTile)
                ((UidBlocks.SensorTile)tile).bind(id);
            return id; // Bind an explicitly repaired block, never replace it or replenish stock.
        }
        String claim = ClaimRegistry.get(world).getBlockOwner(world.provider.getDimension(), pos);
        if (claim != null || !world.isAirBlock(pos) || world.getTileEntity(pos) != null || !world.isBlockLoaded(pos.down(), false)
                || !world.getBlockState(pos.down()).isFullBlock()) throw new IllegalStateException("sensor anchor occupied or unsupported");
        ledger.commission(id, site.id, site.owner, world.provider.getDimension(), pos, anchor.stock, now(world)); UidLedger.flush(world);
        if (!world.setBlockState(pos, UidBlocks.SENSOR.getDefaultState(), 3)) throw new IllegalStateException("sensor placement failed; reconcile anchor");
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof UidBlocks.SensorTile) || !((UidBlocks.SensorTile)tile).bind(id)) throw new IllegalStateException("sensor tile binding failed");
        return id;
    }
    public static UUID anchorId(UUID site, String anchor) {
        return UUID.nameUUIDFromBytes(("uid/" + site + "/" + anchor).getBytes(StandardCharsets.UTF_8));
    }
    public String describe(WorldServer world, UUID id, EntityPlayer player) {
        try { return describeReadable(world, id, player); }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable invalid) { return "UID ledger unavailable; interception held"; }
    }
    private String describeReadable(WorldServer world, UUID id, EntityPlayer player) {
        if (id == null || !ready(world)) return "UID sensor uncommissioned or service unavailable";
        NBTTagCompound sensor = UidLedger.get(world).sensor(id);
        if (sensor == null) return "UID sensor binding unavailable";
        SimulationData.Site site = runtime.data().getSite(sensor.getUniqueId("Site"));
        if (player != null && !player.canUseCommand(2, "factionwar") && (site == null
                || !core.getSiteAuthorization().authorizedToEnter(player, runtime.data(), site, player.getPosition()))) return "UID faction sensor; access denied";
        String hold = hold(world, sensor);
        return id + " owner=" + sensor.getString("Owner") + " range=" + policy().range + " drills=" + sensor.getInteger("Drills")
                + " charges=" + sensor.getInteger("Charges") + " " + (hold == null ? "POWERED" : "HOLD " + hold)
                + (holds.get(id) == null ? "" : "; " + holds.get(id));
    }
    public void restock(WorldServer world, UUID id, EntityPlayer player, int units) {
        if (!ready(world) || units < 1 || units > 64) throw new IllegalArgumentException("Invalid restock");
        if (!HbmUidCharge.ready()) throw new IllegalStateException("verified HBM mining charge unavailable");
        NBTTagCompound sensor = UidLedger.get(world).sensor(id);
        if (sensor == null || sensor.getInteger("Dimension") != world.provider.getDimension()
                || player.getDistanceSqToCenter(BlockPos.fromLong(sensor.getLong("Pos"))) > 64) throw new IllegalArgumentException("Stand near the sensor to restock");
        net.minecraft.item.Item charge = net.minecraft.item.Item.getItemFromBlock(com.hbm.blocks.ModBlocks.charge_miner);
        int cartridges = 0, charges = 0;
        for (ItemStack stack : player.inventory.mainInventory) { if (stack.getItem() == UidBlocks.CARTRIDGE) cartridges += stack.getCount(); if (stack.getItem() == charge) charges += stack.getCount(); }
        if (cartridges < units || charges < units) throw new IllegalArgumentException("Requires one UID cartridge and HBM mining charge per unit");
        UidLedger ledger = UidLedger.get(world);
        if (sensor.getInteger("Drills") + units > 64 || sensor.getInteger("Charges") + units > 64) throw new IllegalArgumentException("UID stock capacity is 64");
        // Consume and save the player first. A crash may lose materials but cannot duplicate them into stock.
        consume(player, UidBlocks.CARTRIDGE, units); consume(player, charge, units); player.inventory.markDirty();
        world.getMinecraftServer().getPlayerList().saveAllPlayerData();
        NBTTagCompound expected = player.writeToNBT(new NBTTagCompound());
        java.io.File saved = new java.io.File(world.getMinecraftServer().getWorld(0).getSaveHandler().getWorldDirectory(),
                "playerdata/" + player.getUniqueID() + ".dat");
        try (java.io.InputStream input = new java.io.FileInputStream(saved)) {
            NBTTagCompound durable = net.minecraft.nbt.CompressedStreamTools.readCompressed(input);
            if (!expected.getTagList("Inventory", 10).equals(durable.getTagList("Inventory", 10)))
                throw new IllegalStateException("player inventory save not acknowledged; UID stock not credited");
        } catch (java.io.IOException failure) { throw new IllegalStateException("player inventory save unavailable; UID stock not credited", failure); }
        ledger.restock(id, units); UidLedger.flush(world);
    }
    private static void consume(EntityPlayer player, net.minecraft.item.Item item, int units) {
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == item) { int n = Math.min(units, stack.getCount()); stack.shrink(n); units -= n; if (units == 0) return; }
    }
    public void cancel(WorldServer world, UUID id) {
        UidLedger ledger = UidLedger.get(world); NBTTagCompound op = ledger.operation(id);
        if (op == null || !UidLedger.holds(op) || op.getInteger("Dimension") != world.provider.getDimension()) throw new IllegalArgumentException("No active UID in this dimension");
        if (UidLedger.State.RECONCILE_NEEDED.name().equals(op.getString("State")) || UidLedger.State.DETONATING.name().equals(op.getString("State")))
            throw new IllegalArgumentException("Interrupted effect needs ledger reconciliation; cancellation cannot certify an outcome");
        ledger.state(id, UidLedger.State.CANCELLED, "operator cancellation; no stock refund"); UidLedger.flush(world);
        Entity entity = world.getEntityFromUuid(id); if (entity instanceof EntityUidDrill) entity.setDead();
    }
    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if (event.getWorld() instanceof WorldServer) {
            int dim = event.getWorld().provider.getDimension(); digs.removeIf(dig -> dig.dimension == dim);
            // Contacts must be reacquired after world unload. Keep the operation's remaining timers unchanged.
            readings.clear(); reconciled.remove(dim); cursors.remove(dim); siteCursors.remove(dim);
        }
    }
    public static long now(WorldServer world) { return world.getMinecraftServer().getWorld(0).getTotalWorldTime(); }
    private static final class Dig {
        final UUID actor; final int dimension; final BlockPos pos; final IBlockState before; final long tick;
        Dig(UUID actor, int dimension, BlockPos pos, IBlockState before, long tick) { this.actor = actor; this.dimension = dimension; this.pos = pos; this.before = before; this.tick = tick; }
    }
    private static final class Reading {
        final long first; long last, lastCount = -1; int count; BlockPos position;
        Reading(BlockPos position, long now) { this.position = position; first = last = now; }
    }
}

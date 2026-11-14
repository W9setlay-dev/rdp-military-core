package com.rdp.militarycore.campaign;

import net.minecraft.block.Block;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.UUID;

/** Validates native colony observations and runs the independent farmstead evacuation. */
public final class LivingPerimeter extends CommandBase {
    private static final Logger LOG = LogManager.getLogger("rdp_military_living_perimeter");
    private static final String SITE_TAG = "RdpPerimeterFarm";
    private static final double OBSERVATION_RANGE = 24;
    private AuthoredSites api;
    private boolean journalUnavailable;

    static BlockPos home(BlockPos origin) { return origin.add(2, 1, 2); }
    static BlockPos shelter(BlockPos origin) { return origin.add(10, 1, 2); }
    static BlockPos register(BlockPos origin) { return origin.add(10, 1, 3); }

    @Override
    public String getName() { return "rdpperimeter"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/rdpperimeter monitor | place <x> <y> <z>"; }

    @Override
    public int getRequiredPermissionLevel() { return 0; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!(sender.getEntityWorld() instanceof WorldServer)) throw new CommandException("Server world required");
        WorldServer world = (WorldServer) sender.getEntityWorld();
        LivingPerimeterData data = LivingPerimeterData.get(world);
        if (!data.readable()) throw new CommandException("Perimeter save requires recovery");
        if (args.length == 1 && "monitor".equals(args[0])) {
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            if (!eligible(player)) throw new CommandException("An active player must observe the colony");
            observe(world, data, player);
        } else if (args.length == 4 && "place".equals(args[0]) && sender.canUseCommand(4, getName())) {
            try {
                place(world, data, parseBlockPos(sender, args, 1, false));
                sender.sendMessage(new TextComponentString("Farmstead " + data.facility()
                        + (data.complete() ? " committed." : " submitted to Rewriter.")));
            } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException | IllegalStateException ex) {
                Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                throw new CommandException("Farmstead: %s", cause.getMessage());
            }
        } else {
            throw new WrongUsageException(getUsage(sender));
        }
    }

    private static void observe(WorldServer world, LivingPerimeterData data, EntityPlayerMP player)
            throws CommandException {
        if (data.completedQuest(player.getUniqueID())) {
            tell(player, "Proof already filed.");
            return;
        }
        Vec3d eyes = player.getPositionEyes(1);
        Vec3d end = eyes.add(player.getLookVec().scale(OBSERVATION_RANGE));
        AxisAlignedBB search = new AxisAlignedBB(eyes.x, eyes.y, eyes.z, end.x, end.y, end.z).grow(2);
        EntityLivingBase source = null;
        double distance = OBSERVATION_RANGE * OBSERVATION_RANGE;
        for (EntityLivingBase candidate : world.getEntitiesWithinAABB(EntityLivingBase.class, search)) {
            ResourceLocation id = EntityList.getKey(candidate);
            if (!candidate.isEntityAlive() || id == null || !LivingPerimeterData.colony(id.toString())
                    || !world.isBlockLoaded(candidate.getPosition())
                    || candidate.getEntityBoundingBox().calculateIntercept(eyes, end) == null
                    || !player.canEntityBeSeen(candidate)) continue;
            double candidateDistance = player.getDistanceSq(candidate);
            if (candidateDistance > distance) continue;
            source = candidate;
            distance = candidateDistance;
        }
        if (source == null) {
            throw new CommandException("Sight a live colony beckon within 24 blocks, or visit the farmstead refuge.");
        }
        if (data.monitor(player.getUniqueID(), source.getUniqueID(), EntityList.getKey(source).toString(),
                world.provider.getDimension(), source.getPosition(), world.getTotalWorldTime())) {
            tell(player, "Ecology data filed. The colony source was observed in place.");
        }
    }

    private AuthoredSites journal() throws ReflectiveOperationException {
        if (api == null) api = new AuthoredSites();
        return api;
    }

    private void place(WorldServer world, LivingPerimeterData data, BlockPos origin) throws ReflectiveOperationException {
        int dimension = world.provider.getDimension();
        UUID facility = LivingPerimeterData.facilityId(world.getSeed(), dimension, origin);
        if (data.provisioned() && !data.facility().equals(facility)) {
            throw new IllegalStateException("This save already has a farmstead");
        }
        if (data.complete()) return;
        OldFactoryData factory = OldFactoryData.get(world);
        if (factory.provisioned() && (factory.dimension() != dimension
                || factory.origin().distanceSq(origin) > 256 * 256)) {
            throw new IllegalStateException("Place the farmstead within 256 blocks of the Old Factory");
        }
        NBTTagCompound status = journal().status(world, OldFactoryData.job(facility, 1));
        if ("UNKNOWN_JOB".equals(status.getString("reason"))) {
            NBTTagList cells = new NBTTagList();
            for (int x = 0; x <= 12; x++) {
                for (int z = 0; z <= 4; z++) {
                    BlockPos column = origin.add(x, 0, z);
                    FieldStationLayout.checkColumn(world, column, 4);
                    for (int y = 0; y <= 3; y++) {
                        AuthoredSites.cell(cells, column.up(y), Blocks.AIR, block(x, y, z));
                    }
                }
            }
            FieldStationLayout.checkColumn(world, origin.add(2, 0, -1), 3);
            FieldStationLayout.checkColumn(world, origin.add(10, 0, 5), 3);
            status = journal().submit(world, origin, origin.add(12, 3, 4), facility, LivingPerimeterData.SITE, 1, cells);
        }
        if (!data.accept(dimension, origin, facility, status)) {
            throw new IllegalStateException(status.getString("status") + " " + status.getString("reason"));
        }
    }

    private static Block block(int x, int y, int z) {
        if (y == 0) return Blocks.COBBLESTONE;
        if (x == 10 && y == 1 && z == 3) return Blocks.BOOKSHELF;
        boolean house = x <= 3 || x >= 9;
        if (y == 3 && house) return Blocks.PLANKS;
        if (house && (z == 0 || z == 4) && x != 2 && x != 10) return Blocks.PLANKS;
        if (y < 3 && (x == 0 || x == 12) && z != 2) return Blocks.PLANKS;
        return Blocks.AIR;
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 10 != 0) return;
        WorldServer world = (WorldServer) event.world;
        if (world.getMinecraftServer().getWorld(0) == null) return;
        LivingPerimeterData data = LivingPerimeterData.get(world);
        if (!data.provisioned() || data.dimension() != world.provider.getDimension()
                || !world.isBlockLoaded(home(data.origin())) || !world.isBlockLoaded(shelter(data.origin()))) return;
        if (!data.complete() && !journalUnavailable) {
            try {
                NBTTagCompound job = journal().status(world, OldFactoryData.job(data.facility(), 1));
                data.accept(data.dimension(), data.origin(), data.facility(), job);
            } catch (ReflectiveOperationException | LinkageError ex) {
                journalUnavailable = true;
                LOG.warn("Could not read the farmstead placement journal", ex);
            }
        }
        if (data.complete() && !data.evacuated()) updateResident(world, data);
    }

    private static void updateResident(WorldServer world, LivingPerimeterData data) {
        BlockPos home = home(data.origin());
        EntityVillager resident = resident(world, data);
        if (resident == null) {
            if (data.spawned() || world.getEntityFromUuid(data.resident()) != null || !standable(world, home)
                    || !world.getEntitiesWithinAABBExcludingEntity(null,
                        new AxisAlignedBB(home, home.add(1, 2, 1))).isEmpty()) return;
            resident = new EntityVillager(world);
            resident.setUniqueId(data.resident());
            resident.getEntityData().setUniqueId(SITE_TAG, data.facility());
            resident.setCustomNameTag("Farmstead resident");
            resident.enablePersistence();
            resident.setNoAI(true);
            resident.setPosition(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            if (world.spawnEntity(resident)) data.establishResident();
            return;
        }
        data.establishResident();
        if (!data.dispatched()) return;
        BlockPos refuge = shelter(data.origin());
        if (!standable(world, refuge) || world.getBlockState(register(data.origin())).getBlock() != Blocks.BOOKSHELF) return;
        if (resident.getDistanceSq(refuge.getX() + 0.5, refuge.getY(), refuge.getZ() + 0.5) <= 1) {
            resident.getNavigator().clearPath();
            resident.setNoAI(true);
            data.arrive();
            return;
        }
        resident.setNoAI(false);
        resident.getNavigator().tryMoveToXYZ(refuge.getX() + 0.5, refuge.getY(), refuge.getZ() + 0.5, 0.65);
    }

    private static boolean standable(WorldServer world, BlockPos pos) {
        return world.isAirBlock(pos) && world.isAirBlock(pos.up()) && world.getBlockState(pos.down()).isFullCube();
    }

    private static EntityVillager resident(WorldServer world, LivingPerimeterData data) {
        Entity entity = world.getEntityFromUuid(data.resident());
        return entity instanceof EntityVillager && entity.isEntityAlive()
                && data.facility().equals(entity.getEntityData().getUniqueId(SITE_TAG)) ? (EntityVillager) entity : null;
    }

    @SubscribeEvent
    public void evacuate(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !(event.getTarget() instanceof EntityVillager)
                || !(event.getEntityPlayer() instanceof EntityPlayerMP) || !(event.getWorld() instanceof WorldServer)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        WorldServer world = (WorldServer) event.getWorld();
        Entity target = event.getTarget();
        if (!eligible(player) || player.getDistanceSq(target) > 36 || !player.canEntityBeSeen(target)) return;
        LivingPerimeterData data = LivingPerimeterData.get(world);
        if (!data.complete() || data.dimension() != world.provider.getDimension() || resident(world, data) != target) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        data.dispatch();
        tell(player, data.evacuated() ? "The resident is safe. Sign the refuge register."
                : "Evacuation started. Keep the way clear and meet the resident at the refuge.");
    }

    @SubscribeEvent
    public void signRegister(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || !(event.getWorld() instanceof WorldServer)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        WorldServer world = (WorldServer) event.getWorld();
        BlockPos pos = event.getPos();
        if (!eligible(player) || player.getDistanceSqToCenter(pos) > 36 || !world.isBlockLoaded(pos)
                || world.getBlockState(pos).getBlock() != Blocks.BOOKSHELF) return;
        LivingPerimeterData data = LivingPerimeterData.get(world);
        if (!data.complete() || data.dimension() != world.provider.getDimension()
                || !register(data.origin()).equals(pos)) return;
        Vec3d center = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        RayTraceResult sight = world.rayTraceBlocks(player.getPositionEyes(1), center);
        if (sight == null || !pos.equals(sight.getBlockPos())) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (data.completedQuest(player.getUniqueID())) {
            tell(player, "Proof already filed.");
        } else if (!data.evacuated()) {
            tell(player, "The resident has yet to reach the refuge.");
        } else {
            try {
                NBTTagCompound job = journal().status(world, OldFactoryData.job(data.facility(), 1));
                if (data.accept(data.dimension(), data.origin(), data.facility(), job)
                        && data.muster(player.getUniqueID(), world.getTotalWorldTime())) {
                    tell(player, "Ecology data filed. The resident reached the refuge and the evacuation is recorded.");
                    return;
                }
            } catch (ReflectiveOperationException | LinkageError failure) {
                LOG.warn("Could not verify the farmstead placement journal", failure);
            }
            tell(player, "The refuge register could not be verified.");
        }
    }

    private static boolean eligible(EntityPlayerMP player) {
        return !(player instanceof FakePlayer) && player.isEntityAlive() && !player.isSpectator();
    }

    private static void tell(EntityPlayerMP player, String message) {
        player.sendMessage(new TextComponentString("The Living Perimeter | " + message));
    }
}

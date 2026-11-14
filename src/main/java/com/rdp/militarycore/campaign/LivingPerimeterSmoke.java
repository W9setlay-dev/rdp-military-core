package com.rdp.militarycore.campaign;

import betterquesting.api.api.QuestingAPI;
import betterquesting.api.questing.IQuest;
import betterquesting.api.questing.tasks.ITask;
import betterquesting.questing.QuestDatabase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.UUID;

/** Opt-in verification of both normal Survival interactions in isolated worlds. */
@SideOnly(Side.CLIENT)
public final class LivingPerimeterSmoke {
    private static final String NATIVE_SAVE = "RDP_V3_PERIMETER_NATIVE_SMOKE";
    private static final String FARM_SAVE = "RDP_V3_PERIMETER_FARM_SMOKE";
    private static final Logger LOG = LogManager.getLogger("rdp_living_perimeter_smoke");
    private static final int QUEST = CampaignReceiptTask.LIVING_PERIMETER_QUEST_ID;
    private int session;
    private int ticks;
    private int imported = -1;
    private boolean launched;
    private boolean paused;
    private volatile boolean queued;
    private volatile boolean finished;
    private volatile boolean failed;

    public static void registerIfRequested() {
        Minecraft client = Minecraft.getMinecraft();
        if (new File(client.gameDir, "rdp-v3-living-perimeter-smoke.request").isFile()) {
            MinecraftForge.EVENT_BUS.register(new LivingPerimeterSmoke());
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        try {
            if (failed || (finished && session == 3)) {
                if (!failed) LOG.info("RDP_PERIMETER_PASS");
                client.gameSettings.pauseOnLostFocus = paused;
                MinecraftForge.EVENT_BUS.unregister(this);
                client.shutdown();
                return;
            }
            if (finished) {
                client.world.sendQuittingDisconnectingPacket();
                client.loadWorld(null);
                client.displayGuiScreen(new GuiMainMenu());
                session++;
                ticks = 0;
                launched = false;
                finished = false;
                return;
            }
            if (!launched && client.world == null && client.currentScreen instanceof GuiMainMenu && ++ticks >= 40) {
                if (session == 0) {
                    paused = client.gameSettings.pauseOnLostFocus;
                    client.gameSettings.pauseOnLostFocus = false;
                }
                launched = true;
                ticks = 0;
                WorldSettings settings = new WorldSettings(730068L, GameType.SURVIVAL, false, false, WorldType.FLAT);
                settings.enableCommands();
                String save = save(session);
                client.launchIntegratedServer(save, save, settings);
            }
            IntegratedServer server = client.getIntegratedServer();
            if (server == null || client.world == null || client.player == null) return;
            if (++ticks > 3600) throw new IllegalStateException("Timed out in perimeter smoke world " + session);
            if (!queued && ticks >= 120 && ticks % 20 == 0) {
                queued = true;
                int current = session;
                server.addScheduledTask(() -> {
                    try {
                        finished = step(server, current);
                    } catch (Exception | LinkageError failure) {
                        fail(failure);
                    } finally {
                        queued = false;
                    }
                });
            }
        } catch (Exception | LinkageError failure) {
            fail(failure);
        }
    }

    private static String save(int session) { return session < 2 ? NATIVE_SAVE : FARM_SAVE; }

    private boolean step(IntegratedServer server, int current) {
        require(save(current).equals(server.getFolderName()), "Unexpected smoke world");
        if (server.getPlayerList().getPlayers().isEmpty()) return false;
        EntityPlayerMP player = server.getPlayerList().getPlayers().get(0);
        WorldServer world = server.getWorld(0);
        LivingPerimeterData data = LivingPerimeterData.get(world);
        require(!player.isCreative() && !player.isSpectator(), "Survival player required");
        if (imported != current) {
            if (current % 2 == 0) {
                require(run(server, player, "bq_admin default load rdp_perimeter_input") == 1, "Questbook did not import");
                UUID user = QuestingAPI.getQuestingUUID(player);
                task().setComplete(user);
                require(!task().isComplete(user), "Native task bypassed Military evidence");
            }
            imported = current;
        }
        if (current % 2 == 1) {
            require((current == 1 ? LivingPerimeterData.MONITOR : LivingPerimeterData.EVACUATE)
                    .equals(data.path(player.getUniqueID())), "Proof did not reload");
            if (current == 3) {
                Entity resident = world.getEntityFromUuid(data.resident());
                if (resident == null) return false;
                require(data.evacuated() && resident.getPosition().distanceSq(LivingPerimeter.shelter(data.origin())) <= 2,
                        "Evacuated resident did not reload at the refuge");
                require(clickRegister(world, player, data) == EnumActionResult.SUCCESS, "Refuge replay failed");
            }
            if (!mirrored(player)) return false;
            LOG.info("RDP_PERIMETER_RELOAD: path={}", data.path(player.getUniqueID()));
            return true;
        }
        if (!data.completedQuest(player.getUniqueID())) {
            if (current == 0) observe(server, world, player, data);
            else if (!evacuate(server, world, player, data)) return false;
        }
        if (!mirrored(player)) return false;
        if (current == 2) {
            require(run(server, player, "bq_admin default save rdp_perimeter_roundtrip") == 1, "Questbook export failed");
            LOG.info("RDP_PERIMETER_BQ_ROUNDTRIP: id={} personal=true", QUEST);
        }
        return true;
    }

    private static void observe(IntegratedServer server, WorldServer world, EntityPlayerMP player, LivingPerimeterData data) {
        BlockPos sourcePos = world.getTopSolidOrLiquidBlock(player.getPosition().east(8));
        Entity source = EntityList.createEntityByIDFromName(new ResourceLocation("srparasites", "beckon_si"), world);
        require(source instanceof EntityLiving, "Native SRP beckon is unavailable");
        source.setPosition(sourcePos.getX() + 0.5, sourcePos.getY(), sourcePos.getZ() + 0.5);
        ((EntityLiving) source).setNoAI(true);
        ((EntityLiving) source).enablePersistence();
        require(world.spawnEntity(source), "Could not stage native SRP colony");
        aim(player, source, 30);
        require(run(server, player, "rdpperimeter monitor") == 0, "Distant source was accepted");
        aim(player, source, 7);
        BlockPos wall = sourcePos.west(3);
        for (int y = 0; y < 3; y++) world.setBlockState(wall.up(y), Blocks.BARRIER.getDefaultState());
        require(run(server, player, "rdpperimeter monitor") == 0, "Hidden source was accepted");
        for (int y = 0; y < 3; y++) world.setBlockToAir(wall.up(y));
        require(!data.completedQuest(player.getUniqueID()), "A rejected observation filed a proof");
        require(run(server, player, "rdpperimeter monitor") == 1, "Visible colony was rejected");
        require(run(server, player, "rdpperimeter monitor") == 1, "Observation replay was not handled");
        require(LivingPerimeterData.MONITOR.equals(data.path(player.getUniqueID())), "Native observation did not file");
        LOG.info("RDP_PERIMETER_NATIVE: source={} rangeAndSightRejected=true", source.getUniqueID());
    }

    private static void aim(EntityPlayerMP player, Entity target, int distance) {
        double pitch = -Math.atan2(target.posY + target.height * 0.5 - (target.posY + player.getEyeHeight()), distance);
        player.connection.setPlayerLocation(target.posX - distance, target.posY, target.posZ, -90,
                (float) (pitch * 180 / Math.PI));
    }

    private static boolean evacuate(IntegratedServer server, WorldServer world, EntityPlayerMP player, LivingPerimeterData data) {
        if (!data.provisioned()) {
            require(run(server, player, "rdpperimeter monitor") == 0, "Farmstead save unexpectedly had a colony signal");
            BlockPos origin = world.getTopSolidOrLiquidBlock(player.getPosition().east(20));
            require(run(server, player, "rdpperimeter place " + origin.getX() + " " + origin.getY() + " " + origin.getZ()) == 1,
                    "Farmstead placement failed");
            return false;
        }
        if (!data.complete() || !data.spawned()) return false;
        Entity resident = world.getEntityFromUuid(data.resident());
        if (resident == null) return false;
        if (!data.dispatched()) {
            clickRegister(world, player, data);
            require(!data.completedQuest(player.getUniqueID()), "Refuge register accepted proof before the evacuation");
            aim(player, resident, 1);
            require(player.interactOn(resident, EnumHand.MAIN_HAND) == EnumActionResult.SUCCESS && data.dispatched(),
                    "Normal villager interaction did not start evacuation");
            LOG.info("RDP_PERIMETER_DISPATCH: resident={}", data.resident());
        }
        if (!data.evacuated()) return false;
        require(resident.getPosition().distanceSq(LivingPerimeter.shelter(data.origin())) <= 2, "No resident at the refuge");
        require(clickRegister(world, player, data) == EnumActionResult.SUCCESS, "Refuge register rejected the player");
        require(LivingPerimeterData.EVACUATE.equals(data.path(player.getUniqueID())), "Evacuation proof did not file");
        clickRegister(world, player, data);
        LOG.info("RDP_PERIMETER_EVACUATED: site={} resident={} receipt={}", data.facility(), data.resident(), data.receipt());
        return true;
    }

    private static EnumActionResult clickRegister(WorldServer world, EntityPlayerMP player, LivingPerimeterData data) {
        BlockPos pos = LivingPerimeter.register(data.origin());
        player.inventory.setInventorySlotContents(player.inventory.currentItem, ItemStack.EMPTY);
        player.connection.setPlayerLocation(pos.getX() - 0.5, pos.getY(), pos.getZ() - 0.5, -45, 0);
        return player.interactionManager.processRightClickBlock(player, world, player.getHeldItemMainhand(),
                EnumHand.MAIN_HAND, pos, EnumFacing.WEST, 0, 0.5F, 0.5F);
    }

    private static ITask task() {
        IQuest quest = QuestDatabase.INSTANCE.getValue(QUEST);
        require(quest != null && quest.getTasks().size() == 1 && quest.getRewards().size() == 0, "Wrong native mirror shape");
        ITask task = quest.getTasks().getValue(0);
        require(task instanceof CampaignReceiptTask, "Wrong native mirror task");
        return task;
    }

    private static boolean mirrored(EntityPlayerMP player) {
        UUID user = QuestingAPI.getQuestingUUID(player);
        ITask task = task();
        require(!task.isComplete(new UUID(0L, 1L)), "Receipt leaked to another player");
        return task.isComplete(user) && QuestDatabase.INSTANCE.getValue(QUEST).isComplete(user);
    }

    private static int run(IntegratedServer server, EntityPlayerMP player, String command) {
        return server.getCommandManager().executeCommand(player, command);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private void fail(Throwable error) {
        LOG.error("RDP_PERIMETER_FAILED", error);
        failed = true;
    }
}

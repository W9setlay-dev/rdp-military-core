package com.rdp.militarycore.campaign;

import betterquesting.api.api.QuestingAPI;
import betterquesting.api.questing.IQuest;
import betterquesting.api.questing.tasks.ITask;
import betterquesting.questing.QuestDatabase;
import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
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
import net.vas.rdpcore.api.PhenomenonAPI;
import net.vas.rdpcore.phenomenon.IncidentRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.UUID;

/** Opt-in Survival verification of both factory proofs in disposable saves. */
@SideOnly(Side.CLIENT)
public final class OldFactorySmoke {
    private static final String SURVEY_SAVE = "RDP_V3_FACTORY_SURVEY_SMOKE";
    private static final String ARCHIVE_SAVE = "RDP_V3_FACTORY_ARCHIVE_SMOKE";
    private static final Logger LOG = LogManager.getLogger("rdp_old_factory_smoke");
    private static final int BQ_QUEST = CampaignReceiptTask.OLD_FACTORY_QUEST_ID;
    private final boolean questbook;
    private final boolean incident;
    private final boolean relay;
    private int session;
    private int imported = -1;
    private int ticks;
    private int stageWait;
    private boolean launched;
    private boolean paused;
    private volatile boolean queued;
    private volatile boolean finished;
    private volatile boolean failed;

    private OldFactorySmoke(boolean questbook, boolean incident, boolean relay) {
        this.questbook = questbook;
        this.incident = incident;
        this.relay = relay;
    }

    public static void registerIfRequested() {
        Minecraft client = Minecraft.getMinecraft();
        if (new File(client.gameDir, "rdp-v3-old-factory-smoke.request").isFile()) {
            MinecraftForge.EVENT_BUS.register(new OldFactorySmoke(
                    new File(client.gameDir, "rdp-v3-old-factory-questbook.request").isFile(),
                    new File(client.gameDir, "rdp-v3-old-factory-incident.request").isFile(),
                    new File(client.gameDir, "rdp-v3-old-factory-relay.request").isFile()));
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        try {
            if (!failed && finished && relay && incident && session > 0) {
                if (client.player == null || !GameStageHelper.clientHasStage(client.player, ArchitecturalProbe.STAGE)) {
                    if (++stageWait > 120) throw new IllegalStateException("Probe stage did not reach the client");
                    return;
                }
                LOG.info("RDP_OLD_FACTORY_CLIENT_STAGE: session={}", session);
                stageWait = 0;
            }
            if (failed || (finished && session == 2)) {
                if (!failed) LOG.info("RDP_OLD_FACTORY_SMOKE_PASS");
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
                WorldSettings settings = new WorldSettings(730067L, GameType.SURVIVAL, false, false, WorldType.FLAT);
                settings.enableCommands();
                String save = session == 2 ? ARCHIVE_SAVE : SURVEY_SAVE;
                client.launchIntegratedServer(save, save, settings);
            }
            IntegratedServer server = client.getIntegratedServer();
            if (server == null || client.world == null || client.player == null) return;
            if (++ticks > 3600) throw new IllegalStateException("Timed out in factory smoke world");
            if (!queued && ticks >= 120 && ticks % 20 == 0) {
                queued = true;
                int current = session;
                server.addScheduledTask(() -> {
                    try {
                        finished = step(server, current);
                    } catch (Exception | LinkageError ex) {
                        fail(ex);
                    } finally {
                        queued = false;
                    }
                });
            }
        } catch (Exception | LinkageError ex) {
            fail(ex);
        }
    }

    private boolean step(IntegratedServer server, int current) {
        String expected = current == 2 ? ARCHIVE_SAVE : SURVEY_SAVE;
        require(expected.equals(server.getFolderName()), "Unexpected smoke world");
        if (server.getPlayerList().getPlayers().isEmpty()) return false;
        EntityPlayerMP player = server.getPlayerList().getPlayers().get(0);
        WorldServer world = server.getWorld(0);
        require(!player.isCreative() && !player.isSpectator(), "Survival player required");
        OldFactoryData data = OldFactoryData.get(world);
        if (questbook && imported != current) {
            if (current != 1) {
                command(server, player, "bq_admin default load rdp_old_factory_input");
                ITask task = questTask();
                UUID user = QuestingAPI.getQuestingUUID(player);
                task.setComplete(user);
                require(!task.isComplete(user), "Native setComplete bypassed the Military receipt");
            }
            imported = current;
        }
        if (current == 2) return archive(server, world, player, data);
        if (incident && current == 0 && !data.provisioned()) {
            GameStageHelper.addStage(player, ArchitecturalProbe.STAGE);
            require(GameStageHelper.hasStage(player, ArchitecturalProbe.STAGE), "Could not stage the spoofed reward");
            require(server.getCommandManager().executeCommand(player, "rdparchitecturalprobe") == 0,
                    "The GameStage alone unlocked the journal");
            GameStageHelper.removeStage(player, ArchitecturalProbe.STAGE);
            LOG.info("RDP_OLD_FACTORY_STAGE_SPOOF_REJECTED");
        }
        if (current == 1) {
            require(data.complete(3) && OldFactoryData.SURVEY.equals(data.path(player.getUniqueID())),
                    "Survey and revisions did not reload");
            if (questbook && !questMirrored(player)) return false;
            if (relay) checkRelayReload(world, player);
            if (incident) {
                require(GameStageHelper.hasStage(player, ArchitecturalProbe.STAGE), "Login did not reconcile the missing stage");
                command(server, player, "rdparchitecturalprobe");
                IncidentRegistry.Admission replay = PhenomenonAPI.recordFactoryRevision(world, data.origin(), data.receipt(2));
                require(replay == IncidentRegistry.Admission.DUPLICATE, "Incident replay result was " + replay);
                LOG.info("RDP_OLD_FACTORY_INCIDENT_REPLAY: cause={} result={}",
                        OldFactoryData.job(data.facility(), 2), replay);
            }
            BlockPos survey = OldFactoryLayout.survey(data.origin());
            require(world.getBlockState(survey).getBlock() == Blocks.OBSIDIAN, "Physical scar did not reload");
            require(world.getBlockState(survey.east()).getBlock() == Blocks.IRON_BLOCK, "Repair did not reload");
            interact(player, world, survey);
            LOG.info("RDP_OLD_FACTORY_RELOAD: facility={} revision2={} revision3={} scar=obsidian",
                    data.facility(), data.receipt(2), data.receipt(3));
            return true;
        }
        if (!data.provisioned()) {
            BlockPos origin = origin(world, player.getPosition(), false);
            command(server, player, "rdpoldfactory place " + coordinates(origin));
            return false;
        }
        if (!data.complete(1)) return false;
        if (!data.submitted(2)) {
            command(server, player, "rdpoldfactory revise");
            return false;
        }
        if (!data.complete(2)) return false;
        BlockPos survey = OldFactoryLayout.survey(data.origin());
        if (!data.completedQuest(player.getUniqueID())) {
            if (relay) {
                repairSensor(player, world, data);
                require(!data.submitted(3), "Sensor repair bypassed the proof");
            }
            BlockPos decoy = survey.add(2, 0, 1);
            world.setBlockState(decoy, Blocks.OBSIDIAN.getDefaultState());
            interact(player, world, decoy);
            world.setBlockToAir(decoy);
            require(!data.completedQuest(player.getUniqueID()), "A decoy obsidian block filed a survey");
            LOG.info("RDP_OLD_FACTORY_DECOY_REJECTED");
            interact(player, world, survey);
            require(OldFactoryData.SURVEY.equals(data.path(player.getUniqueID())), "Survey did not file");
            interact(player, world, survey);
            LOG.info("RDP_OLD_FACTORY_SURVEY: facility={} revision2={}", data.facility(), data.receipt(2));
        }
        if (!data.submitted(3)) {
            if (relay) {
                repairSensor(player, world, data);
                require(data.submitted(3), "Survival sensor did not request revision 3");
                LOG.info("RDP_OLD_FACTORY_SENSOR_SUBMITTED");
            } else {
                command(server, player, "rdpoldfactory revise");
            }
        }
        if (!data.complete(3) || (questbook && !questMirrored(player))) return false;
        if (relay && !checkRelay(server, world, player, data)) return false;
        if (incident) {
            UUID cause = OldFactoryData.job(data.facility(), 2);
            IncidentRegistry.Entry completed = PhenomenonAPI.getCampaignData(world).getIncidents().get(cause);
            if (completed == null) return false;
            require(completed.getStatus() == IncidentRegistry.Status.COMPLETED, "Physical incident was not completed");
            require(PhenomenonAPI.recordFactoryRevision(world, data.origin(), new String(new char[64]).replace('\0', '0'))
                    == IncidentRegistry.Admission.UNKNOWN_SOURCE, "Core accepted a spoofed owner receipt");
            require(GameStageHelper.hasStage(player, ArchitecturalProbe.STAGE), "Survey did not grant the probe stage");
            command(server, player, "rdparchitecturalprobe");
            LOG.info("RDP_OLD_FACTORY_INCIDENT_LIVE: cause={} stage={}", cause, ArchitecturalProbe.STAGE);
            GameStageHelper.removeStage(player, ArchitecturalProbe.STAGE);
            require(!GameStageHelper.hasStage(player, ArchitecturalProbe.STAGE), "Stage was not removed before reload");
        }
        if (questbook) {
            command(server, player, "bq_admin default save rdp_old_factory_roundtrip");
            LOG.info("RDP_OLD_FACTORY_BQ_ROUNDTRIP: id={} personalReceipt=true", BQ_QUEST);
        }
        return true;
    }

    private boolean archive(IntegratedServer server, WorldServer world, EntityPlayerMP player, OldFactoryData data) {
        require(!data.provisioned(), "Archive fixture requires an absent factory");
        FieldStationData station = FieldStationData.get(world);
        if (!station.isProvisioned()) {
            command(server, player, "rdpfieldstation place " + coordinates(origin(world, player.getPosition(), true)));
            return false;
        }
        if (!station.isComplete()) return false;
        boolean alreadyFiled = data.completedQuest(player.getUniqueID());
        BlockPos shelf = FieldStationLayout.archive(station.origin());
        if (!alreadyFiled) {
            player.setSneaking(true);
            try {
                interact(player, world, shelf);
                require(OldFactoryData.ARCHIVE.equals(data.path(player.getUniqueID())), "Archive did not file");
                interact(player, world, shelf);
            } finally {
                player.setSneaking(false);
            }
        }
        if (questbook && !questMirrored(player)) return false;
        if (incident) {
            require(GameStageHelper.hasStage(player, ArchitecturalProbe.STAGE), "Manifest did not grant the probe stage");
            command(server, player, "rdparchitecturalprobe");
            require(PhenomenonAPI.getCampaignData(world).getIncidents().getEntries().stream()
                    .noneMatch(entry -> "old_factory_revision_2".equals(entry.request.rule)),
                    "The alternate proof produced a physical factory incident");
            LOG.info("RDP_OLD_FACTORY_ARCHIVE_REWARD: stage={}", ArchitecturalProbe.STAGE);
        }
        LOG.info("RDP_OLD_FACTORY_ARCHIVE: station={} factory=absent", station.facility());
        return true;
    }

    private static void repairSensor(EntityPlayerMP player, WorldServer world, OldFactoryData data) {
        ItemStack held = player.getHeldItemMainhand();
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.REDSTONE));
        player.setSneaking(true);
        try {
            interact(player, world, OldFactoryLayout.sensor(data.origin()));
        } finally {
            player.setSneaking(false);
            player.setHeldItem(EnumHand.MAIN_HAND, held);
        }
    }

    private static boolean checkRelay(IntegratedServer server, WorldServer world, EntityPlayerMP player,
                                      OldFactoryData factory) {
        RducRelayData data = RducRelayData.get(world);
        if (!data.provisioned()) {
            BlockPos origin = factory.origin().south(14);
            command(server, player, "rdprducrelay place " + coordinates(origin));
            return false;
        }
        if (!data.complete()) return false;
        BlockPos console = RducRelay.console(data.origin());
        useConsole(player, world, console);
        require(!data.hasReports(), "The unpowered relay captured transmissions");
        world.setBlockState(console.east(), Blocks.REDSTONE_BLOCK.getDefaultState());
        require(world.isBlockPowered(console), "Redstone did not power the relay");
        useConsole(player, world, console);
        require(data.hasReports(), "Powered console did not capture both reports");
        LOG.info("RDP_OLD_FACTORY_RELAY_REPORTS: site={} factory={}", data.facility(), factory.facility());
        return true;
    }

    private static void checkRelayReload(WorldServer world, EntityPlayerMP player) {
        RducRelayData data = RducRelayData.get(world);
        require(data.complete() && data.hasReports(), "Relay or its reports did not reload");
        BlockPos console = RducRelay.console(data.origin());
        world.setBlockToAir(console.east());
        require(!world.isBlockPowered(console), "Relay kept power after disconnect");
        useConsole(player, world, console);
        require(data.hasReports(), "Relay power loss deleted the historical transmissions");
        world.setBlockState(console.east(), Blocks.REDSTONE_BLOCK.getDefaultState());
        useConsole(player, world, console);
        LOG.info("RDP_OLD_FACTORY_RELAY_RELOAD: site={} lossAndRestore=true", data.facility());
    }

    private static void useConsole(EntityPlayerMP player, WorldServer world, BlockPos target) {
        player.connection.setPlayerLocation(target.getX() + 2.5, target.getY(), target.getZ() + 0.5, 90, 0);
        ItemStack held = player.getHeldItemMainhand();
        player.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        try {
            EnumActionResult result = player.interactionManager.processRightClickBlock(
                    player, world, ItemStack.EMPTY, EnumHand.MAIN_HAND, target, EnumFacing.EAST, 1, 0.5F, 0.5F);
            require(result == EnumActionResult.SUCCESS, "Relay console interaction returned " + result
                    + " for " + world.getBlockState(target));
        } finally {
            player.setHeldItem(EnumHand.MAIN_HAND, held);
        }
    }

    private static ITask questTask() {
        IQuest quest = QuestDatabase.INSTANCE.getValue(BQ_QUEST);
        require(quest != null && quest.getTasks().size() == 1 && quest.getRewards().size() == 0,
                "Native quest must have a single receipt task and no rewards");
        ITask task = quest.getTasks().getValue(0);
        require(task instanceof CampaignReceiptTask, "Native quest did not load the receipt task");
        return task;
    }

    private static boolean questMirrored(EntityPlayerMP player) {
        ITask task = questTask();
        require(!task.isComplete(new UUID(0L, 1L)), "Receipt leaked to another player");
        UUID user = QuestingAPI.getQuestingUUID(player);
        return task.isComplete(user) && QuestDatabase.INSTANCE.getValue(BQ_QUEST).isComplete(user);
    }

    private static BlockPos origin(WorldServer world, BlockPos near, boolean station) {
        for (int dx = 12; dx <= 36; dx += 8) {
            for (int dz = -16; dz <= 16; dz += 8) {
                BlockPos sample = near.add(dx, 0, dz);
                if (!world.isBlockLoaded(sample)) continue;
                BlockPos origin = world.getTopSolidOrLiquidBlock(sample);
                try {
                    if (station) FieldStationLayout.checkTerrain(world, origin);
                    else OldFactoryLayout.checkTerrain(world, origin);
                    return origin;
                } catch (IllegalArgumentException rejected) {
                    // Try the next loaded patch.
                }
            }
        }
        throw new IllegalStateException("No suitable terrain near " + near);
    }

    private static void interact(EntityPlayerMP player, WorldServer world, BlockPos target) {
        player.connection.setPlayerLocation(target.getX() + 0.5, target.getY(), target.getZ() + 1.5F, 180, 0);
        player.interactionManager.processRightClickBlock(player, world, player.getHeldItemMainhand(),
                EnumHand.MAIN_HAND, target, EnumFacing.SOUTH, 0.5F, 0.5F, 1);
    }

    private static String coordinates(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void command(IntegratedServer server, EntityPlayerMP player, String text) {
        require(server.getCommandManager().executeCommand(player, text) == 1, "Command failed: " + text);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private void fail(Throwable ex) {
        LOG.error("RDP_OLD_FACTORY_SMOKE_FAILED", ex);
        failed = true;
    }
}

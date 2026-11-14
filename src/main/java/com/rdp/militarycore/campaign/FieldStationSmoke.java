package com.rdp.militarycore.campaign;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.UUID;

/** Client-driven test of the normal station entry points in a disposable world. */
@SideOnly(Side.CLIENT)
public final class FieldStationSmoke {
    private static final String SAVE = "RDP_V3_FIELD_STATION_SMOKE";
    private static final Logger LOG = LogManager.getLogger("rdp_field_station_smoke");
    private boolean launched;
    private boolean replay;
    private int menuTicks;
    private int clientTicks;
    private int finishTicks;
    private int dialogueTicks;
    private boolean originalPause;
    private volatile boolean queued;
    private volatile boolean interacted;
    private volatile boolean archiveReceived;
    private volatile boolean failed;
    private UUID facility;
    private UUID actorId;

    public static void registerIfRequested() {
        Minecraft client = Minecraft.getMinecraft();
        if (new File(client.gameDir, "rdp-v3-field-station-smoke.request").isFile()) {
            MinecraftForge.EVENT_BUS.register(new FieldStationSmoke());
        }
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent event) {
        if (replay && event.getMessage().getUnformattedText().startsWith("Foundation field station | Duty archive")) {
            archiveReceived = true;
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        try {
            if (failed || (archiveReceived && ++finishTicks >= 40)) {
                if (archiveReceived) LOG.info("RDP_FIELD_STATION_SMOKE_PASS: facility={} actor={}", facility, actorId);
                client.gameSettings.pauseOnLostFocus = originalPause;
                MinecraftForge.EVENT_BUS.unregister(this);
                client.shutdown();
                return;
            }
            if (!launched && client.currentScreen instanceof GuiMainMenu && client.world == null) {
                if (replay && ++menuTicks < 40) return;
                if (!replay) {
                    originalPause = client.gameSettings.pauseOnLostFocus;
                    client.gameSettings.pauseOnLostFocus = false;
                }
                launched = true;
                LOG.info("RDP_FIELD_STATION_SMOKE_LAUNCH: replay={}", replay);
                WorldSettings settings = new WorldSettings(730067L, GameType.SURVIVAL, false, false, WorldType.FLAT);
                settings.enableCommands();
                client.launchIntegratedServer(SAVE, "RDP V3 Field Station Smoke", settings);
            }
            IntegratedServer server = client.getIntegratedServer();
            if (server == null || client.world == null || client.player == null) return;
            if (++clientTicks > 2400 && !archiveReceived) throw new IllegalStateException("Timed out in station world");
            if (!replay && interacted && client.currentScreen != null
                    && client.currentScreen.getClass().getName().startsWith("noppes.npcs.client.gui.")
                    && client.currentScreen.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("dialog")) {
                if (++dialogueTicks < 4) return;
                LOG.info("RDP_FIELD_STATION_NATIVE_DIALOG: {}", client.currentScreen.getClass().getName());
                ScreenShotHelper.saveScreenshot(client.gameDir, "rdp-field-station-dialog.png",
                        client.displayWidth, client.displayHeight, client.getFramebuffer());
                client.world.sendQuittingDisconnectingPacket();
                client.loadWorld(null);
                client.displayGuiScreen(new GuiMainMenu());
                replay = true;
                launched = false;
                interacted = false;
                clientTicks = 0;
                return;
            }
            if (!interacted && !queued && clientTicks >= 120 && clientTicks % 20 == 0) {
                queued = true;
                final boolean reentry = replay;
                server.addScheduledTask(() -> {
                    try {
                        step(server, reentry);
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

    private void step(IntegratedServer server, boolean reentry) {
        if (!SAVE.equals(server.getFolderName())) throw new IllegalStateException("Wrong station smoke world");
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        EntityPlayerMP player = server.getPlayerList().getPlayers().get(0);
        WorldServer world = server.getWorld(0);
        FieldStationData site = FieldStationData.get(world);
        if (!site.isProvisioned()) {
            if (reentry) throw new IllegalStateException("Station ledger did not reload");
            BlockPos origin = chooseOrigin(world, player.getPosition());
            if (server.getCommandManager().executeCommand(player,
                    "rdpfieldstation place " + origin.getX() + " " + origin.getY() + " " + origin.getZ()) != 1) {
                throw new IllegalStateException("Placement command failed at " + origin);
            }
            return;
        }
        if (!site.isComplete() || !site.actorEstablished()) return;
        Entity actor = FieldStationNpc.find(world, site);
        if (actor == null) throw new IllegalStateException("Established actor is absent");
        long actors = world.getEntitiesWithinAABBExcludingEntity(null, new AxisAlignedBB(
                site.origin(), site.origin().add(7, 4, 7))).stream()
                .filter(entity -> FieldStationData.ACTOR.equals(entity.getEntityData().getString("RdpCampaignActor")))
                .count();
        if (actors != 1) throw new IllegalStateException("Expected exactly one station actor, found " + actors);
        BlockPos position = site.origin().add(3, 1, 3);
        player.connection.setPlayerLocation(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
        if (reentry) {
            if (!facility.equals(site.facility()) || !actorId.equals(actor.getUniqueID())) {
                throw new IllegalStateException("Site or actor identity changed across reload");
            }
            LOG.info("RDP_FIELD_STATION_RELOAD: facility={} actor={} count={}", facility, actorId, actors);
            actor.setDead();
            BlockPos archive = FieldStationLayout.archive(site.origin());
            player.interactionManager.processRightClickBlock(player, world, player.getHeldItemMainhand(),
                    EnumHand.MAIN_HAND, archive, EnumFacing.EAST, 1, 0.5F, 0.5F);
        } else {
            facility = site.facility();
            actorId = actor.getUniqueID();
            LOG.info("RDP_FIELD_STATION_ACTOR: facility={} actor={} count={}", facility, actorId, actors);
            player.interactOn(actor, EnumHand.MAIN_HAND);
        }
        interacted = true;
    }

    private static BlockPos chooseOrigin(WorldServer world, BlockPos near) {
        for (int dx = 12; dx <= 36; dx += 8) {
            for (int dz = -16; dz <= 16; dz += 8) {
                BlockPos sample = near.add(dx, 0, dz);
                if (!world.isBlockLoaded(sample)) continue;
                BlockPos origin = world.getTopSolidOrLiquidBlock(sample);
                try {
                    FieldStationLayout.checkTerrain(world, origin);
                    return origin;
                } catch (IllegalArgumentException rejected) {
                    // Try another loaded, clear patch of terrain.
                }
            }
        }
        throw new IllegalStateException("No clear field station patch near spawn " + near);
    }

    private void fail(Throwable ex) {
        LOG.error("RDP_FIELD_STATION_SMOKE_FAILED", ex);
        failed = true;
    }
}

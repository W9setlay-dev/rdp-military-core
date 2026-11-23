package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.MissionContract;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.DialogOption;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.entity.EntityNPCInterface;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Managed dialogue options are server-authored routes into Military Core's existing commands. */
public final class CustomNpcMissionGateway {
    private static final String MARKER = "rdp-military:";
    private static final Map<EntityPlayerMP, Session> SESSIONS = new WeakHashMap<>();

    private CustomNpcMissionGateway() { }

    private static boolean marked(String command) {
        return command != null && command.startsWith(MARKER);
    }

    private static boolean managed(Dialog dialog) {
        return dialog.options.values().stream().anyMatch(option -> marked(option.command));
    }

    public static boolean nativeQuestDisabled(Quest quest) {
        if (quest == null) return false;
        return marked(quest.command) || DialogController.instance != null
                && DialogController.instance.dialogs.values().stream()
                        .anyMatch(dialog -> dialog.quest == quest.id && managed(dialog));
    }

    public static void auditNativePayout(EntityPlayerMP player, int quest) {
        org.apache.logging.log4j.LogManager.getLogger("rdp_military_missions")
                .info("Native managed quest reward denied CAPABILITY_DISABLED actor={} nativeQuest={}",
                        player.getUniqueID(), quest);
    }

    public static boolean refusesNativeDialogue(Dialog dialog) {
        return managed(dialog) && (dialog.hasQuest() || dialog.command != null && !dialog.command.trim().isEmpty());
    }

    public static void open(EntityNPCInterface npc, EntityPlayer player, Dialog dialog) {
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (!(player instanceof EntityPlayerMP) || runtime == null || !runtime.belongsToServer(player.world)) return;
        EntityPlayerMP participant = (EntityPlayerMP) player;
        SESSIONS.remove(participant);
        if (!managed(dialog) || refusesNativeDialogue(dialog) || !boundAtSite(runtime, npc, participant)) return;
        MissionContract mission = runtime.data().currentMission(player.getUniqueID());
        SESSIONS.put(participant, new Session(npc.getUniqueID(), dialog.id, mission == null ? null : mission.id,
                player.world.getTotalWorldTime()));
    }

    public static boolean select(EntityNPCInterface npc, EntityPlayerMP player, Dialog dialog, DialogOption option) {
        if (!marked(option.command)) return managed(dialog);
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.belongsToServer(player.world)) return true;
        Session session = SESSIONS.remove(player);
        if (session == null || !session.npc.equals(npc.getUniqueID()) || session.dialog != dialog.id
                || player.world.getTotalWorldTime() - session.opened > 600
                || refusesNativeDialogue(dialog) || !boundAtSite(runtime, npc, player)
                || !option.isAvailable(player)) return true;
        String action = option.command.substring(MARKER.length()).trim();
        if (!action.matches("(list|inspect|report|repair|accept [a-z][a-z0-9_]{0,63})")) return true;
        if (action.equals("inspect") || action.equals("report") || action.equals("repair")) {
            MissionContract current = runtime.data().currentMission(player.getUniqueID());
            if (current == null || !current.id.equals(session.mission)) {
                MissionContract pinned = session.mission == null ? null : runtime.data().getMission(session.mission);
                if (pinned != null && pinned.player.equals(player.getUniqueID())) {
                    player.sendMessage(new TextComponentString(runtime.data().missionEligibility(
                            player.getUniqueID(), pinned).name()));
                }
                return true;
            }
        }
        player.getServerWorld().getMinecraftServer().getCommandManager().executeCommand(player, "faction mission " + action);
        return true;
    }

    private static boolean boundAtSite(SimulationRuntime runtime, EntityNPCInterface npc, EntityPlayerMP player) {
        if (npc.world != player.world || npc.isDead || !player.isEntityAlive() || player.isSpectator()
                || player.getDistanceSq(npc) > 36.0 || !runtime.isLoaded()) return false;
        SimulationData.Asset asset = runtime.activeAsset(npc);
        if (asset == null || !runtime.isVerifiedCustomNpc(npc)) return false;
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        return site != null && site.owner.equals(asset.owner) && site.bounds.dimension == player.dimension
                && site.bounds.contains(player.getPosition()) && site.bounds.contains(npc.getPosition());
    }

    private static final class Session {
        final UUID npc;
        final int dialog;
        final UUID mission;
        final long opened;

        Session(UUID npc, int dialog, UUID mission, long opened) {
            this.npc = npc;
            this.dialog = dialog;
            this.mission = mission;
            this.opened = opened;
        }
    }
}

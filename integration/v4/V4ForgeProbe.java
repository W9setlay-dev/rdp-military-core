package com.rdp.militarycore.fixture;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.faction.MissionEligibility.Decision;
import com.rdp.militarycore.simulation.MissionContract;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import noppes.npcs.NoppesUtilPlayer;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestData;

import java.io.IOException;
import java.util.UUID;

/** Separate test mod for a disposable, authenticated-localhost dedicated server. */
@Mod(modid = "rdpv4probe", name = "RDP V4 Forge Probe", version = "1",
        dependencies = "required-after:rdp-military-core;required-after:customnpcs", acceptableRemoteVersions = "*")
public final class V4ForgeProbe {
    private static final UUID SITE = UUID.fromString("00000000-0000-0000-0000-000000000441");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000442");
    private static final UUID SURVEY = UUID.fromString("00000000-0000-0000-0000-000000000443");

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) throws IOException {
        if (!Boolean.getBoolean("rdpv4.fixture")) return;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        SimulationData data = runtime.data();
        if (data.requiresMigration()) {
            System.out.println("RDP_V4_PROBE WAITING_FOR_EXPLICIT_MIGRATION");
            return;
        }
        boolean restart = data.getSite(SITE) != null;
        if (restart) {
            MissionContract prior = data.lastClosedMission(PLAYER);
            require(prior != null && prior.phase == MissionContract.Phase.SUSPENDED_HOSTILITY, "saved suspension");
            require(data.rducConflictRevision(PLAYER) == 1L, "saved political revision");
            require(data.missionEligibility(PLAYER, prior) == Decision.RDUC_HOSTILITY, "saved eligibility");
            require(data.getStanding(PLAYER, FactionIds.RDUC).credits == 0, "saved zero credit");
            System.out.println("RDP_V4_PROBE PASS restart suspended mission and zero credit " + prior.id);
            return;
        }

        data.registerSite(new SimulationData.Site(SITE,
                new SiteBounds(0, new BlockPos(2048, 60, 2048), new BlockPos(2063, 75, 2063)),
                "rpuc_forward_base", FactionIds.RDUC, 10));
        data.completeContract(SURVEY, PLAYER, SITE, FactionIds.RDUC, 0, 70, 70, 0);
        MissionContract mission = data.acceptMission(PLAYER, SITE,
                FactionCore.INSTANCE.getV2Config().current(), "rpuc_site_inspection", 100);
        data.progressMission(PLAYER, SITE, 101, MissionContract.Phase.INSPECTED);
        data.setRducConflict(PLAYER, Conflict.WAR, "rdp-v4-disposable-fixture", 102);
        denied(() -> data.progressMission(PLAYER, SITE, 103, MissionContract.Phase.COMPLETED));
        denied(() -> data.completeContract(mission.id, PLAYER, SITE, FactionIds.RDUC, 0, 0, 0, 50));
        require(data.getStanding(PLAYER, FactionIds.RDUC).credits == 0, "zero credit");
        require(data.getStanding(PLAYER, FactionIds.RDUC).reputation == 70, "standing is distinct from war");
        require(data.getSite(SITE).stock == 10, "stock conserved");
        System.out.println("RDP_V4_PROBE PASS runtime hostility, zero credit and stock conserved " + mission.id);
        verifyNativePayout();
    }

    private static void verifyNativePayout() {
        final int questId = 2147483001;
        FakePlayer participant = FakePlayerFactory.getMinecraft(DimensionManager.getWorld(0));
        QuestController controller = QuestController.instance;
        require(!controller.quests.containsKey(questId), "unused fixture quest ID");
        Quest quest = new Quest(null);
        quest.id = questId;
        quest.command = "rdp-military:accept rpuc_site_inspection";
        quest.rewardExp = 123;
        quest.rewardMoney = 123;
        controller.quests.put(questId, quest);
        PlayerData playerData = PlayerData.get(participant);
        try {
            PlayerQuestController.addActiveQuest(quest, participant, false);
            require(!playerData.questData.activeQuests.containsKey(questId), "managed quest admission blocked");
            playerData.questData.activeQuests.put(questId, new QuestData(quest));
            PlayerQuestController.setQuestFinished(quest, participant);
            require(!playerData.questData.finishedQuests.containsKey(questId), "managed quest finish blocked");
            NoppesUtilPlayer.questCompletion(participant, questId);
            require(playerData.questData.activeQuests.containsKey(questId)
                    && !playerData.questData.finishedQuests.containsKey(questId), "managed native payout intercepted");
            System.out.println("RDP_V4_PROBE PASS native CustomNPCs admission, finish and payout guarded");
        } finally {
            playerData.questData.activeQuests.remove(questId);
            controller.quests.remove(questId);
        }
    }

    private static void denied(SimulationData.Mutation<?> mutation) throws IOException {
        try {
            mutation.apply();
        } catch (IllegalArgumentException rejected) {
            require("RDUC_HOSTILITY".equals(rejected.getMessage()), "reason " + rejected.getMessage());
            return;
        }
        throw new IllegalStateException("Expected embargo denial");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new IllegalStateException("V4 Forge probe failed " + description);
    }
}

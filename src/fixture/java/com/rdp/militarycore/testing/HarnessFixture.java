package com.rdp.militarycore.testing;

import com.mojang.authlib.GameProfile;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.command.CommandException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.UUID;

/** Opt-in control-plane replay; no native combat result is asserted by this fixture. */
@Mod(modid = "rdpharnessfixture", version = "1.0", dependencies = "required-after:rdp-military-core")
public final class HarnessFixture {
    private static final UUID SITE = UUID.fromString("d22a2f6a-7431-47c8-94ac-3bfc1cf79098");
    private boolean complete;
    private int ticks;

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("rdp.harness.fixture")) MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent tick) {
        if (tick.phase != TickEvent.Phase.END || complete || ++ticks < 240) return;
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.isWritePending()) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        try {
            if (runtime.data().getSite(SITE) == null) {
                runtime.submit(() -> runtime.data().registerSite(new SimulationData.Site(SITE,
                        new SiteBounds(0, new BlockPos(0, 50, 0), new BlockPos(15, 90, 15)), "harness_site", "rdp:rduc", 2)));
                return;
            }
            FakePlayer operator = new FakePlayer(world, new GameProfile(UUID.fromString("6dcc92cb-8813-4d79-a727-027556d42f45"), "HarnessOperator")) {
                @Override public boolean canUseCommand(int permission, String command) { return permission <= 4; }
            };
            operator.interactionManager.setGameType(GameType.CREATIVE);
            operator.setPosition(8.5, 65, 8.5);
            FactionTests tests = core.getFactionTests();
            if (Boolean.getBoolean("rdp.harness.reopen")) {
                require(String.join(" ", tests.overview(operator)).contains("PERSISTENT"), "campaign binding after restart");
                require(String.join(" ", tests.overview(operator)).contains("Designated sites: 1"), "designated site after restart");
                require(tests.runIds(false).size() == 1, "one historical run, no replay");
                String report = tests.results(operator, tests.runIds(false).get(0), false).get(0);
                require(report.startsWith("BLOCKED "), "historical blocked state");
                require(report.contains("Observed transitions:"), "persisted timeline");
                tests.close();
                require(report.equals(tests.results(operator, tests.runIds(false).get(0), false).get(0)),
                        "terminal history must not accumulate elapsed time during shutdown");
                System.out.println("[harness-fixture] REOPEN_PASS binding, site, one run, timeline, no redispatch");
            } else {
                FakePlayer denied = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "DeniedOperator")) {
                    @Override public boolean canUseCommand(int permission, String command) { return false; }
                };
                try { tests.bindCampaign(denied); throw new IllegalStateException("unauthorized bind accepted"); }
                catch (CommandException expected) { /* Required negative control. */ }
                tests.bindCampaign(operator);
                tests.designateHere(operator);
                require(String.join(" ", tests.inspectHere(operator)).contains(SITE.toString()), "site inspection");
                String result = tests.run(operator, FactionTestFlight.SCENARIO, "aviation");
                require(result.startsWith("BLOCKED "), "missing fixture is blocked, never passed");
                String id = tests.runIds(false).get(0);
                require(tests.export(operator, id).contains(id), "local evidence export");
                require(tests.stop(operator, id).startsWith("BLOCKED "), "terminal stop is idempotent");
                require(String.join(" ", tests.performance(operator)).contains("Server tick p95"), "telemetry");
                System.out.println("[harness-fixture] TELEMETRY " + String.join(" ", tests.performance(operator)).replace('\n', ' '));
                System.out.println("[harness-fixture] INITIAL_PASS authorization, binding, site, inspection, blocked outcome, export, stop, telemetry");
            }
            complete = true;
            server.initiateShutdown();
        } catch (Throwable failure) {
            complete = true;
            System.out.println("[harness-fixture] FAIL " + failure);
            failure.printStackTrace();
            server.initiateShutdown();
        }
    }

    private static void require(boolean condition, String assertion) {
        if (!condition) throw new IllegalStateException(assertion);
    }
}

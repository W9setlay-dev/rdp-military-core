package com.rdp.militarycore.testing;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.simulation.CheckpointRecord;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class FactionTestCheckpoint {
    static final String SCENARIO = "frontline-checkpoint";
    private final CheckpointRecord record;

    private FactionTestCheckpoint(CheckpointRecord record) {
        this.record = record;
    }

    static FactionTestCheckpoint read(FactionCore core, SimulationRuntime runtime, Path world, Map<UUID, BlockPos> areas) {
        Properties rows = new Properties();
        try (Reader input = Files.newBufferedReader(world.resolve("rdp-faction-test-checkpoint.properties"), StandardCharsets.UTF_8)) {
            rows.load(input);
        } catch (IOException unavailable) {
            throw new IllegalArgumentException("The world has no readable rdp-faction-test-checkpoint.properties.");
        }
        UUID site = uuid(rows, "site");
        UUID defender = uuid(rows, "defenderSquad");
        UUID challenger = uuid(rows, "challengerSquad");
        SimulationData data = runtime.data();
        if (data.getCheckpoint(site) != null) throw new IllegalArgumentException("Choose a fresh objective without a checkpoint record.");
        SimulationData.Site objective = data.getSite(site);
        SquadRecord defense = data.getSquad(defender);
        SquadRecord attack = data.getSquad(challenger);
        if (objective == null || !data.canUseSite(site) || defense == null || attack == null
                || !data.squadCanOperate(defense) || !data.squadCanOperate(attack)
                || defense.members.isEmpty() || attack.members.isEmpty()
                || defense.order == SquadRecord.Order.STAND_DOWN || attack.order == SquadRecord.Order.STAND_DOWN
                || !objective.owner.equals(defense.faction) || !core.areHostile(defense.faction, attack.faction)) {
            throw new IllegalArgumentException("The objective needs two operational, hostile squads with standing orders and matching ownership.");
        }
        SimulationData.Site defenseHome = data.getSite(defense.site);
        SimulationData.Site attackHome = data.getSite(attack.site);
        BlockPos defensePost = pos(rows, "defensePost");
        BlockPos attackPost = pos(rows, "challengePost");
        if (!areas.containsKey(site) || !areas.containsKey(defense.site) || !areas.containsKey(attack.site)
                || site.equals(defense.site) || site.equals(attack.site) || defense.site.equals(attack.site)
                || defenseHome == null || attackHome == null || defenseHome.stock == 0 || attackHome.stock == 0
                || defenseHome.bounds.dimension != objective.bounds.dimension || attackHome.bounds.dimension != objective.bounds.dimension
                || !defenseHome.bounds.contains(defensePost) || !attackHome.bounds.contains(attackPost)
                || data.groundTransportReserved(defender) || data.groundTransportReserved(challenger)
                || data.checkpoints().stream().anyMatch(checkpoint -> !checkpoint.phase.terminal()
                        && (checkpoint.involves(defender) || checkpoint.involves(challenger)))) {
            throw new IllegalArgumentException("The objective and both squad homes must be distinct designated test sites. Check stock, posts, and existing squad assignments.");
        }
        return new FactionTestCheckpoint(runtime.previewCheckpoint(site, defender, challenger, pos(rows, "objective"),
                pos(rows, "relay"), defensePost, attackPost, false));
    }

    UUID site() { return record.site; }

    String description() {
        return "Checkpoint " + record.site + " at " + record.objective + ", defender " + record.defender
                + ", challenger " + record.challenger + ". Watch for movement, capture, relay commissioning, and a supply handover.";
    }

    CompletableFuture<Boolean> run(SimulationRuntime runtime) {
        return runtime.submit(() -> runtime.data().stageCheckpoint(record));
    }

    UUID encounter() { return record.encounterId(); }

    private static UUID uuid(Properties rows, String key) {
        try {
            return UUID.fromString(rows.getProperty(key, "").trim());
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Checkpoint preset needs a valid UUID for " + key + ".");
        }
    }

    private static BlockPos pos(Properties rows, String key) {
        String[] axes = rows.getProperty(key, "").trim().split("\\s*,\\s*");
        if (axes.length == 3) {
            try {
                return new BlockPos(Integer.parseInt(axes[0]), Integer.parseInt(axes[1]), Integer.parseInt(axes[2]));
            } catch (NumberFormatException invalid) {
                // Report the setting name with the expected format below.
            }
        }
        throw new IllegalArgumentException("Checkpoint preset needs x,y,z integer coordinates for " + key + ".");
    }
}

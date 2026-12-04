package com.rdp.militarycore.integration;

import com.rdp.militarycore.config.StructureCombatConfig;
import com.rdp.militarycore.config.StructureCombatConfig.Area;
import com.rdp.militarycore.config.StructureCombatConfig.Policy;
import com.rdp.militarycore.config.V3Profile;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StructureCombatTest {
    private static final UUID FACTORY = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DEPOT = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Rule public final TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void overlappingOperationsKeepTheirOwnBoundariesAndUseCurrentPoliticalAuthority() throws Exception {
        Path profile = directory.newFile("profile.json").toPath();
        String attacker = "\"attacker\":\"rdp:rduc\",\"dimension\":0,";
        String json = "{\"schema_version\":3,\"profile\":\"fixture\",\"notice_cooldown_ticks\":100,"
                + "\"notice_lifetime_ticks\":20,\"structure_combat\":{\"areas\":{"
                + "\"factory\":{\"policy\":\"bounded\"," + attacker + "\"site\":\"" + FACTORY
                + "\",\"min\":[0,0,0],\"max\":[4,8,4]},"
                + "\"front\":{\"policy\":\"war_zone\"," + attacker + "\"defender\":\"rdp:chaos_insurgency\","
                + "\"min\":[0,0,0],\"max\":[30,8,30]}},"
                + "\"objectives\":{\"" + FACTORY + "\":\"bounded\",\"" + DEPOT + "\":\"capture_only\"}}}";
        Files.write(profile, json.getBytes(StandardCharsets.UTF_8));
        StructureCombatConfig config = V3Profile.load(profile).structureCombat;
        Area bounded = config.areas.get("factory");
        Area zone = config.areas.get("front");
        BlockPos factory = new BlockPos(2, 4, 2);
        BlockPos depot = new BlockPos(5, 4, 2);
        BlockPos terrain = new BlockPos(7, 4, 2);
        String chaos = "rdp:chaos_insurgency";

        assertTrue(StructureCombat.resolve(config, bounded, 0, factory, FACTORY, Policy.BOUNDED,
                chaos, true, false).allowed);
        assertFalse(StructureCombat.resolve(config, zone, 0, factory, FACTORY, Policy.BOUNDED,
                chaos, true, false).allowed);
        assertFalse(StructureCombat.resolve(config, zone, 0, depot, DEPOT, Policy.CAPTURE_ONLY,
                chaos, true, false).allowed);
        assertFalse(StructureCombat.resolve(config, bounded, 0, factory, FACTORY, Policy.BOUNDED,
                "rdp:rduc", false, false).allowed);
        assertTrue(StructureCombat.resolve(config, zone, 0, terrain, null, null, chaos, true, false).allowed);
        assertFalse(StructureCombat.resolve(config, zone, 0, terrain, null, null, chaos, false, false).allowed);
    }
}

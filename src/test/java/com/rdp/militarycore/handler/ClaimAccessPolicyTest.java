package com.rdp.militarycore.handler;

import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.faction.FactionRelation;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ClaimAccessPolicyTest {
    @Test
    public void claimsNeverEnforceMiningOrOrdinaryBlockUse() {
        assertFalse(ClaimAccessPolicy.requiresExplicitPermission(SiteAction.BREAK_BLOCK));
        assertFalse(ClaimAccessPolicy.requiresExplicitPermission(SiteAction.USE_BLOCK));
        assertTrue(ClaimAccessPolicy.requiresExplicitPermission(SiteAction.USE_TILE));
        assertTrue(ClaimAccessPolicy.requiresExplicitPermission(SiteAction.USE_NETWORK));

        SiteAuthorization authorization = new SiteAuthorization(null);
        assertNull(authorization.denial(null, null, null, SiteAction.BREAK_BLOCK));
        assertNull(authorization.denial(null, null, null, SiteAction.USE_BLOCK));
    }

    @Test
    public void siteAuthorizationDoesNotSubscribeToPlayerBreakEvents() {
        for (Method method : SiteAuthorization.class.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(SubscribeEvent.class)) continue;
            Assert.assertFalse(method.getName(),
                    Arrays.asList(method.getParameterTypes()).contains(BlockEvent.BreakEvent.class));
        }
    }

    @Test
    public void onlyUidMayObserveBreakEventsAndNeverCancelPlayerMining() throws IOException {
        Path[] sourceFiles;
        try (Stream<Path> paths = Files.walk(Paths.get("src", "main", "java"))) {
            sourceFiles = paths.filter(path -> path.toString().endsWith(".java"))
                    .toArray(Path[]::new);
        }
        for (Path path : sourceFiles) {
            String source = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            if (path.endsWith("UidRuntime.java") || path.endsWith("UidTerrain.java")) {
                Assert.assertFalse(path.toString(), source.contains("setCanceled("));
            } else Assert.assertFalse(path.toString(), source.contains("BreakEvent"));
        }
    }

    @Test
    public void siteOwnerFactionIsAuthorizedWithoutAnAllianceRecord() {
        assertTrue(ClaimAccessPolicy.isAuthorized("rdp:rpuc", "rdp:rpuc", FactionRelation.NEUTRAL));
        assertTrue(ClaimAccessPolicy.isAuthorized("rdp:rduc", "rdp:rpuc", FactionRelation.ALLIED));
        assertFalse(ClaimAccessPolicy.isAuthorized("rdp:chaos", "rdp:rpuc", FactionRelation.NEUTRAL));
        assertFalse(ClaimAccessPolicy.isAuthorized(null, "rdp:rpuc", FactionRelation.ALLIED));
    }

    @Test
    public void protectedTileAccessRequiresAuthorityOnlyAtAnOperatingStaffedSite() {
        assertTrue(ClaimAccessPolicy.permitsProtectedTileUse(false, false, false, false, true));
        assertTrue(ClaimAccessPolicy.permitsProtectedTileUse(true, false, false, false, true));
        assertTrue(ClaimAccessPolicy.permitsProtectedTileUse(true, true, true, false, false));
        assertTrue(ClaimAccessPolicy.permitsProtectedTileUse(true, true, false, true, false));
        assertFalse(ClaimAccessPolicy.permitsProtectedTileUse(true, true, false, false, false));
        assertFalse(ClaimAccessPolicy.permitsProtectedTileUse(true, true, true, true, true));

        assertTrue(ClaimAccessPolicy.permitsResourceExtraction(true, false, false));
        assertTrue(ClaimAccessPolicy.permitsResourceExtraction(false, true, false));
        assertFalse(ClaimAccessPolicy.permitsResourceExtraction(false, false, false));
        assertFalse(ClaimAccessPolicy.permitsResourceExtraction(true, true, true));
    }
}

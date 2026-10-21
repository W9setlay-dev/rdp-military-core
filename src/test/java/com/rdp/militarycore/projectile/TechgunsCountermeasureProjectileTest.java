package com.rdp.militarycore.projectile;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TechgunsCountermeasureProjectileTest {
    @Test
    public void onlyAllowsTheServerSourceWorld() {
        assertTrue(ProjectileSpawnPolicy.isAllowed(true, false));
        assertFalse(ProjectileSpawnPolicy.isAllowed(true, true));
        assertFalse(ProjectileSpawnPolicy.isAllowed(false, false));
        assertFalse(ProjectileSpawnPolicy.isAllowed(false, true));
    }
}

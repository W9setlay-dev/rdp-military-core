package com.rdp.militarycore.integration;

import com.google.gson.JsonParser;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import static org.junit.Assert.*;

public class UidSiteConfigTest {
    private RcSiteConfig.Site site(String uid) {
        return new RcSiteConfig.Site(new JsonParser().parse("{\"id\":\"UID_Test\",\"faction\":\"rdp:rduc\",\"facility\":\"rpuc_forward_base\",\"natural\":true,\"dimensions\":[0]" + uid + "}").getAsJsonObject());
    }
    @Test public void oldSiteConfigurationsNeedNoUidMapping() { assertTrue(site("").uid.isEmpty()); }
    @Test public void explicitAnchorsParticipateInFootprintValidation() {
        RcSiteConfig.Site site = site(",\"uid\":[{\"id\":\"seismic\",\"offset\":[2,0,3],\"initialStock\":2}]");
        assertEquals(1, site.uid.size()); assertTrue(site.offsets().contains(new BlockPos(2, 0, 3)));
    }
    @Test public void invalidUidConfigCannotSilentlyEnableOrRefillAnchors() {
        for (String uid : new String[]{",\"uid\":[{\"id\":\"s\",\"offset\":[0,0,0],\"initialStock\":9}]",
                ",\"uid\":[{\"id\":\"s\",\"offset\":[0,0,0],\"freeRefill\":true}]"}) {
            try { site(uid); fail(); } catch (IllegalArgumentException expected) {}
        }
    }
}

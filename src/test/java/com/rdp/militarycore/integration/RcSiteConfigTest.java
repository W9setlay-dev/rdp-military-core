package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.Assert.*;

public class RcSiteConfigTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void exactIdsEventsAndDefensePadsAreRetained() throws Exception {
        RcSiteConfig config = read(site("PreparedBase",
                ",\"wartech\":[{\"id\":\"radar\",\"type\":\"RADAR_9S18\",\"offset\":[4,1,4],\"facing\":\"north\"}]"
                + ",\"defense\":{\"network\":\"frontier\",\"pads\":[\"radar\"],\"territoryRadius\":80}"
                + ",\"launches\":[{\"id\":\"recon\",\"trigger\":\"intrusion\",\"maxWaves\":2,"
                + "\"drones\":[{\"id\":\"uav\",\"offset\":[3,4,3],\"waypoint\":[3,6,8],\"facing\":\"south\"}]}]"));
        assertTrue(config.errors.isEmpty());
        assertFalse(config.sites.containsKey("preparedbase"));
        RcSiteConfig.Site site = config.sites.get("PreparedBase");
        assertTrue(site.defense.pads.contains("radar"));
        assertTrue(site.launches.get("recon").intrusion);
        assertEquals(2, site.launches.get("recon").maxWaves);
        assertTrue(site.offsets().contains(new BlockPos(3, 6, 8)));
    }

    @Test
    public void rejectsDuplicateIdsAndUnknownDefensePads() throws Exception {
        RcSiteConfig config = read(site("Same", "") + "," + site("Same", "") + ","
                + site("WrongPad", ",\"defense\":{\"network\":\"local\",\"pads\":[\"missing\"]}"));
        assertEquals(2, config.errors.size());
        assertTrue(config.sites.isEmpty());
    }

    @Test
    public void routineAnchorsAreIncludedInTemplateValidationAndRestrictedToTroops() throws Exception {
        String anchors = ",\"routine\":{\"duty\":[5,1,4],\"rest\":[4,1,4]}";
        RcSiteConfig config = read(site("Staffed",
                ",\"techguns\":[{\"id\":\"sentry\",\"type\":\"techguns:armysoldier\",\"role\":\"guard\","
                        + "\"offset\":[3,1,4],\"facing\":\"north\"" + anchors + "}]") + ","
                + site("Vehicle", ",\"wartech\":[{\"id\":\"radar\",\"type\":\"RADAR_9S18\","
                        + "\"offset\":[3,1,4],\"facing\":\"north\"" + anchors + "}]"));
        RcSiteConfig.Site staffed = config.sites.get("Staffed");
        assertTrue(staffed.offsets().contains(staffed.slots.get(0).routine.duty));
        assertTrue(staffed.offsets().contains(staffed.slots.get(0).routine.rest));
        assertEquals(1, config.errors.size());
        assertFalse(config.sites.containsKey("Vehicle"));
    }

    @Test
    public void nuclearPolicyRequiresAnAuthoredSiloAndBoundsTheLaunchLimit() throws Exception {
        String policy = ",\"nuclear\":{\"targetTemplate\":\"HostileOutpost\",\"maxLaunches\":";
        RcSiteConfig config = read(site("Prepared", ",\"anchors\":{\"nuclear_silo\":[8,13,8]}" + policy + "2}")
                + "," + site("NoSilo", policy + "1}")
                + "," + site("OverLimit", ",\"anchors\":{\"nuclear_silo\":[8,13,8]}" + policy + "9}"));
        RcSiteConfig.Nuclear nuclear = config.sites.get("Prepared").nuclear;
        assertEquals("HostileOutpost", nuclear.targetTemplate);
        assertEquals(2, nuclear.maxLaunches);
        assertEquals(24_000, nuclear.cooldownTicks);
        assertEquals(2, config.errors.size());
    }

    @Test
    public void operationJournalKeepsWaveAndCooldownAcrossReload() {
        UUID site = UUID.randomUUID();
        RegisteredSites.Journal data = new RegisteredSites.Journal("test");
        data.operation(site, "patrol", true).setInteger("Wave", 2);
        data.operation(site, "patrol", true).setLong("Next", 700);
        RegisteredSites.Journal reopened = new RegisteredSites.Journal("test");
        reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(2, reopened.operation(site, "patrol", false).getInteger("Wave"));
        assertEquals(700, reopened.operation(site, "patrol", false).getLong("Next"));
        assertEquals(0, reopened.operation(site, "different", false).getInteger("Wave"));
    }

    @Test
    public void coverageUsesTheStructureFootprintAndTerritoryRadius() {
        SimulationData.Site site = new SimulationData.Site(UUID.randomUUID(),
                new SiteBounds(0, new BlockPos(10, 5, 10), new BlockPos(20, 15, 20)),
                "rpuc_manufacturing", "rdp:rpuc", 0);
        assertTrue(SiteOperations.covers(site, 20.5, 20.5, 0));
        assertFalse(SiteOperations.covers(site, 24, 24, 0));
        assertTrue(SiteOperations.covers(site, 24, 24, 5));
        assertFalse(SiteOperations.covers(site, 24, 24, 4));
    }

    private RcSiteConfig read(String rows) throws Exception {
        Path file = folder.newFile().toPath();
        Files.write(file, ("{\"version\":1,\"sites\":[" + rows + "]}").getBytes(StandardCharsets.UTF_8));
        return RcSiteConfig.load(file);
    }

    private static String site(String id, String extra) {
        return "{\"id\":\"" + id + "\",\"faction\":\"rdp:rpuc\",\"facility\":\"rpuc_manufacturing\","
                + "\"natural\":true,\"dimensions\":[0]" + extra + "}";
    }
}

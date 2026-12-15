package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
import com.norwood.mcheli.helicopter.MCH_ItemHeli;
import com.norwood.mcheli.plane.MCP_ItemPlane;
import com.norwood.mcheli.tank.MCH_ItemTank;
import com.norwood.mcheli.wingman.mission.AutonomousState;
import com.norwood.mcheli.wingman.mission.TaxiRoute;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Assume;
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
    public void legacyDefensePadsUseTheirOwnNativeMagazineLimits() throws Exception {
        String pads = ",\"wartech\":[{\"id\":\"sam\",\"type\":\"PANTSIR_S2\",\"interceptors\":12,"
                + "\"offset\":[4,1,4],\"facing\":\"north\"},"
                + "{\"id\":\"radar\",\"type\":\"S400_RADAR\",\"offset\":[10,1,4],\"facing\":\"north\"}]"
                + ",\"defense\":{\"network\":\"legacy\",\"pads\":[\"sam\",\"radar\"],\"territoryRadius\":80}";
        RcSiteConfig pantsir = read(site("Legacy", pads));
        assertTrue(pantsir.errors.toString(), pantsir.errors.isEmpty());
        assertEquals(12, pantsir.sites.get("Legacy").slots.get(0).interceptors);
        assertFalse(read(site("Overflow", pads.replace("interceptors\":12", "interceptors\":13"))).errors.isEmpty());
        assertFalse(read(site("TorOverflow", pads.replace("PANTSIR_S2", "TOR_M1"))).errors.isEmpty());
        assertTrue(read(site("Tor", pads.replace("PANTSIR_S2", "TOR_M1")
                .replace("interceptors\":12", "interceptors\":8").replace("S400_RADAR", "RADAR_TRUCK"))).errors.isEmpty());
        assertFalse(read(site("WrongAmmo", pads.replace("PANTSIR_S2", "RADAR_TRUCK"))).errors.isEmpty());
    }

    @Test
    public void nativeNpcSlotsRetainAuthoredSelectorsAndFallbacks() throws Exception {
        String slots = ",\"npcs\":[{\"id\":\"authored\",\"type\":\"customnpcs:customnpc\",\"role\":\"guard\","
                + "\"existingName\":\"Authored guard\",\"clone\":\"Relay Guard\",\"cloneTab\":2,"
                + "\"offset\":[2,1,2],\"facing\":\"north\"},"
                + "{\"id\":\"recruit\",\"type\":\"wartecmod:garrison_npc\",\"role\":\"guard\","
                + "\"garrisonRole\":\"RIFLEMAN\",\"offset\":[3,1,2],\"facing\":\"north\"}]";
        RcSiteConfig config = read(site("Roster", slots));
        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Slot custom = config.sites.get("Roster").slots.get(0);
        assertEquals("Authored guard", custom.existingName);
        assertEquals("Relay Guard", custom.cloneName);
        assertEquals(2, custom.cloneTab);
        assertEquals("RIFLEMAN", config.sites.get("Roster").slots.get(1).garrisonRole);
        assertFalse(read(site("Misplaced", slots.replace("\"npcs\"", "\"techguns\""))).errors.isEmpty());
        assertFalse(read(site("Traversal", slots.replace("Relay Guard", "../Relay Guard"))).errors.isEmpty());
    }

    @Test
    public void registeredRostersAllowOnlyExplicitVehicleAdoptionAndRejectOverlappingSelectors() throws Exception {
        String row = "{\"id\":\"depot\",\"faction\":\"rdp:rduc\",\"facility\":\"rpuc_manufacturing\","
                + "\"dimensions\":[0],\"wartech\":[{\"id\":\"sam\",\"type\":\"OSA\",\"existingName\":\"Depot SAM\","
                + "\"offset\":[5,1,5],\"facing\":\"north\"}]}";
        assertTrue(readRegistered(row).errors.isEmpty());
        assertFalse(readRegistered(row + "," + row.replace("\"depot\"", "\"other\"")).errors.isEmpty());
        assertFalse(readRegistered(row.replace("\"existingName\":\"Depot SAM\",", "")).errors.isEmpty());
    }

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
    public void autonomyDefaultsConservativelyAndLinkedDefenseRequiresPoweredRadioConfiguration() throws Exception {
        RcSiteConfig manual = read(site("Manual", ""));
        assertTrue(manual.errors.toString(), manual.errors.isEmpty());
        assertEquals(RcSiteConfig.Autonomy.MANUAL, manual.sites.get("Manual").autonomy);

        String linked = ",\"autonomy\":\"LINKED\",\"anchors\":{\"radio\":[1,1,1]},"
                + "\"reports\":{\"range\":32,\"link\":\"forward\"},"
                + "\"wartech\":[{\"id\":\"radar\",\"type\":\"RADAR_9S18\","
                + "\"offset\":[4,1,4],\"facing\":\"north\"}],"
                + "\"defense\":{\"network\":\"forward\",\"pads\":[\"radar\"]}";
        RcSiteConfig enabled = read(site("Linked", linked));
        assertTrue(enabled.errors.toString(), enabled.errors.isEmpty());
        assertEquals(RcSiteConfig.Autonomy.LINKED, enabled.sites.get("Linked").autonomy);

        RcSiteConfig invalid = read(site("NoRadio", linked.replace(
                ",\"anchors\":{\"radio\":[1,1,1]},\"reports\":{\"range\":32,\"link\":\"forward\"}", "")));
        assertTrue(invalid.sites.isEmpty());
        assertEquals(1, invalid.errors.size());
    }

    @Test
    public void linkedDefenseRequiresBothAutonomyAndVerifiedRadioWhileLocalDefenseStaysLocal() {
        assertTrue(SiteOperations.canCoordinate(RcSiteConfig.Autonomy.LOCAL,
                RcSiteConfig.Autonomy.LOCAL, true, false));
        assertFalse(SiteOperations.canCoordinate(RcSiteConfig.Autonomy.MANUAL,
                RcSiteConfig.Autonomy.MANUAL, true, false));
        assertTrue(SiteOperations.canCoordinate(RcSiteConfig.Autonomy.LINKED,
                RcSiteConfig.Autonomy.LINKED, false, true));
        assertFalse(SiteOperations.canCoordinate(RcSiteConfig.Autonomy.LINKED,
                RcSiteConfig.Autonomy.LINKED, false, false));
        assertFalse(SiteOperations.canCoordinate(RcSiteConfig.Autonomy.LOCAL,
                RcSiteConfig.Autonomy.LINKED, false, true));
    }

    @Test
    public void nativeDefenseRequiresEnabledAutonomyAndAvailableSiteServices() {
        assertTrue(SiteOperations.shouldDeployDefense(true, RcSiteConfig.Autonomy.LOCAL, true));
        assertTrue(SiteOperations.shouldDeployDefense(true, RcSiteConfig.Autonomy.LINKED, true));
        assertFalse(SiteOperations.shouldDeployDefense(false, RcSiteConfig.Autonomy.LOCAL, true));
        assertFalse(SiteOperations.shouldDeployDefense(true, RcSiteConfig.Autonomy.MANUAL, true));
        assertFalse(SiteOperations.shouldDeployDefense(true, RcSiteConfig.Autonomy.LINKED, false));
    }

    @Test
    public void siteStrikesRequireFinitePinnedWarTechStockAndRejectHbmProvider() throws Exception {
        String iskander = ",\"strikes\":[{\"id\":\"iskander\",\"provider\":\"WARTECH_ISKANDER\","
                + "\"initialStock\":1,\"maxLaunches\":1,\"cooldownTicks\":24000,\"maxRange\":512}]";
        RcSiteConfig valid = read(factionSite("RducSite", "rdp:rduc", iskander));
        assertTrue(valid.errors.toString(), valid.errors.isEmpty());
        RcSiteConfig.Strike strike = valid.sites.get("RducSite").strikes.get("iskander");
        assertEquals("WARTECH_ISKANDER", strike.provider);
        assertEquals(1, strike.initialStock);
        assertEquals(1, strike.maxLaunches);
        assertEquals(512, strike.maxRange);

        RcSiteConfig invalid = read(factionSite("HbmSite", "rdp:rduc",
                iskander.replace("WARTECH_ISKANDER", "HBM_GENERIC")) + ","
                + factionSite("UnboundedStock", "rdp:chaos_insurgency",
                iskander.replace("\"initialStock\":1,\"maxLaunches\":1", "\"initialStock\":1,\"maxLaunches\":2")));
        assertTrue(invalid.sites.isEmpty());
        assertEquals(2, invalid.errors.size());
    }

    @Test
    public void manualOnlyAirfieldMappingDoesNotRequireCampaignOrEnableNaturalGeneration() throws Exception {
        RcSiteConfig config = read(manualSite("RDP_Snow_Airbase", false, ",\"optionalTemplate\":true"));

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("RDP_Snow_Airbase");
        assertNotNull(site);
        assertTrue(site.optionalTemplate);
        assertEquals("rdp:rduc", site.faction);
        assertEquals("rpuc_airfield", site.archetype);
        assertFalse(site.natural);
        assertTrue(site.manual);
        assertTrue(site.campaign.isEmpty());
        assertEquals(java.util.Collections.singleton(0), site.dimensions);
        assertTrue(site.slots.isEmpty());
        assertTrue(site.anchors.isEmpty());
    }

    @Test
    public void disabledUnassignedNavalMappingsArePreservedButNotActivated() throws Exception {
        String naval = "{\"id\":\"rdp_sea_lha\",\"faction\":null,\"facility\":\"naval_transport\","
                + "\"natural\":false,\"manual\":true,\"optionalTemplate\":true,\"dimensions\":[0],"
                + "\"naval\":{\"templates\":[\"rdp_sea_lha.rcst\",\"rdp_sea_lha_ocean.rcst\"],"
                + "\"commissioning\":\"DISABLED\",\"factionAssignment\":\"UNASSIGNED\"}}";
        RcSiteConfig config = read(naval);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        assertFalse(config.sites.containsKey("rdp_sea_lha"));
        assertEquals(1, config.disabledNavalMappings.size());
        assertEquals("rdp_sea_lha", config.disabledNavalMappings.get(0).id);
        assertEquals(2, config.disabledNavalMappings.get(0).templates.size());

        RcSiteConfig enabled = read(naval.replace("\"commissioning\":\"DISABLED\"", "\"commissioning\":\"ENABLED\""));
        assertTrue(enabled.sites.isEmpty());
        assertTrue(enabled.disabledNavalMappings.isEmpty());
        assertEquals(1, enabled.errors.size());
    }

    @Test
    public void activeInstanceSiteOverrideParsesWhenPathIsProvided() throws Exception {
        String path = System.getenv("RDP_MILITARY_RC_CONFIG");
        Assume.assumeTrue(path != null && !path.trim().isEmpty());
        RcSiteConfig config = RcSiteConfig.load(java.nio.file.Paths.get(path));
        assertTrue(config.errors.toString(), config.errors.isEmpty());
        assertTrue(config.sites.containsKey("militar"));
        assertTrue(config.sites.containsKey("Outpost"));
        assertTrue(config.sites.get("RDP_Snow_Airbase").optionalTemplate);
        assertEquals("rdp:rduc", config.sites.get("militar").faction);
        assertEquals("rdp:rduc", config.sites.get("Outpost").faction);
        assertEquals("rdp:chaos_insurgency", config.sites.get("factory").faction);
        assertEquals("rdp:chaos_insurgency", config.sites.get("HostileOutpost").faction);
        assertEquals("rdp:local_military_group", config.sites.get("puesto").faction);
        if (config.sites.containsKey("rdp_campaign_farmstead"))
            assertEquals("rdp:civilian_settlements", config.sites.get("rdp_campaign_farmstead").faction);
        assertEquals("rduc_forward_defense", config.sites.get("militar").defense.network);
        assertEquals("rduc_forward_defense", config.sites.get("Outpost").defense.network);
        assertEquals("rduc_air_defense", config.sites.get("basemilitar").defense.network);
        assertEquals(256, config.sites.get("basemilitar").defense.territoryRadius);
        assertEquals("chaos_forward_defense", config.sites.get("factory").defense.network);
        assertEquals("chaos_forward_defense", config.sites.get("HostileOutpost").defense.network);
        assertEquals("HostileOutpost", config.sites.get("rduc_strategic_silo_bunker").nuclear.targetTemplate);
        assertEquals("HostileOutpost", config.sites.get("nuclearsilo").nuclear.targetTemplate);
        assertTrue(config.sites.get("oil").nativeHbmOil);
        assertEquals(1, config.sites.get("puesto").slots.size());
        assertEquals(2, config.sites.get("oil").slots.size());
        assertTrue(config.sites.size() >= 8); // Optional campaign mappings vary across installed profiles.
        assertEquals(0, config.disabledNavalMappings.size());
    }

    @Test
    public void manualOnlyMappingsRejectNaturalCampaignAndCapabilitiesOnOptionalTemplates() throws Exception {
        RcSiteConfig config = read(manualSite("Natural", true, "") + ","
                + manualSite("Campaign", false, ",\"campaign\":\"" + RcSiteConfig.STATION + "\"") + ","
                + manualSite("Assets", false, ",\"optionalTemplate\":true,\"techguns\":[]"));

        assertTrue(config.sites.isEmpty());
        assertEquals(3, config.errors.size());
    }

    @Test
    public void requiredManualMappingsCanConfigureSiteCapabilities() throws Exception {
        RcSiteConfig config = read(manualSite("Relay", false, ",\"anchors\":{\"radio\":[1,1,1]},"
                + "\"reports\":{\"range\":32,\"link\":\"frontier\"}"));

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        assertEquals(new BlockPos(1, 1, 1), config.sites.get("Relay").anchors.get("radio"));
        assertEquals(32, config.sites.get("Relay").reportRange);
    }

    @Test
    public void parsesBoundedFiniteAbstractResourceAccountsWithoutInventingNativeUnits() throws Exception {
        RcSiteConfig config = read(site("OilField",
                ",\"abstractResources\":[{\"resource\":\"rdp:crude_oil\",\"initialReserve\":1200,"
                        + "\"capacity\":250,\"unitsPerInterval\":5,\"intervalTicks\":200},"
                        + "{\"resource\":\"rdp:spares\",\"initialReserve\":0,\"capacity\":80,"
                        + "\"unitsPerInterval\":0,\"intervalTicks\":200}]"));
        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("OilField");
        assertEquals(2, site.abstractResources.size());
        assertEquals("rdp:crude_oil", site.abstractResources.get(0).resource);
        assertEquals(1200, site.abstractResources.get(0).initialReserve);
        assertEquals(250, site.abstractResources.get(0).capacity);
        assertEquals(5, site.abstractResources.get(0).unitsPerInterval);
        assertEquals(200, site.abstractResources.get(0).intervalTicks);
        assertEquals(0, site.abstractResources.get(1).initialReserve);
    }

    @Test
    public void nativeHbmOilRequiresTroopAndVehicleSlotsAndRejectsAbstractOil() throws Exception {
        String troop = ",\"techguns\":[{\"id\":\"guard\",\"type\":\"techguns:armysoldier\","
                + "\"role\":\"guard\",\"offset\":[14,3,3],\"facing\":\"north\"}]";
        String vehicle = ",\"mcheli\":[{\"id\":\"tank\",\"type\":\"mcheli:m1a2\","
                + "\"duty\":\"PARKED\",\"offset\":[24,3,3],\"facing\":\"south\"}]";
        RcSiteConfig accepted = read(site("NativeOil", ",\"nativeHbmOil\":true" + troop + vehicle));
        assertTrue(accepted.errors.toString(), accepted.errors.isEmpty());
        assertTrue(accepted.sites.get("NativeOil").nativeHbmOil);
        assertTrue(accepted.sites.get("NativeOil").abstractResources.isEmpty());
        assertEquals(2, accepted.sites.get("NativeOil").slots.size());

        RcSiteConfig invalid = read(site("NoVehicle", ",\"nativeHbmOil\":true" + troop) + ","
                + site("DuplicateOilLedger", ",\"nativeHbmOil\":true" + troop + vehicle
                        + ",\"abstractResources\":[{\"resource\":\"rdp:crude_oil\","
                        + "\"initialReserve\":1,\"capacity\":1,\"unitsPerInterval\":1,\"intervalTicks\":20}]"));
        assertTrue(invalid.sites.isEmpty());
        assertEquals(2, invalid.errors.size());
    }

    @Test
    public void unloadedGarrisonAssetsRemainDeployedForNativeOilPause() {
        assertTrue(HbmOilGarrisonControl.isPersistentlyDeployed(SimulationData.AssetState.ACTIVE));
        assertTrue(HbmOilGarrisonControl.isPersistentlyDeployed(SimulationData.AssetState.UNLOADED));
        assertFalse(HbmOilGarrisonControl.isPersistentlyDeployed(SimulationData.AssetState.RETIRED));
        assertFalse(HbmOilGarrisonControl.isPersistentlyDeployed(SimulationData.AssetState.PREPARED));
        assertFalse(HbmOilGarrisonControl.isPersistentlyDeployed(SimulationData.AssetState.SUBMITTED));
        assertFalse(HbmOilGarrisonControl.isPersistentlyDeployed(SimulationData.AssetState.RECONCILE_NEEDED));
    }

    @Test
    public void rejectsDuplicateUnboundedAndFractionalAbstractResourceRules() throws Exception {
        RcSiteConfig duplicate = read(site("Duplicate",
                ",\"abstractResources\":[{\"resource\":\"rdp:fuel\",\"initialReserve\":1,"
                        + "\"capacity\":1,\"unitsPerInterval\":1,\"intervalTicks\":20},"
                        + "{\"resource\":\"rdp:fuel\",\"initialReserve\":1,"
                        + "\"capacity\":1,\"unitsPerInterval\":1,\"intervalTicks\":20}]"));
        assertTrue(duplicate.sites.isEmpty());
        assertEquals(1, duplicate.errors.size());

        RcSiteConfig invalid = read(site("Invalid",
                ",\"abstractResources\":[{\"resource\":\"rdp:fuel\",\"initialReserve\":1.5,"
                        + "\"capacity\":1,\"unitsPerInterval\":1,\"intervalTicks\":20}]")
                + "," + site("Unbounded",
                ",\"abstractResources\":[{\"resource\":\"rdp:fuel\",\"initialReserve\":1000000000001,"
                        + "\"capacity\":1,\"unitsPerInterval\":1,\"intervalTicks\":20}]"));
        assertTrue(invalid.sites.isEmpty());
        assertEquals(2, invalid.errors.size());
    }

    @Test
    public void packagedMilitaryOutpostMapsRoutineGarrison() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("militar");
        assertNotNull(site);
        assertEquals("rdp:rduc", site.faction);
        assertEquals("rpuc_forward_base", site.archetype);
        assertTrue(site.natural);
        assertEquals(java.util.Collections.singleton(0), site.dimensions);
        assertEquals(RcSiteConfig.Autonomy.LINKED, site.autonomy);
        assertEquals("rduc-forward", site.link);
        assertEquals(48, site.reportRange);
        assertEquals(200, site.reportTicks);
        assertFalse(site.anchors.isEmpty());
        assertEquals(4, site.slots.size());
        assertEquals("rduc_guard", site.slots.get(0).id);
        assertEquals("rduc_guard_north", site.slots.get(1).id);
        assertEquals("guard", site.slots.get(0).role);
        assertNotNull(site.slots.get(0).routine);
        assertNotNull(site.slots.get(1).routine);
        assertEquals(1, site.squads.size());
        assertEquals("rduc_ground_troops", site.squads.get(0).id);
        assertEquals(new java.util.LinkedHashSet<>(java.util.Arrays.asList("rduc_guard", "rduc_guard_north")),
                site.squads.get(0).members);
        assertEquals("RADAR_9S18", site.slots.get(2).type);
        assertEquals("OSA", site.slots.get(3).type);
        assertEquals(2, site.defense.pads.size());
        assertTrue(site.launches.isEmpty());
        assertNull(site.nuclear);
    }

    @Test
    public void packagedActiveOutpostTemplateMapsToRduc() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("Outpost");
        assertNotNull(site);
        assertEquals("rdp:rduc", site.faction);
        assertEquals("rpuc_forward_base", site.archetype);
        assertTrue(site.natural);
        assertEquals(java.util.Collections.singleton(0), site.dimensions);
        assertEquals(new BlockPos(1, 1, 1), site.anchors.get("archive"));
        assertEquals(new BlockPos(2, 1, 1), site.anchors.get("actor"));
        assertEquals(RcSiteConfig.Autonomy.LINKED, site.autonomy);
        assertEquals(new BlockPos(8, 1, 8), site.anchors.get("radio"));
        assertEquals(2, site.slots.size());
        assertEquals("RADAR_9S18", site.slots.get(0).type);
        assertEquals("OSA", site.slots.get(1).type);
        assertEquals(2, site.defense.pads.size());
    }

    @Test
    public void packagedSnowAirbaseIsManualOnlyRducAirfield() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("RDP_Snow_Airbase");
        assertNotNull(site);
        assertEquals("rdp:rduc", site.faction);
        assertEquals("rpuc_airfield", site.archetype);
        assertFalse(site.natural);
        assertTrue(site.manual);
        assertTrue(site.campaign.isEmpty());
        assertTrue(site.slots.isEmpty());
        assertTrue(site.anchors.isEmpty());
    }

    @Test
    public void packagedMilitaryBaseIsOptionalManualOnlyRducSiteWithoutExtraCapabilities() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("rdp_military_base_v1");
        assertNotNull(site);
        assertEquals("rdp:rduc", site.faction);
        assertEquals("rpuc_forward_base", site.archetype);
        assertTrue(site.optionalTemplate);
        assertFalse(site.natural);
        assertTrue(site.manual);
        assertTrue(site.campaign.isEmpty());
        assertEquals(java.util.Collections.singleton(0), site.dimensions);
        assertTrue(site.slots.isEmpty());
        assertTrue(site.anchors.isEmpty());
        assertTrue(site.abstractResources.isEmpty());
        assertTrue(site.launches.isEmpty());
        assertTrue(site.strikes.isEmpty());
    }

    @Test
    public void packagedOilSiteUsesNativeHbmOilAndPersistentRducGarrison() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("oil");
        assertNotNull(site);
        assertEquals("rdp:rduc", site.faction);
        assertEquals("rduc_oil_extraction", site.archetype);
        assertTrue(site.nativeHbmOil);
        assertTrue(site.abstractResources.isEmpty());
        assertEquals(2, site.slots.size());
        assertEquals("techguns:armysoldier", site.slots.get(0).type);
        assertEquals(new BlockPos(14, 3, 3), site.slots.get(0).offset);
        assertEquals(new BlockPos(24, 3, 3), site.slots.get(1).offset);
        assertTrue(site.slots.get(1).vehicle);
    }

    @Test
    public void stationMaintenanceAnchorIsOptionalAndCannotAliasCampaignMarkers() throws Exception {
        String campaign = ",\"campaign\":\"" + RcSiteConfig.STATION + "\",\"anchors\":"
                + "{\"archive\":[1,1,1],\"actor\":[2,1,1]";
        RcSiteConfig legacy = read(site("LegacyStation", campaign + "}"));
        assertTrue(legacy.errors.isEmpty());
        assertFalse(legacy.campaign.get(RcSiteConfig.STATION).anchors.containsKey("repair"));

        RcSiteConfig station = read(site("Station", campaign + ",\"repair\":[8,3,3]}"));
        assertTrue(station.errors.isEmpty());
        assertEquals(new BlockPos(8, 3, 3), station.campaign.get(RcSiteConfig.STATION).anchors.get("repair"));

        RcSiteConfig aliased = read(site("Aliased", campaign + ",\"repair\":[1,1,1]}"));
        assertTrue(aliased.campaign.isEmpty());
        assertTrue(aliased.errors.get(0).contains("separate window anchor"));
    }

    @Test
    public void configuredSquadsRejectUnknownOrVehicleSlots() throws Exception {
        String slots = ",\"techguns\":[{\"id\":\"guard\",\"type\":\"techguns:armysoldier\","
                + "\"role\":\"guard\",\"offset\":[1,1,1],\"facing\":\"north\"}],"
                + "\"wartech\":[{\"id\":\"radar\",\"type\":\"RADAR_9S18\","
                + "\"offset\":[2,1,1],\"facing\":\"north\"}]";
        RcSiteConfig config = read(site("UnknownMember", slots
                + ",\"squads\":[{\"id\":\"ground\",\"members\":[\"missing\"]}]") + ","
                + site("VehicleMember", slots
                + ",\"squads\":[{\"id\":\"ground\",\"members\":[\"radar\"]}]"));
        assertTrue(config.sites.isEmpty());
        assertEquals(2, config.errors.size());
    }

    @Test
    public void packagedAirfieldHasLifecycleManagedStrikeAndDefenseAssets() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("basemilitar");
        assertNotNull(site);
        assertEquals(27, site.slots.size());
        assertEquals(RcSiteConfig.Autonomy.LOCAL, site.autonomy);
        assertEquals(1, site.strikes.size());
        assertEquals("WARTECH_ISKANDER", site.strikes.get("iskander").provider);
        assertEquals(1, site.strikes.get("iskander").initialStock);
        RcSiteConfig.Slot guard = site.slots.stream().filter(slot -> "rduc_airfield_guard".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot grad = site.slots.stream().filter(slot -> "rpuc_grad".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot smerch = site.slots.stream().filter(slot -> "rpuc_smerch".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot uragan = site.slots.stream().filter(slot -> "rpuc_uragan".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot parked = site.slots.stream().filter(slot -> "rduc_motor_pool".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot turret = site.slots.stream().filter(slot -> "rduc_runway_watch".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot frontline = site.slots.stream().filter(slot -> "rduc_ground_response".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot patrol = site.slots.stream().filter(slot -> "rduc_air_response".equals(slot.id)).findFirst().orElse(null);
        RcSiteConfig.Slot fpv = site.slots.stream().filter(slot -> "rduc_frontline_fpv".equals(slot.id)).findFirst().orElse(null);
        assertNotNull(guard);
        assertNotNull(grad);
        assertNotNull(smerch);
        assertNotNull(uragan);
        assertNotNull(parked);
        assertNotNull(turret);
        assertNotNull(frontline);
        assertNotNull(patrol);
        assertNotNull(fpv);
        assertEquals("techguns:armysoldier", guard.type);
        assertEquals("GRAD", grad.type);
        assertEquals(4, grad.ammunition);
        assertEquals("SMERCH", smerch.type);
        assertEquals("URAGAN", uragan.type);
        assertEquals(McHeliGround.Duty.PARKED, parked.duty);
        assertEquals("m1a2_1", parked.texture);
        assertEquals(McHeliGround.Duty.TURRET, turret.duty);
        assertEquals(0, turret.gunnerSeat);
        assertEquals(McHeliGround.Duty.FRONTLINE, frontline.duty);
        assertEquals(new BlockPos(11, 1, 36), frontline.frontline);
        assertTrue(site.offsets().contains(frontline.frontline));
        assertEquals(McHeliGround.Duty.AIR_PATROL, patrol.duty);
        assertEquals("mcheli:ah-1z", patrol.type);
        assertEquals(1, patrol.gunnerSeat);
        assertEquals(new BlockPos(11, 15, 70), patrol.frontline);
        assertTrue(site.offsets().contains(patrol.frontline));
        assertEquals(McHeliGround.Duty.FPV, fpv.duty);
        assertEquals("mcheli:fpvof34", fpv.type);
        assertEquals(-1, fpv.gunnerSeat);
        assertEquals(1, fpv.ammunition);
        assertEquals(new BlockPos(16, 1, 56), fpv.offset);
        assertEquals(new BlockPos(16, 15, 70), fpv.frontline);
        assertTrue(site.slots.stream().anyMatch(slot ->
                "rduc_attack_apache".equals(slot.id) && "mcheli:ah-64".equals(slot.type)));
        assertTrue(site.slots.stream().anyMatch(slot -> "rduc_attack_mi28".equals(slot.id)));
        assertTrue(site.slots.stream().anyMatch(slot -> "rduc_attack_mi24".equals(slot.id)));
        assertTrue(site.slots.stream().anyMatch(slot ->
                "rduc_recon_drone".equals(slot.id) && "mcheli:mq-9".equals(slot.type)));
        assertTrue(site.slots.stream().anyMatch(slot ->
                "rduc_close_air_support".equals(slot.id) && "mcheli:a-10".equals(slot.type)));
        assertTrue(site.slots.stream().anyMatch(slot ->
                "rduc_air_superiority".equals(slot.id) && "mcheli:f-35b".equals(slot.type)));
        assertTrue(site.slots.stream().anyMatch(slot ->
                "rduc_grad_launcher_crew".equals(slot.id)
                        && "wartecmod:garrison_npc".equals(slot.type)
                        && "ROCKET_TROOPER".equals(slot.garrisonRole)));
        assertTrue(site.slots.stream().anyMatch(slot ->
                "rduc_launch_control".equals(slot.id)
                        && "SIGNALMAN".equals(slot.garrisonRole)));
        assertTrue(site.slots.stream().filter(slot ->
                "frontline_rifleman".equals(slot.role)).count() == 3);
        assertTrue(site.squads.stream().anyMatch(squad ->
                "rduc_missile_launcher_crew".equals(squad.id)
                        && squad.members.size() == 4));
        assertTrue(site.squads.stream().anyMatch(squad ->
                "rduc_frontline_riflemen".equals(squad.id)
                        && squad.members.size() == 3));
        assertTrue(site.squads.stream().anyMatch(squad ->
                "rduc_basemilitar_troops".equals(squad.id)
                        && squad.members.size() == 3));
        assertEquals(3, site.defense.pads.size());
        assertTrue(site.defense.pads.contains("rpuc_air_radar"));
        assertTrue(site.defense.pads.contains("rpuc_air_buk"));
        assertTrue(site.defense.pads.contains("rpuc_air_osa"));
        for (RcSiteConfig.Slot slot : site.slots) {
            assertTrue(slot.id + " X offset", slot.offset.getX() >= 0 && slot.offset.getX() < 74);
            assertTrue(slot.id + " Y offset", slot.offset.getY() >= 0 && slot.offset.getY() < 25);
            assertTrue(slot.id + " Z offset", slot.offset.getZ() >= 0 && slot.offset.getZ() < 85);
        }
    }

    @Test
    public void airPatrolAcceptsCrewedPlaneAndHelicopterItemsButRejectsUavsAndGroundVehicles() {
        assertTrue(McHeliGround.supportsAutonomousAirPatrol(MCH_ItemHeli.class, false));
        assertTrue(McHeliGround.supportsAutonomousAirPatrol(MCP_ItemPlane.class, false));
        assertFalse(McHeliGround.supportsAutonomousAirPatrol(MCP_ItemPlane.class, true));
        assertFalse(McHeliGround.supportsAutonomousAirPatrol(MCH_ItemTank.class, false));
    }

    @Test
    public void fixedWingTaxiRouteMustMatchItsBaseParkingAndRunway() {
        TaxiRoute route = new TaxiRoute("rduc_route", "rduc_base", "rduc_parking",
                "rduc_runway_a", "rduc_runway_b", java.util.Collections.emptyList());
        assertTrue(McHeliAir.matchesFixedWingRoute(route, "rduc_base", "rduc_parking"));
        assertFalse(McHeliAir.matchesFixedWingRoute(route, "other_base", "rduc_parking"));
        assertFalse(McHeliAir.matchesFixedWingRoute(route, "rduc_base", "other_parking"));
    }

    @Test
    public void fixedWingSortieCompletesOnlyAfterNativeParkingAndPhysicalParking() {
        assertFalse(McHeliAir.verifiedParking(true, AutonomousState.TAXI_IN, true));
        assertFalse(McHeliAir.verifiedParking(true, AutonomousState.PARKED, false));
        assertTrue(McHeliAir.verifiedParking(true, AutonomousState.PARKED, true));
        assertTrue(McHeliAir.verifiedParking(false, AutonomousState.VTOL_LAND, true));
        assertFalse(McHeliAir.matchesFixedWingRoute(new TaxiRoute("rduc_route", "rduc_base",
                "rduc_parking", "", "", java.util.Collections.emptyList()), "rduc_base", "rduc_parking"));
    }

    @Test
    public void fpvDutyRequiresAnExactSmallUavModelAndOneCrewlessPayload() throws Exception {
        String validSlot = ",\"mcheli\":[{\"id\":\"fpv\",\"type\":\"mcheli:fpvskyrusoriz\","
                + "\"offset\":[11,1,56],\"facing\":\"north\",\"duty\":\"FPV\","
                + "\"frontline\":[11,9,60],\"fuel\":120,\"rounds\":1}]";
        RcSiteConfig valid = read(factionSite("FpvSite", "rdp:rduc", validSlot));
        assertTrue(valid.errors.toString(), valid.errors.isEmpty());
        RcSiteConfig.Slot fpv = valid.sites.get("FpvSite").slots.get(0);
        assertEquals(McHeliGround.Duty.FPV, fpv.duty);
        assertEquals("mcheli:fpvskyrusoriz", fpv.type);
        assertEquals(1, fpv.ammunition);
        assertEquals(-1, fpv.gunnerSeat);

        RcSiteConfig of34 = read(factionSite("Of34Site", "rdp:rduc",
                validSlot.replace("mcheli:fpvskyrusoriz", "mcheli:fpvof34")));
        assertTrue(of34.errors.toString(), of34.errors.isEmpty());
        assertEquals("mcheli:fpvof34", of34.sites.get("Of34Site").slots.get(0).type);

        RcSiteConfig invalidRounds = read(factionSite("TooMuchAmmo", "rdp:rduc",
                validSlot.replace("\"rounds\":1", "\"rounds\":2")));
        assertTrue(invalidRounds.sites.isEmpty());
        assertEquals(1, invalidRounds.errors.size());

        RcSiteConfig unsupportedModel = read(factionSite("UnsupportedFpv", "rdp:rduc",
                validSlot.replace("mcheli:fpvskyrusoriz", "mcheli:ah-1z")));
        assertTrue(unsupportedModel.sites.isEmpty());
        assertEquals(1, unsupportedModel.errors.size());
    }

    @Test
    public void interceptorDutyRequiresNativeAaUavFiniteRoundsAndCrewlessAssignment() throws Exception {
        String slot = ",\"mcheli\":[{\"id\":\"interceptor\",\"type\":\"mcheli:ah-6x\","
                + "\"offset\":[11,1,56],\"facing\":\"north\",\"duty\":\"INTERCEPTOR\","
                + "\"frontline\":[11,15,70],\"fuel\":500,\"rounds\":6}]";
        RcSiteConfig valid = read(factionSite("AaSite", "rdp:rduc", slot));
        assertTrue(valid.errors.toString(), valid.errors.isEmpty());
        RcSiteConfig.Slot interceptor = valid.sites.get("AaSite").slots.get(0);
        assertEquals(McHeliGround.Duty.INTERCEPTOR, interceptor.duty);
        assertEquals(6, interceptor.ammunition);
        assertEquals(-1, interceptor.gunnerSeat);
        assertTrue(read(factionSite("OneRound", "rdp:rduc", slot.replace("\"rounds\":6", "\"rounds\":1"))).errors.isEmpty());
        for (String invalid : new String[] {
                slot.replace("\"rounds\":6", "\"rounds\":0"),
                slot.replace("\"rounds\":6", "\"rounds\":7"),
                slot.replace("\"rounds\":6", "\"rounds\":6,\"gunnerSeat\":0"),
                slot.replace("mcheli:ah-6x", "mcheli:fpvof34"),
                slot.replace("\"frontline\":[11,15,70],", "") }) {
            assertFalse(invalid, read(factionSite("InvalidAa", "rdp:rduc", invalid)).errors.isEmpty());
        }
    }
    @Test
    public void siteHelipadIdsAreStableAndUniquePerPlacement() {
        String firstBase = McHeliAir.siteMarkerBaseId("basemilitar", 0, 100, -50);
        String secondBase = McHeliAir.siteMarkerBaseId("basemilitar", 0, 140, -50);
        assertEquals("rdp_basemilitar_dp0_xp100_zm50", firstBase);
        assertFalse(firstBase.equals(secondBase));
        assertEquals("fpv_helipad_xm16_yp0_zp56", McHeliAir.siteMarkerId(new BlockPos(-16, 0, 56)));
    }

    @Test
    public void packagedChaosFactoryHasRoutineSiteGuards() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("factory");
        assertNotNull(site);
        assertEquals("rdp:chaos_insurgency", site.faction);
        assertEquals(4, site.slots.size());
        assertEquals("chaos_factory_guard", site.slots.get(0).id);
        assertEquals("chaos_factory_guard_east", site.slots.get(1).id);
        assertEquals(RcSiteConfig.Autonomy.LINKED, site.autonomy);
        assertEquals("RADAR_9S18", site.slots.get(2).type);
        assertEquals("OSA", site.slots.get(3).type);
        assertEquals(2, site.defense.pads.size());
        for (RcSiteConfig.Slot slot : site.slots.subList(0, 2)) {
            assertEquals("techguns:armysoldier", slot.type);
            assertEquals("guard", slot.role);
            assertNotNull(slot.routine);
        }
    }

    @Test
    public void packagedFactionRostersKeepDistinctNativeNpcOwnership() throws Exception {
        Path configPath = java.nio.file.Paths.get("config", "rdp-military-core", "v3", RcSiteConfig.FILE);
        RcSiteConfig config = RcSiteConfig.load(configPath);

        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site rduc = config.sites.get("militar");
        RcSiteConfig.Site chaos = config.sites.get("factory");
        RcSiteConfig.Site local = config.sites.get("puesto");
        assertNotNull(rduc);
        assertNotNull(chaos);
        assertNotNull(local);
        assertEquals("rdp:rduc", rduc.faction);
        assertEquals("rdp:chaos_insurgency", chaos.faction);
        assertEquals("rdp:local_military_group", local.faction);
        assertTrue(rduc.slots.stream().anyMatch(slot ->
                "techguns:armysoldier".equals(slot.type) && "guard".equals(slot.role)));
        assertTrue(chaos.slots.stream().anyMatch(slot ->
                "techguns:armysoldier".equals(slot.type) && "guard".equals(slot.role)));
        assertTrue(local.slots.stream().anyMatch(slot ->
                "techguns:armysoldier".equals(slot.type) && "guard".equals(slot.role)));
        RcSiteConfig.Site relay = config.sites.get("rdp_campaign_rduc_relay");
        assertNotNull(relay);
        assertEquals("rdp:rduc", relay.faction);
        assertTrue(relay.slots.stream().anyMatch(slot ->
                "wartecmod:garrison_npc".equals(slot.type)
                        && "RIFLEMAN".equals(slot.garrisonRole)));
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
    public void strategicSiloOptsInToDoomsdayReconWithoutChangingLegacyPolicy() throws Exception {
        String anchor = ",\"anchors\":{\"nuclear_silo\":[27,1,17]}";
        String target = ",\"nuclear\":{\"targetTemplate\":\"HostileOutpost\"";
        RcSiteConfig config = read(site("Strategic", anchor + target
                + ",\"missile\":\"DOOMSDAY\",\"trigger\":\"HOSTILE_RECON\"}")
                + "," + site("Legacy", ",\"optionalTemplate\":true" + anchor + target + "}")
                + "," + site("Invalid", anchor + target + ",\"trigger\":\"HOSTILE_RECON\"}"));
        RcSiteConfig.Nuclear strategic = config.sites.get("Strategic").nuclear;
        assertTrue(strategic.doomsday);
        assertTrue(strategic.hostileRecon);
        assertFalse(config.sites.get("Legacy").nuclear.doomsday);
        assertFalse(config.sites.get("Legacy").nuclear.hostileRecon);
        assertEquals(1, config.errors.size());
    }

    @Test
    public void onlyRducSitesOwnNuclearSilos() {
        UUID siteId = UUID.randomUUID();
        assertTrue(NuclearEscalation.ownsRducSilo(
                new SimulationData.Site(siteId, new SiteBounds(0, BlockPos.ORIGIN,
                        new BlockPos(32, 32, 32)), "rpuc_manufacturing", "rdp:rduc", 0)));
        assertFalse(NuclearEscalation.ownsRducSilo(
                new SimulationData.Site(UUID.randomUUID(), new SiteBounds(0, BlockPos.ORIGIN,
                        new BlockPos(32, 32, 32)), "chaos_insurgency_factory", "rdp:chaos_insurgency", 0)));
        assertFalse(NuclearEscalation.ownsRducSilo(null));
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
    public void liveFactionAssignmentsMapRducChaosAndLocalMilitaryTemplates() throws Exception {
        Path file = folder.newFile("faction-assignments.json").toPath();
        Files.write(file, (
                "{\"version\":1,\"sites\":[" +
                "{\"id\":\"militar\",\"faction\":\"rdp:rpuc\",\"facility\":\"rpuc_forward_base\",\"natural\":true,\"dimensions\":[0],\"anchors\":{\"radio\":[13,1,13]},\"reports\":{\"range\":48,\"ticks\":200,\"link\":\"rduc-military\"}}," +
                "{\"id\":\"basemilitar\",\"faction\":\"rdp:rpuc\",\"facility\":\"rpuc_airfield\",\"natural\":true,\"dimensions\":[0]}," +
                "{\"id\":\"factory\",\"faction\":\"rdp:chaos_insurgency\",\"facility\":\"chaos_insurgency_factory\",\"natural\":true,\"dimensions\":[0]}," +
                "{\"id\":\"puesto\",\"faction\":\"rdp:local_military_group\",\"facility\":\"local_military_outpost\",\"natural\":true,\"dimensions\":[0]}," +
                "{\"id\":\"nuclearsilo\",\"faction\":\"rdp:rpuc\",\"facility\":\"rpuc_manufacturing\",\"natural\":true,\"dimensions\":[0],\"anchors\":{\"nuclear_silo\":[8,13,8]},\"nuclear\":{\"targetTemplate\":\"HostileOutpost\",\"maxLaunches\":1,\"cooldownTicks\":24000}}," +
                "{\"id\":\"HostileOutpost\",\"faction\":\"rdp:chaos_insurgency\",\"facility\":\"chaos_insurgency_factory\",\"natural\":true,\"dimensions\":[0],\"anchors\":{\"nuclear_target\":[8,1,8]}}" +
                "]}")
                .getBytes(StandardCharsets.UTF_8));
        RcSiteConfig config = RcSiteConfig.load(file);
        assertTrue(config.errors.isEmpty());
        assertEquals("rdp:rduc", config.sites.get("militar").faction);
        assertEquals("rdp:rduc", config.sites.get("basemilitar").faction);
        assertEquals("rdp:chaos_insurgency", config.sites.get("factory").faction);
        assertEquals("rdp:local_military_group", config.sites.get("puesto").faction);
        assertEquals("rdp:rduc", config.sites.get("nuclearsilo").faction);
        assertEquals("rdp:chaos_insurgency", config.sites.get("HostileOutpost").faction);
    }

    @Test
    public void liveTemplateOffsetsRemainInsideKnownRecurrentComplexFootprints() {
        java.util.Map<String, int[]> footprints = new java.util.HashMap<>();
        footprints.put("militar", new int[]{26, 16, 20});
        footprints.put("basemilitar", new int[]{74, 85, 25});
        footprints.put("factory", new int[]{15, 27, 9});
        footprints.put("puesto", new int[]{4, 4, 5});
        footprints.put("nuclearsilo", new int[]{32, 31, 29});
        footprints.put("HostileOutpost", new int[]{16, 17, 16});
        footprints.put("Outpost", new int[]{16, 17, 16});
        java.util.Map<String, BlockPos> offsets = new java.util.HashMap<>();
        offsets.put("militar", new BlockPos(13, 1, 13));
        offsets.put("basemilitar", new BlockPos(13, 1, 13));
        offsets.put("factory", new BlockPos(8, 1, 8));
        offsets.put("puesto", new BlockPos(1, 1, 1));
        offsets.put("nuclearsilo", new BlockPos(8, 13, 8));
        offsets.put("HostileOutpost", new BlockPos(8, 1, 8));
        offsets.put("Outpost", new BlockPos(2, 1, 1));
        offsets.forEach((template, offset) -> {
            int[] size = footprints.get(template);
            assertTrue(template + " X offset", offset.getX() >= 0 && offset.getX() < size[0]);
            assertTrue(template + " Y offset", offset.getY() >= 0 && offset.getY() < size[1]);
            assertTrue(template + " Z offset", offset.getZ() >= 0 && offset.getZ() < size[2]);
        });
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
    public void nuclearLifecycleOnlyAllowsTerminalAmbiguityToRetireBeforeTheNextOrder() {
        assertTrue(NuclearEscalation.allowsNextOrder("ENDED_AMBIGUOUS"));
        assertFalse(NuclearEscalation.allowsNextOrder("SUBMITTED"));
        assertFalse(NuclearEscalation.allowsNextOrder("OBSERVED"));
        assertFalse(NuclearEscalation.allowsNextOrder("IN_FLIGHT"));
        assertFalse(NuclearEscalation.allowsNextOrder("RECONCILE_NEEDED"));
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

    @Test
    public void bundledBallisticComplexUsesMeasuredNativePadRadarAndBatteryWithoutFreeStock() throws Exception {
        RcSiteConfig config = RcSiteConfig.load(java.nio.file.Paths.get(
                "config/rdp-military-core/v3/recurrent-complex-sites.json"));
        assertTrue(config.errors.toString(), config.errors.isEmpty());
        RcSiteConfig.Site site = config.sites.get("rduc_balistic_interceptor_01");
        assertNotNull(site);
        assertEquals("rdp:rduc", site.faction);
        assertTrue(site.natural);
        assertEquals(RcSiteConfig.Autonomy.LOCAL, site.autonomy);
        assertEquals(new BlockPos(21,4,12), site.anchors.get("hbm_abm_pad"));
        assertEquals(new BlockPos(3,5,5), site.anchors.get("hbm_abm_radar"));
        assertEquals(new BlockPos(3,4,2), site.anchors.get("hbm_abm_battery"));
        assertTrue(site.slots.isEmpty());
        assertTrue(site.abstractResources.isEmpty());
    }
    private RcSiteConfig read(String rows) throws Exception {
        Path file = folder.newFile().toPath();
        Files.write(file, ("{\"version\":1,\"sites\":[" + rows + "]}").getBytes(StandardCharsets.UTF_8));
        return RcSiteConfig.load(file);
    }

    private RcSiteConfig readRegistered(String rows) throws Exception {
        Path file = folder.newFile().toPath();
        Files.write(file, ("{\"version\":1,\"sites\":[],\"registeredRosters\":[" + rows + "]}")
                .getBytes(StandardCharsets.UTF_8));
        return RcSiteConfig.load(file);
    }

    private static String site(String id, String extra) {
        return "{\"id\":\"" + id + "\",\"faction\":\"rdp:rpuc\",\"facility\":\"rpuc_manufacturing\","
                + "\"natural\":true,\"dimensions\":[0]" + extra + "}";
    }

    private static String factionSite(String id, String faction, String extra) {
        return "{\"id\":\"" + id + "\",\"faction\":\"" + faction + "\",\"facility\":\"rpuc_airfield\","
                + "\"natural\":true,\"dimensions\":[0]" + extra + "}";
    }

    private static String manualSite(String id, boolean natural, String extra) {
        return "{\"id\":\"" + id + "\",\"faction\":\"rdp:rduc\",\"facility\":\"rpuc_airfield\","
                + "\"natural\":" + natural + ",\"manual\":true,\"dimensions\":[0]" + extra + "}";
    }
}

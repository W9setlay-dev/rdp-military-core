package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.config.V3Profile.SiteSettings;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import com.rdp.militarycore.integration.RecurrentComplexProvider.Placement;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** Connects RC-owned placement records to Military ownership and campaign bindings. */
public final class RegisteredSites {
    private static final Logger LOG = LogManager.getLogger("rdp_military_registered_sites");
    private final SimulationRuntime runtime;
    private final Path path;
    private final SiteDeployment deployment;
    private final SiteOperations operations;
    private final NuclearEscalation nuclear;
    private final Map<WorldServer, LinkedHashSet<ChunkPos>> discovery = new HashMap<>();
    private final Map<WorldServer, Iterator<net.minecraft.world.chunk.Chunk>> scans = new HashMap<>();
    private final Map<WorldServer, LinkedHashMap<UUID, Placement>> naturalSites = new HashMap<>();
    private final Map<String, int[]> sizes = new HashMap<>();
    private SiteSettings settings = SiteSettings.DEFAULTS;
    private RcSiteConfig config = new RcSiteConfig();
    private RecurrentComplexProvider provider;
    private String status = "No Recurrent Complex mappings";

    public RegisteredSites(SimulationRuntime runtime, Path directory) {
        this.runtime = runtime;
        this.path = directory.resolve(RcSiteConfig.FILE);
        this.deployment = new SiteDeployment(runtime, () -> settings);
        this.operations = new SiteOperations(runtime, deployment, () -> settings);
        this.nuclear = new NuclearEscalation(runtime);
    }

    public String status() {
        return deployment.status().isEmpty() ? status : status + "; " + deployment.status();
    }

    public String launch(WorldServer world, String site, String event,
                         net.minecraft.entity.player.EntityPlayer player, boolean admin) {
        return operations.command(world, site, event, player, admin);
    }

    public String nuclear(WorldServer world, UUID origin, UUID target, net.minecraft.command.ICommandSender sender) {
        if (target == null) return nuclear.status(world, origin);
        if (!settings.nuclearEscalation) return "Nuclear escalation is disabled by the active profile.";
        return nuclear.launch(world, origin, target, sender);
    }

    @SubscribeEvent
    public void onNuclearMissileJoin(net.minecraftforge.event.entity.EntityJoinWorldEvent event) {
        nuclear.observe(event.getEntity());
    }

    public boolean permitsTroopTarget(net.minecraft.entity.Entity troop, net.minecraft.entity.Entity target) {
        if (!troop.getEntityData().hasUniqueId(SiteDeployment.SLOT_SITE)) return true;
        SimulationData.Asset actor = runtime.activeAsset(troop);
        if (actor == null || !runtime.data().canUseSite(actor.siteId)
                || !actor.owner.equals(runtime.data().getSite(actor.siteId).owner)) return false;
        if (target == null) return false;
        String targetFaction = SiteOperations.faction(FactionCore.INSTANCE, target);
        if (targetFaction != null) return FactionCore.INSTANCE.areHostile(actor.owner, targetFaction);
        // Retain Techguns' native filters for wild mobs; factionless players are neutral.
        return !(target instanceof net.minecraft.entity.player.EntityPlayer);
    }

    public boolean permitsInterception(net.minecraft.entity.Entity launcher, net.minecraft.entity.Entity target) {
        return operations.permits(launcher, target);
    }

    public void configure(ConfigSnapshot factions, AiDirectorConfig ai, SiteSettings settings,
                          boolean publish) throws IOException {
        RcSiteConfig candidate;
        try {
            candidate = RcSiteConfig.load(path);
        } catch (RuntimeException failure) {
            throw new IOException("Invalid Recurrent Complex site configuration", failure);
        }
        Map<String, int[]> accepted = new HashMap<>();
        RecurrentComplexProvider rc = null;
        Map<String, RcSiteConfig.Site> enabled = new HashMap<>();
        if (!candidate.sites.isEmpty()) {
            try {
                rc = new RecurrentComplexProvider();
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                candidate.errors.add("Recurrent Complex placement API unavailable: " + unavailable);
            }
        }
        for (RcSiteConfig.Site site : candidate.sites.values()) {
            if (rc == null) break;
            try {
                if (!factions.factions.containsKey(site.faction.substring(4))
                        || !factions.facilities.containsKey(site.archetype)) {
                    throw new IllegalArgumentException("Unknown faction or facility");
                }
                if (site.nuclear != null) {
                    RcSiteConfig.Site target = candidate.sites.get(site.nuclear.targetTemplate);
                    if (target == null || target.faction.equals(site.faction) || !target.anchors.containsKey("nuclear_target")
                            || java.util.Collections.disjoint(site.dimensions, target.dimensions)) {
                        throw new IllegalArgumentException("Nuclear target needs a different faction, a nuclear_target "
                                + "anchor and a shared dimension");
                    }
                    if (settings.nuclearEscalation && !NuclearEscalation.providerAvailable()) {
                        throw new IllegalArgumentException("Verified HBM nuclear launch provider unavailable");
                    }
                }
                int[] size = rc.size(site.id);
                if (size.length != 3 || size[0] < 1 || size[1] < 1 || size[2] < 1
                        || size[0] > 512 || size[1] > 256 || size[2] > 512
                        || ((size[0] + 30) >> 4) * ((size[2] + 30) >> 4) > 1024) {
                    throw new IllegalArgumentException("Unsupported template dimensions");
                }
                for (BlockPos offset : site.offsets()) {
                    if (offset.getX() < 0 || offset.getY() < 0 || offset.getZ() < 0
                            || offset.getX() >= size[0] || offset.getY() >= size[1] || offset.getZ() >= size[2]) {
                        throw new IllegalArgumentException("Offset outside template: " + offset);
                    }
                }
                for (RcSiteConfig.Slot slot : site.slots) {
                    String problem = diagnose(slot, ai);
                    if (problem != null) candidate.errors.add(site.id + "/" + slot.id + ": " + problem);
                }
                site.launches.values().forEach(event -> event.slots.forEach(slot -> {
                    String problem = diagnose(slot, ai);
                    if (problem != null) candidate.errors.add(site.id + "/" + event.id + "/" + slot.id + ": " + problem);
                }));
                accepted.put(site.id, size);
                enabled.put(site.id, site);
            } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError failure) {
                candidate.errors.add(site.id + ": " + (failure.getCause() == null ? failure : failure.getCause()));
            }
        }
        if (!candidate.errors.isEmpty()) {
            throw new IOException("Recurrent Complex mappings rejected: " + String.join("; ", candidate.errors));
        }
        if (publish) {
            candidate.sites.keySet().retainAll(enabled.keySet());
            candidate.campaign.values().retainAll(enabled.values());
            this.settings = settings;
            config = candidate;
            discovery.clear();
            provider = rc;
            sizes.clear();
            sizes.putAll(accepted);
            scans.clear();
            naturalSites.clear();
            operations.clear();
            nuclear.clear();
            deployment.clear();
            status = "RC site mappings " + accepted.size() + ", diagnostics " + candidate.errors.size();
        }
    }

    private String diagnose(RcSiteConfig.Slot slot, AiDirectorConfig ai) {
        if (slot.routine != null && !ai.roles.containsKey(slot.role)) {
            return "Unknown AI routine role " + slot.role;
        }
        return deployment.diagnose(slot);
    }

    /** First placement of a campaign site. The controller retains its existing action and proof logic. */
    public void place(WorldServer world, String stage, BlockPos origin, UUID facility)
            throws ReflectiveOperationException {
        Journal journal = Journal.get(world);
        long seed = facility.getMostSignificantBits() ^ facility.getLeastSignificantBits();
        NBTTagCompound saved = journal.binding(stage);
        if (!saved.isEmpty()) {
            if (saved.getInteger("Dimension") != world.provider.getDimension()
                    || saved.getLong("Origin") != origin.toLong()
                    || !facility.equals(saved.getUniqueId("Facility"))) {
                throw new IllegalStateException("Campaign stage already has a different placement");
            }
            if (provider == null) throw new IllegalStateException("Recurrent Complex placement provider unavailable");
            Placement placement;
            if (saved.hasUniqueId("Placement")) {
                placement = provider.lookup(world, saved.getUniqueId("Placement"));
            } else {
                SiteBounds footprint = new SiteBounds(saved.getInteger("Dimension"), origin,
                        BlockPos.fromLong(saved.getLong("Max")));
                placement = provider.findPrepared(world, saved.getString("Template"), footprint, seed);
                if (placement == null) {
                    throw new IllegalStateException("RECONCILE_NEEDED: no committed RC receipt for " + facility);
                }
                saved.setUniqueId("Placement", placement.id);
                journal.markDirty();
                journal.flush(world);
            }
            if (placement == null || !placement.template.equals(saved.getString("Template"))) {
                throw new IllegalStateException("Campaign placement missing from the Recurrent Complex journal");
            }
            admit(world, placement, saved.getString("Faction"), saved.getString("Archetype"), facility);
            return;
        }
        RcSiteConfig.Site mapping = config.campaign.get(stage);
        if (mapping == null || !mapping.dimensions.contains(world.provider.getDimension())) {
            throw new IllegalStateException("Configure an exact Recurrent Complex template for " + stage + " in this dimension");
        }
        if (!runtime.isLoaded() || runtime.isWritePending() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null) {
            throw new IllegalStateException("Military simulation is busy or requires recovery");
        }
        int[] size = sizes.get(mapping.id);
        SiteBounds bounds = new SiteBounds(world.provider.getDimension(), origin,
                origin.add(size[0] - 1, size[1] - 1, size[2] - 1));
        if (!loaded(world, bounds) || !world.getWorldBorder().contains(bounds.min)
                || !world.getWorldBorder().contains(bounds.max) || bounds.min.getY() < 0
                || bounds.max.getY() >= world.getHeight() || conflict(world, bounds) || protectedFootprint(world, bounds)) {
            throw new IllegalStateException("RC footprint must be loaded, inside the world and clear of claims");
        }
        NBTTagCompound binding = new NBTTagCompound();
        binding.setInteger("Dimension", world.provider.getDimension());
        binding.setLong("Origin", origin.toLong());
        binding.setUniqueId("Facility", facility);
        binding.setString("Template", mapping.id);
        binding.setString("Faction", mapping.faction);
        binding.setString("Archetype", mapping.archetype);
        binding.setLong("Max", bounds.max.toLong());
        NBTTagCompound anchors = new NBTTagCompound();
        for (Map.Entry<String, BlockPos> anchor : mapping.anchors.entrySet()) {
            // Manual RC generation uses the ORIGINAL transform and the requested lower corner.
            anchors.setLong(anchor.getKey(), origin.add(anchor.getValue()).toLong());
        }
        binding.setTag("Anchors", anchors);
        journal.put(stage, binding);
        journal.flush(world);
        Placement placement = provider.generate(world, mapping.id, origin, seed);
        binding.setUniqueId("Placement", placement.id);
        journal.markDirty();
        journal.flush(world);
        admit(world, placement, mapping.faction, mapping.archetype, facility);
    }

    public static NBTTagCompound binding(WorldServer world, String stage, UUID facility) {
        NBTTagCompound binding = Journal.get(world).binding(stage);
        return binding.getInteger("Dimension") == world.provider.getDimension()
                && facility.equals(binding.getUniqueId("Facility"))
                && binding.hasUniqueId("Placement") ? binding : new NBTTagCompound();
    }

    public static BlockPos anchor(WorldServer world, String stage, UUID facility, String key, BlockPos legacy) {
        NBTTagCompound anchors = binding(world, stage, facility).getCompoundTag("Anchors");
        return anchors.hasKey(key, 4) ? BlockPos.fromLong(anchors.getLong(key)) : legacy;
    }

    public NBTTagCompound receipt(WorldServer world, String stage, UUID facility, UUID job) {
        NBTTagCompound binding = binding(world, stage, facility);
        if (binding.isEmpty()) return null;
        SimulationData.Site site = runtime.isLoaded() ? runtime.data().getSite(facility) : null;
        boolean ready = site != null;
        String hash = digest(binding.getString("Template") + "|" + binding.getUniqueId("Placement") + "|" + facility);
        NBTTagCompound outcome = new NBTTagCompound();
        outcome.setString("id", job.toString());
        outcome.setString("facility", facility.toString());
        outcome.setInteger("revision", 1);
        outcome.setString("hash", hash);
        outcome.setString("status", ready ? "COMPLETE" : "CHECKING");
        if (ready) outcome.setString("receipt", hash);
        return outcome;
    }

    @SubscribeEvent
    public void chunkLoaded(ChunkEvent.Load event) {
        enqueue(event.getWorld(), event.getChunk().getPos());
    }

    @SubscribeEvent
    public void chunkPopulated(PopulateChunkEvent.Post event) {
        enqueue(event.getWorld(), new ChunkPos(event.getChunkX(), event.getChunkZ()));
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void troopTarget(net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent event) {
        net.minecraft.entity.EntityLivingBase actor = event.getEntityLiving();
        if (!actor.world.isRemote && event.getTarget() != null && actor instanceof net.minecraft.entity.EntityLiving
                && !permitsTroopTarget(actor, event.getTarget())) {
            ((net.minecraft.entity.EntityLiving) actor).setAttackTarget(null);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void terrainDamage(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (provider == null || !runtime.isLoaded() || event.isCanceled()
                || !(event.getEntityLiving() instanceof net.minecraft.entity.EntityLiving)
                || !(event.getEntity().world instanceof WorldServer)) return;
        deployment.report((WorldServer) event.getEntity().world,
                (net.minecraft.entity.EntityLiving) event.getEntityLiving(), event.getSource().getTrueSource());
    }

    @SubscribeEvent
    public void mount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (event.isMounting() && !event.getWorldObj().isRemote && event.getEntityBeingMounted() != null
                && ParkedVehicleAccess.managed(event.getEntityBeingMounted())
                && (!(event.getEntityMounting() instanceof net.minecraft.entity.player.EntityPlayer)
                || !ParkedVehicleAccess.permitted(event.getEntityBeingMounted(),
                (net.minecraft.entity.player.EntityPlayer) event.getEntityMounting()))) event.setCanceled(true);
    }

    @SubscribeEvent
    public void worldUnloaded(net.minecraftforge.event.world.WorldEvent.Unload event) {
        discovery.remove(event.getWorld());
        scans.remove(event.getWorld());
        naturalSites.remove(event.getWorld());
        if (event.getWorld() instanceof WorldServer) {
            operations.unload((WorldServer) event.getWorld());
            nuclear.unload((WorldServer) event.getWorld());
            deployment.unload((WorldServer) event.getWorld());
        }
    }

    private void enqueue(World world, ChunkPos pos) {
        if (world instanceof WorldServer) {
            LinkedHashSet<ChunkPos> queue = discovery.computeIfAbsent((WorldServer) world, ignored -> new LinkedHashSet<>());
            if (queue.size() < settings.discoveryQueueLimit) queue.add(pos);
        }
    }

    public void tick(WorldServer world) {
        if (provider == null || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return;
        try {
            operations.prune(world);
            nuclear.prune(world);
            deployment.reconcile(world);
            if (runtime.isWritePending()) return;
            Journal journal = Journal.get(world);
            for (NBTTagCompound binding : journal.in(world)) {
                UUID id = binding.getUniqueId("Facility");
                Placement placement = provider.lookup(world, binding.getUniqueId("Placement"));
                if (placement == null || !placement.template.equals(binding.getString("Template"))) continue;
                if (runtime.data().getSite(id) == null && loaded(world, placement.bounds)) {
                    admit(world, placement, binding.getString("Faction"), binding.getString("Archetype"), id);
                }
                if (runtime.isWritePending()) return;
                process(world, placement, config.sites.get(placement.template), id);
                if (runtime.isWritePending()) return;
            }
            if (config.sites.values().stream().noneMatch(site -> site.natural)) return;
            LinkedHashMap<UUID, Placement> known = naturalSites.computeIfAbsent(world,
                    ignored -> new LinkedHashMap<>());
            int budget = Math.min(settings.naturalSitesPerTick, known.size());
            for (int i = 0; i < budget; i++) {
                Iterator<Map.Entry<UUID, Placement>> next = known.entrySet().iterator();
                Map.Entry<UUID, Placement> row = next.next();
                UUID id = row.getKey();
                Placement placement = row.getValue();
                next.remove();
                if (loaded(world, placement.bounds)) {
                    known.put(id, placement);
                    process(world, placement, config.sites.get(placement.template), id);
                    if (runtime.isWritePending()) return;
                }
            }
            LinkedHashSet<ChunkPos> queue = discovery.computeIfAbsent(world, ignored -> new LinkedHashSet<>());
            if (queue.isEmpty() && world.getTotalWorldTime() % 20 == 0) {
                Iterator<net.minecraft.world.chunk.Chunk> scan = scans.get(world);
                if (scan == null || !scan.hasNext()) {
                    scan = new ArrayList<>(world.getChunkProvider().getLoadedChunks()).iterator();
                    scans.put(world, scan);
                }
                for (int i = 0; i < 4 && scan.hasNext(); i++) queue.add(scan.next().getPos());
            }
            Iterator<ChunkPos> iterator = queue.iterator();
            if (!iterator.hasNext()) return;
            ChunkPos chunk = iterator.next();
            iterator.remove();
            if (world.getChunkProvider().getLoadedChunk(chunk.x, chunk.z) == null) return;
            try (Stream<Object> entries = provider.entries(world, chunk)) {
                Iterator<Object> rows = entries.iterator();
                while (rows.hasNext()) {
                    Object row = rows.next();
                    for (RcSiteConfig.Site mapping : config.sites.values()) {
                        if (!mapping.natural || !mapping.dimensions.contains(world.provider.getDimension())
                                || !provider.matchesNatural(row, mapping.id)) continue;
                        Placement placement = provider.read(world, row);
                        if (!placement.complete || journal.uses(placement.id)) break;
                        UUID id = uuid("rc:" + placement.bounds.dimension + ":" + placement.id);
                        if (runtime.data().getSite(id) == null && loaded(world, placement.bounds)) {
                            admit(world, placement, mapping.faction, mapping.archetype, id);
                        }
                        if (runtime.data().getSite(id) != null && known.size() < 512
                                && loaded(world, placement.bounds)) known.putIfAbsent(id, placement);
                        if (!runtime.isWritePending() && !known.containsKey(id)) process(world, placement, mapping, id);
                        if (runtime.isWritePending()) return;
                        break;
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError failure) {
            status = "RC placement API failed: " + failure;
            LOG.error(status, failure);
            provider = null;
        }
    }

    private void process(WorldServer world, Placement placement, RcSiteConfig.Site mapping, UUID id)
            throws ReflectiveOperationException {
        SimulationData.Site site = runtime.data().getSite(id);
        if (site != null && placement.complete && mapping != null && site.owner.equals(mapping.faction)
                && runtime.data().canUseSite(id) && loaded(world, placement.bounds)) {
            int[] size = sizes.get(mapping.id);
            if (settings.nuclearEscalation) nuclear.track(world, provider, placement, mapping, size, site);
            operations.tick(world, provider, placement, mapping, size, site);
            deployment.tick(world, provider, placement, mapping, size, site);
        }
    }

    private void admit(WorldServer world, Placement placement, String faction, String archetype, UUID id) {
        if (runtime.data().getSite(id) != null || runtime.isWritePending()) return;
        if (conflict(world, placement.bounds)) {
            status = "RC ownership conflict for " + placement.template + " at " + placement.bounds.min;
            return;
        }
        if (!placement.complete) return;
        SimulationData.Site site = new SimulationData.Site(id, placement.bounds, archetype, faction, 0);
        NBTTagCompound factory = binding(world, RcSiteConfig.FACTORY, id);
        runtime.submit(() -> factory.isEmpty() ? runtime.data().registerSite(site)
                : runtime.data().registerAuthoredSite(site, RcSiteConfig.FACTORY, SimulationData.ZoneKind.STAFF,
                        BlockPos.fromLong(factory.getCompoundTag("Anchors").getLong("sensor"))))
                .whenComplete((result, failure) -> {
            status = failure == null ? "RC " + placement.template + " at " + placement.bounds.min + " " + result
                    : "RC faction assignment failed: " + failure.getMessage();
            LOG.info(status);
        });
    }

    private static boolean protectedFootprint(WorldServer world, SiteBounds bounds) throws ReflectiveOperationException {
        try {
            Class<?> protection = Class.forName("com.rdp.chunkrewriter.api.ProtectionAPI");
            return (Boolean) protection.getMethod("intersects", World.class, int.class, int.class, int.class,
                    int.class, int.class, int.class).invoke(null, world, bounds.min.getX(), bounds.min.getY(),
                    bounds.min.getZ(), bounds.max.getX(), bounds.max.getY(), bounds.max.getZ());
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }

    private boolean conflict(WorldServer world, SiteBounds bounds) {
        if (ClaimRegistry.get(world).intersects(bounds)) return true;
        return runtime.data().getSites().stream().anyMatch(site -> overlaps(site.bounds, bounds));
    }

    private static boolean overlaps(SiteBounds first, SiteBounds second) {
        return first.dimension == second.dimension && first.min.getX() <= second.max.getX()
                && first.max.getX() >= second.min.getX() && first.min.getY() <= second.max.getY()
                && first.max.getY() >= second.min.getY() && first.min.getZ() <= second.max.getZ()
                && first.max.getZ() >= second.min.getZ();
    }

    static boolean loaded(WorldServer world, SiteBounds bounds) {
        for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
            for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) == null) return false;
            }
        }
        return true;
    }

    static UUID uuid(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String digest(String text) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte value : bytes) hex.append(Character.forDigit((value >>> 4) & 15, 16))
                    .append(Character.forDigit(value & 15, 16));
            return hex.toString();
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static final class Journal extends WorldSavedData {
        private static final String ID = "rdp_military_rc_sites";
        private NBTTagCompound bindings = new NBTTagCompound();
        private NBTTagCompound operations = new NBTTagCompound();

        public Journal(String name) { super(name); }

        static Journal get(WorldServer world) {
            MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
            Journal journal = (Journal) storage.getOrLoadData(Journal.class, ID);
            if (journal == null) {
                journal = new Journal(ID);
                storage.setData(ID, journal);
            }
            return journal;
        }

        NBTTagCompound binding(String stage) { return bindings.getCompoundTag(stage); }

        void put(String stage, NBTTagCompound binding) {
            bindings.setTag(stage, binding);
            markDirty();
        }

        void flush(WorldServer world) {
            WorldServer overworld = world.getMinecraftServer().getWorld(0);
            overworld.getPerWorldStorage().saveAllData();
            File saved = overworld.getSaveHandler().getMapFileFromName(ID);
            try {
                if (saved != null && saved.isFile()) {
                    NBTTagCompound durable = CompressedStreamTools.readCompressed(new java.io.FileInputStream(saved));
                    if (writeToNBT(new NBTTagCompound()).equals(durable.getCompoundTag("data"))) return;
                }
                throw new IOException("Saved data differs from the current journal");
            } catch (IOException failure) {
                throw new IllegalStateException("Could not confirm the persisted RC journal", failure);
            }
        }

        boolean uses(UUID id) {
            return bindings.getKeySet().stream().anyMatch(key -> id.equals(binding(key).getUniqueId("Placement")));
        }

        List<NBTTagCompound> in(WorldServer world) {
            List<NBTTagCompound> rows = new ArrayList<>();
            for (String key : bindings.getKeySet()) {
                NBTTagCompound row = binding(key);
                if (row.getInteger("Dimension") == world.provider.getDimension()
                        && row.hasUniqueId("Placement")) rows.add(row);
            }
            return rows;
        }

        NBTTagCompound operation(UUID site, String event, boolean create) {
            String key = site + "/" + event;
            if (create && !operations.hasKey(key, 10)) operations.setTag(key, new NBTTagCompound());
            return operations.getCompoundTag(key);
        }

        @Override public void readFromNBT(NBTTagCompound tag) {
            bindings = tag.getCompoundTag("Bindings");
            operations = tag.getCompoundTag("Operations");
        }

        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setTag("Bindings", bindings.copy());
            tag.setTag("Operations", operations.copy());
            return tag;
        }
    }

    public static RegisteredSites current() {
        return FactionCore.INSTANCE.getSimulation().registeredSites();
    }
}


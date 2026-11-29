package com.rdp.militarycore.campaign;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.events.FacilityServiceChangedEvent;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteRepair;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Predicate;

/** Runs one funded, authored air-to-block repair through the verified Rewriter API. */
final class FundedSiteRepair {
    private final String label;
    private final Logger log;
    private AuthoredSites api;
    private boolean failed;

    FundedSiteRepair(String label, Logger log) {
        this.label = label;
        this.log = log;
    }

    static final class Plan {
        final UUID site;
        final UUID facility;
        final UUID job;
        final String archetype;
        final int revision;
        final BlockPos min;
        final BlockPos max;
        final BlockPos cell;
        final Block material;

        Plan(UUID site, UUID facility, String archetype, int revision, BlockPos min, BlockPos max,
             BlockPos cell, Block material) {
            this.site = site;
            this.facility = facility;
            this.job = UUID.nameUUIDFromBytes((facility + ":" + revision).getBytes(StandardCharsets.UTF_8));
            this.archetype = archetype;
            this.revision = revision;
            this.min = min;
            this.max = max;
            this.cell = cell;
            this.material = material;
        }

        boolean matches(NBTTagCompound status) {
            return job.toString().equals(status.getString("id"))
                    && facility.toString().equals(status.getString("facility"))
                    && revision == status.getInteger("revision")
                    && status.getString("hash").matches("[0-9a-f]{64}")
                    && status.getString("receipt").matches("[0-9a-f]{64}");
        }
    }

    boolean available(SimulationRuntime runtime) {
        return !failed && runtime != null && runtime.isLoaded() && runtime.isRepairProviderVerified()
                && !runtime.data().requiresMigration() && runtime.data().getReadError() == null;
    }

    static long tick(WorldServer world) {
        return world.getMinecraftServer().getWorld(0).getTotalWorldTime();
    }

    void reconcile(SimulationRuntime runtime, WorldServer world, SiteRepair repair, Plan plan,
                   Predicate<NBTTagCompound> verifyReceipt) {
        if (!world.isBlockLoaded(plan.cell, false)) return;
        if (repair.status == SiteRepair.Status.COMMITTED) {
            observeBlockLoss(runtime, world, repair, plan);
            return;
        }
        if (!repair.isPending()) return;
        try {
            if (api == null) api = new AuthoredSites();
            NBTTagCompound status = api.status(world, plan.job);
            boolean unknown = "UNKNOWN_JOB".equals(status.getString("reason"));
            if (repair.phase == SiteRepair.Phase.PREPARED) {
                if (!unknown) {
                    review(runtime, world, plan.site, "UNEXPECTED_NATIVE_JOB");
                } else if (!runtime.data().mayAuthorizeSiteRepair(plan.site, tick(world))
                        || !world.isAirBlock(plan.cell)) {
                    runtime.submit(() -> runtime.data().releasePreparedSiteRepair(plan.site, tick(world)));
                } else if (world.isAreaLoaded(plan.min, plan.max, false)) {
                    dispatch(runtime, world, plan);
                }
                return;
            }
            String outcome = status.getString("status");
            if (unknown || "CONFLICT".equals(outcome) || "CANCELLED".equals(outcome) || "REJECTED".equals(outcome)) {
                review(runtime, world, plan.site, unknown ? "NATIVE_JOB_UNKNOWN" : "NATIVE_JOB_FAILED");
            } else if ("COMPLETE".equals(outcome)) {
                complete(runtime, world, repair, plan, status, verifyReceipt);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            failed = true;
            log.warn("Could not reconcile stock-backed {} repair {}", label, plan.site, failure);
        }
    }

    private void dispatch(SimulationRuntime runtime, WorldServer world, Plan plan) {
        runtime.submit(() -> runtime.data().fenceSiteRepairDispatch(plan.site, tick(world)))
                .thenAccept(dispatch -> {
                    if (dispatch == null) return;
                    if (!world.isAreaLoaded(plan.min, plan.max, false) || !world.isAirBlock(plan.cell)
                            || !runtime.data().mayAuthorizeSiteRepair(plan.site, tick(world))) {
                        runtime.submit(() -> runtime.data().releaseUndispatchedSiteRepair(dispatch, tick(world)))
                                .thenAccept(released -> {
                                    if (released) log.info("{} repair {} released before native dispatch", label, plan.site);
                                });
                        return;
                    }
                    try {
                        if ("UNKNOWN_JOB".equals(api.status(world, plan.job).getString("reason"))) {
                            NBTTagList cells = new NBTTagList();
                            AuthoredSites.cell(cells, plan.cell, Blocks.AIR, plan.material);
                            NBTTagCompound outcome = api.submit(world, plan.min, plan.max, plan.facility,
                                    plan.archetype, plan.revision, cells);
                            if ("REJECTED".equals(outcome.getString("status"))) {
                                log.warn("{} repair {} Rewriter rejected job {}: {}", label, plan.site,
                                        plan.job, outcome.getString("reason"));
                                review(runtime, world, plan.site, "NATIVE_JOB_FAILED");
                            } else {
                                log.info("{} repair {} dispatched Rewriter job {}", label, plan.site, plan.job);
                            }
                        }
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                        log.warn("{} repair {} dispatch uncertain for Rewriter job {}", label, plan.site, plan.job, failure);
                    }
                });
    }

    private void complete(SimulationRuntime runtime, WorldServer world, SiteRepair repair, Plan plan,
                          NBTTagCompound status, Predicate<NBTTagCompound> verifyReceipt) {
        String receipt = status.getString("receipt");
        if (!world.getBlockState(plan.cell).equals(plan.material.getDefaultState())
                || repair.phase == SiteRepair.Phase.OBSERVED && !receipt.equals(repair.receipt)
                || !plan.matches(status) || !verifyReceipt.test(status)) {
            review(runtime, world, plan.site, "NATIVE_RECEIPT_MISMATCH");
        } else if (repair.phase == SiteRepair.Phase.SUBMITTED) {
            runtime.submit(() -> runtime.data().observeSiteRepair(plan.site, receipt, tick(world))).thenAccept(applied -> {
                if (applied) log.info("{} repair {} observed Rewriter receipt {}", label, plan.site, receipt);
            });
        } else {
            boolean available = runtime.data().serviceAvailable(plan.site);
            runtime.submit(() -> runtime.data().settleObservedSiteRepair(plan.site, tick(world))).thenAccept(applied -> {
                if (!applied) return;
                publishServiceChange(runtime, plan.site, receipt, available);
                log.info("{} repair {} settled Rewriter receipt {}", label, plan.site, receipt);
            });
        }
    }

    private void observeBlockLoss(SimulationRuntime runtime, WorldServer world, SiteRepair repair, Plan plan) {
        SimulationData.Site site = runtime.data().getSite(plan.site);
        if (site == null || site.condition != SimulationData.SiteCondition.RESTORED
                || world.getBlockState(plan.cell).equals(plan.material.getDefaultState())) return;
        boolean available = runtime.data().serviceAvailable(plan.site);
        runtime.submit(() -> runtime.data().recordLostSiteRepair(plan.site, repair.receipt)).thenAccept(applied -> {
            if (!applied) return;
            publishServiceChange(runtime, plan.site, repair.receipt, available);
            log.warn("{} {} service suspended: missing repair block at {} for receipt {}",
                    label, plan.site, plan.cell, repair.receipt);
        });
    }

    private void publishServiceChange(SimulationRuntime runtime, UUID siteId, String receipt, boolean before) {
        boolean available = runtime.data().serviceAvailable(siteId);
        if (available == before) return;
        SimulationData.Site site = runtime.data().getSite(siteId);
        FactionCore.INSTANCE.getEventBus().post(new FacilityServiceChangedEvent(siteId, site.bounds.dimension,
                site.owner, receipt, available));
        log.info("{} {} service availability changed to {} for receipt {}", label, siteId, available, receipt);
    }

    private void review(SimulationRuntime runtime, WorldServer world, UUID site, String reason) {
        runtime.submit(() -> runtime.data().reviewSiteRepair(site, reason, tick(world))).thenAccept(applied -> {
            if (applied) log.warn("{} repair {} requires reconciliation {}", label, site, reason);
        });
    }
}

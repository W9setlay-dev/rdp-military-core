package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The durable cursor and native receipts for one template invocation. */
public final class EventExecution {
    public static final String NATIVE_TAG = "RdpEventExecution";
    private static final String RECALL_REQUESTED = "operator_recall_requested";

    public enum Phase {
        QUEUED, DISPATCHING, OBSERVING, COMPLETED, FAILED, CANCELLED, EXPIRED, RECONCILE_NEEDED;

        public boolean terminal() {
            return ordinal() >= COMPLETED.ordinal();
        }
    }

    public final UUID id;
    public final UUID source;
    public final String template;
    public final String revision;
    public final String faction;
    public final int dimension;
    public final BlockPos contact;
    public final UUID player;
    public final UUID originSite;
    public final UUID contactEntity;
    public final Containment containment;
    public final long conflictRevision;
    public final long createdAt;
    public final long deadline;
    public final long dueAt;
    public final String step;
    public final Phase phase;
    public final String detail;
    public final UUID supplySite;
    public final int stockCost;
    public final String assignedLauncher;
    public final TransportAssignment transport;
    public final int expectedReceipts;
    public final Set<UUID> receipts;
    public final int transitions;
    public final List<StepReceipt> previousSteps;

    public EventExecution(UUID source, String template, String revision, String faction, int dimension,
                          BlockPos contact, UUID player, long conflictRevision,
                          long createdAt, long deadline, long dueAt, String firstStep) {
        this(source, template, revision, faction, dimension, contact, player, conflictRevision,
                createdAt, deadline, dueAt, firstStep, null, null);
    }

    public EventExecution(UUID source, String template, String revision, String faction, int dimension,
                          BlockPos contact, UUID player, long conflictRevision, long createdAt, long deadline,
                          long dueAt, String firstStep, UUID originSite, UUID contactEntity) {
        this(source, template, revision, faction, dimension, contact, player, conflictRevision,
                createdAt, deadline, dueAt, firstStep, Phase.QUEUED, "scheduled",
                null, 0, null, 0, Collections.emptySet(), 0, Collections.emptyList(), originSite, contactEntity, null, null);
    }

    /** Creates a deployment whose authority is limited to the supplied area and live operator. */
    public EventExecution(UUID run, String template, String revision, String faction, BlockPos contact,
                          long createdAt, long deadline, long dueAt, String firstStep, Containment containment) {
        this(run, template, revision, faction, containment.bounds.dimension, contact, null, 0,
                createdAt, deadline, dueAt, firstStep, Phase.QUEUED, "scheduled", null, 0, null, 0,
                Collections.emptySet(), 0, Collections.emptyList(), null, null, null, containment);
    }

    private EventExecution(UUID source, String template, String revision, String faction, int dimension,
                           BlockPos contact, UUID player, long conflictRevision, long createdAt, long deadline,
                           long dueAt, String step, Phase phase, String detail,
                           UUID supplySite, int stockCost, String assignedLauncher, int expectedReceipts,
                           Set<UUID> receipts, int transitions, List<StepReceipt> previousSteps,
                           UUID originSite, UUID contactEntity, TransportAssignment transport, Containment containment) {
        if (!validKey(template) || !validKey(step) || !validKey(detail) || !revision.matches("[0-9a-f]{64}")
                || createdAt < 0 || dueAt < createdAt || deadline <= createdAt || conflictRevision < 0
                || (originSite == null) != (contactEntity == null)
                || originSite != null && (contact == null || player != null)
                || (player == null && conflictRevision != 0) || expectedReceipts < 0 || expectedReceipts > 16
                || stockCost < 0 || stockCost > 64 || (stockCost == 0) != (supplySite == null)
                || assignedLauncher != null && (supplySite == null || !validLauncher(assignedLauncher))
                || transport != null && (assignedLauncher == null || !assignedLauncher.startsWith("entity/"))
                || receipts.size() > expectedReceipts || transitions < 0 || transitions > 128
                || previousSteps.size() > 11 || previousSteps.stream().anyMatch(receipt -> step.equals(receipt.step))
                || containment != null && (dimension != containment.bounds.dimension || player != null
                    || originSite != null || transport != null || assignedLauncher != null || stockCost != 0
                    || contact == null || !containment.bounds.contains(contact))) {
            throw new IllegalArgumentException("Invalid event execution");
        }
        this.source = java.util.Objects.requireNonNull(source, "source");
        this.id = identity(template, source);
        this.template = template;
        this.revision = revision;
        this.faction = FactionIds.requireValid(faction);
        this.dimension = dimension;
        this.contact = contact;
        this.player = player;
        this.originSite = originSite;
        this.contactEntity = contactEntity;
        this.containment = containment;
        this.conflictRevision = conflictRevision;
        this.createdAt = createdAt;
        this.deadline = deadline;
        this.dueAt = dueAt;
        this.step = step;
        this.phase = phase;
        this.detail = detail;
        this.supplySite = supplySite;
        this.stockCost = stockCost;
        this.assignedLauncher = assignedLauncher;
        this.transport = transport;
        this.expectedReceipts = expectedReceipts;
        this.receipts = Collections.unmodifiableSet(new LinkedHashSet<>(receipts));
        this.transitions = transitions;
        this.previousSteps = Collections.unmodifiableList(new ArrayList<>(previousSteps));
        for (UUID receipt : receipts) {
            if (!ownsEntity(receipt)) throw new IllegalArgumentException("Unexpected native event receipt");
        }
    }

    public static UUID identity(String template, UUID source) {
        return UUID.nameUUIDFromBytes(("event/" + template + "/" + source).getBytes(StandardCharsets.UTF_8));
    }

    public UUID nativeId(int index) {
        return UUID.nameUUIDFromBytes((id + "/" + step + "/" + index).getBytes(StandardCharsets.UTF_8));
    }

    public boolean ownsEntity(UUID entity) {
        for (int index = 0; index < expectedReceipts; index++) {
            if (nativeId(index).equals(entity)) return true;
        }
        return false;
    }

    EventExecution fence(int count, UUID site, int cost, String launcher, TransportAssignment transport) {
        if (phase != Phase.QUEUED || count < 1) throw new IllegalStateException("Event is not ready for dispatch");
        return new EventExecution(source, template, revision, faction, dimension, contact, player, conflictRevision,
                createdAt, deadline, dueAt, step, Phase.DISPATCHING, "native_dispatch_pending",
                site, cost, launcher, count, Collections.emptySet(), transitions + 1, previousSteps, originSite,
                contactEntity, transport, containment);
    }

    public EventExecution observe() {
        if (phase != Phase.DISPATCHING) throw new IllegalStateException("Event has no pending dispatch");
        return replace(step, dueAt, Phase.OBSERVING, "awaiting_native_receipts", expectedReceipts, receipts);
    }

    public EventExecution acceptReceipt(UUID entity) {
        if ((phase != Phase.OBSERVING && phase != Phase.DISPATCHING) || !ownsEntity(entity)
                || receipts.contains(entity)) return this;
        Set<UUID> verified = new LinkedHashSet<>(receipts);
        verified.add(entity);
        return replace(step, dueAt, Phase.OBSERVING, "native_receipt_recorded", expectedReceipts, verified);
    }

    public boolean allReceipts() {
        return expectedReceipts > 0 && receipts.size() == expectedReceipts;
    }

    /** Records an operator recall without releasing the native assignment before it returns. */
    public EventExecution requestRecall() {
        if (phase != Phase.DISPATCHING && phase != Phase.OBSERVING) {
            throw new IllegalStateException("Event does not have a native dispatch to recall");
        }
        return recallRequested() ? this
                : replace(step, dueAt, Phase.OBSERVING, RECALL_REQUESTED, expectedReceipts, receipts);
    }

    public boolean recallRequested() {
        return !phase.terminal() && RECALL_REQUESTED.equals(detail);
    }

    public EventExecution advance(String nextStep, long nextDue, String reason) {
        if (phase.terminal() || step.equals(nextStep)) throw new IllegalStateException("Invalid next event step");
        List<StepReceipt> history = new ArrayList<>(previousSteps);
        history.add(new StepReceipt(step, reason, receipts, assignedLauncher, transport));
        return new EventExecution(source, template, revision, faction, dimension, contact, player, conflictRevision,
                createdAt, deadline, nextDue, nextStep, Phase.QUEUED, reason,
                null, 0, null, 0, Collections.emptySet(), transitions + 1, history, originSite, contactEntity, null, containment);
    }

    public EventExecution close(Phase outcome, String reason) {
        return close(outcome, reason, dueAt);
    }

    public EventExecution close(Phase outcome, String reason, long now) {
        if (phase.terminal() || !outcome.terminal() || (outcome == Phase.COMPLETED && !allReceipts())) {
            throw new IllegalStateException("Invalid event closure");
        }
        return replace(step, now, outcome, reason, expectedReceipts, receipts);
    }

    private EventExecution replace(String cursor, long due, Phase next, String reason, int count, Set<UUID> verified) {
        return new EventExecution(source, template, revision, faction, dimension, contact, player, conflictRevision,
                createdAt, deadline, due, cursor, next, reason, supplySite, stockCost, assignedLauncher, count, verified, transitions + 1,
                previousSteps, originSite, contactEntity, transport, containment);
    }

    private static boolean validLauncher(String key) {
        return key.matches("entity/[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}|tile/-?[0-9]{1,10}/-?[0-9]{1,19}");
    }

    static boolean validKey(String key) {
        return key != null && key.matches("[a-z][a-z0-9_-]{0,63}");
    }

    NBTTagCompound write() {
        NBTTagCompound row = new NBTTagCompound();
        row.setUniqueId("Source", source);
        row.setString("Template", template);
        row.setString("Revision", revision);
        row.setString("Faction", faction);
        row.setInteger("Dimension", dimension);
        if (contact != null) row.setLong("Contact", contact.toLong());
        if (player != null) row.setUniqueId("Player", player);
        if (originSite != null) {
            row.setUniqueId("OriginSite", originSite);
            row.setUniqueId("ContactEntity", contactEntity);
        }
        row.setLong("ConflictRevision", conflictRevision);
        row.setLong("CreatedAt", createdAt);
        row.setLong("Deadline", deadline);
        row.setLong("DueAt", dueAt);
        row.setString("Step", step);
        row.setString("Phase", phase.name());
        row.setString("Detail", detail);
        if (supplySite != null) row.setUniqueId("SupplySite", supplySite);
        row.setInteger("StockCost", stockCost);
        if (assignedLauncher != null) row.setString("Launcher", assignedLauncher);
        if (transport != null) row.setTag("GroundTransport", transport.write());
        if (containment != null) row.setTag("Containment", containment.write());
        row.setInteger("Expected", expectedReceipts);
        row.setInteger("Transitions", transitions);
        row.setTag("Receipts", writeReceipts(receipts));
        if (!previousSteps.isEmpty()) {
            NBTTagList history = new NBTTagList();
            previousSteps.forEach(receipt -> {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setString("Step", receipt.step);
                entry.setString("Outcome", receipt.outcome);
                if (receipt.assignedLauncher != null) entry.setString("Launcher", receipt.assignedLauncher);
                if (receipt.transport != null) entry.setTag("GroundTransport", receipt.transport.write());
                entry.setTag("Receipts", writeReceipts(receipt.nativeReceipts));
                history.appendTag(entry);
            });
            row.setTag("PreviousSteps", history);
        }
        return row;
    }

    static EventExecution read(NBTTagCompound row) {
        if (!row.hasUniqueId("Source") || !row.hasKey("CreatedAt", 4) || !row.hasKey("Deadline", 4)
                || !row.hasKey("DueAt", 4) || !row.hasKey("Receipts", 9)) {
            throw new IllegalArgumentException("Incomplete event execution");
        }
        Set<UUID> receipts = readReceipts(row);
        List<StepReceipt> history = new ArrayList<>();
        if (row.hasKey("PreviousSteps")) {
            NBTTagList entries = row.getTagList("PreviousSteps", 10);
            if (!row.hasKey("PreviousSteps", 9) || entries.tagCount() > 11
                    || entries.tagCount() != ((NBTTagList) row.getTag("PreviousSteps")).tagCount()) {
                throw new IllegalArgumentException("Invalid event step history");
            }
            Set<String> steps = new LinkedHashSet<>();
            for (int index = 0; index < entries.tagCount(); index++) {
                NBTTagCompound entry = entries.getCompoundTagAt(index);
                if (!steps.add(entry.getString("Step"))) throw new IllegalArgumentException("Duplicate event history");
                history.add(new StepReceipt(entry.getString("Step"), entry.getString("Outcome"), readReceipts(entry),
                        entry.hasKey("Launcher", 8) ? entry.getString("Launcher") : null, readTransport(entry)));
            }
        }
        return new EventExecution(row.getUniqueId("Source"), row.getString("Template"), row.getString("Revision"),
                row.getString("Faction"), row.getInteger("Dimension"),
                row.hasKey("Contact", 4) ? BlockPos.fromLong(row.getLong("Contact")) : null,
                row.hasUniqueId("Player") ? row.getUniqueId("Player") : null, row.getLong("ConflictRevision"),
                row.getLong("CreatedAt"), row.getLong("Deadline"), row.getLong("DueAt"), row.getString("Step"),
                Phase.valueOf(row.getString("Phase")), row.getString("Detail"),
                row.hasUniqueId("SupplySite") ? row.getUniqueId("SupplySite") : null,
                row.getInteger("StockCost"), row.hasKey("Launcher", 8) ? row.getString("Launcher") : null,
                row.getInteger("Expected"), receipts, row.getInteger("Transitions"), history,
                row.hasUniqueId("OriginSite") ? row.getUniqueId("OriginSite") : null,
                row.hasUniqueId("ContactEntity") ? row.getUniqueId("ContactEntity") : null, readTransport(row),
                row.hasKey("Containment") ? Containment.read(row.getCompoundTag("Containment")) : null);
    }

    /** Durable attribution and cleanup location. Live dispatch authority is held separately in memory. */
    public static final class Containment {
        public final UUID zone;
        public final UUID operator;
        public final SiteBounds bounds;
        public final BlockPos origin;

        public Containment(UUID zone, UUID operator, SiteBounds bounds, BlockPos origin) {
            this.zone = java.util.Objects.requireNonNull(zone, "zone");
            this.operator = java.util.Objects.requireNonNull(operator, "operator");
            this.bounds = java.util.Objects.requireNonNull(bounds, "bounds");
            this.origin = java.util.Objects.requireNonNull(origin, "origin").toImmutable();
            if (!bounds.contains(this.origin)) throw new IllegalArgumentException("Origin lies outside containment");
        }

        private NBTTagCompound write() {
            NBTTagCompound row = new NBTTagCompound();
            bounds.write(row);
            row.setUniqueId("Zone", zone);
            row.setUniqueId("Operator", operator);
            row.setLong("Origin", origin.toLong());
            return row;
        }

        private static Containment read(NBTTagCompound row) {
            if (!row.hasUniqueId("Zone") || !row.hasUniqueId("Operator") || !row.hasKey("Origin", 4)) {
                throw new IllegalArgumentException("Incomplete event containment");
            }
            return new Containment(row.getUniqueId("Zone"), row.getUniqueId("Operator"), SiteBounds.read(row),
                    BlockPos.fromLong(row.getLong("Origin")));
        }
    }

    private static TransportAssignment readTransport(NBTTagCompound row) {
        return row.hasKey("GroundTransport") ? TransportAssignment.read(row.getCompoundTag("GroundTransport")) : null;
    }

    private static NBTTagList writeReceipts(Set<UUID> receipts) {
        NBTTagList rows = new NBTTagList();
        for (UUID receipt : receipts) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setUniqueId("Entity", receipt);
            rows.appendTag(entry);
        }
        return rows;
    }

    private static Set<UUID> readReceipts(NBTTagCompound row) {
        if (!row.hasKey("Receipts", 9)) throw new IllegalArgumentException("Missing event receipt list");
        Set<UUID> receipts = new LinkedHashSet<>();
        NBTTagList rows = row.getTagList("Receipts", 10);
        if (rows.tagCount() != ((NBTTagList) row.getTag("Receipts")).tagCount() || rows.tagCount() > 16) {
            throw new IllegalArgumentException("Invalid event receipt list");
        }
        for (int index = 0; index < rows.tagCount(); index++) {
            NBTTagCompound receipt = rows.getCompoundTagAt(index);
            if (!receipt.hasUniqueId("Entity") || !receipts.add(receipt.getUniqueId("Entity"))) {
                throw new IllegalArgumentException("Invalid or duplicate event receipt");
            }
        }
        return receipts;
    }

    public static final class StepReceipt {
        public final String step;
        public final String outcome;
        public final Set<UUID> nativeReceipts;
        public final String assignedLauncher;
        public final TransportAssignment transport;

        StepReceipt(String step, String outcome, Set<UUID> nativeReceipts, String assignedLauncher,
                    TransportAssignment transport) {
            if (!validKey(step) || !validKey(outcome) || assignedLauncher != null && !validLauncher(assignedLauncher)) {
                throw new IllegalArgumentException("Invalid step receipt");
            }
            this.assignedLauncher = assignedLauncher;
            this.transport = transport;
            this.step = step;
            this.outcome = outcome;
            this.nativeReceipts = Collections.unmodifiableSet(new LinkedHashSet<>(nativeReceipts));
        }
    }
}

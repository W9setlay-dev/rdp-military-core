package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;

/** Persistent, abstract resource accounts. No account represents native items or fluids. */
public final class MilitaryResourceData extends WorldSavedData {
    public static final String DATA_NAME = "rdp_military_resources";
    private static final Logger LOGGER = LogManager.getLogger(DATA_NAME);
    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_ACCOUNTS = 4096;
    private static final int MAX_TRANSACTIONS = 16384;
    private static final long MAX_UNITS = 1_000_000_000_000L;
    private static final long MAX_INTERVAL_TICKS = 72_000L;
    private static final Pattern RESOURCE_ID =
            Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public enum RegistrationResult {
        CREATED, REPLAYED, CAPACITY
    }

    public enum TransactionKind {
        TRANSFER, CONSUMPTION
    }

    public static final class Account {
        public final UUID site;
        public final int dimension;
        public final String owner;
        public final String resource;
        public final long initialReserve;
        public final long remainingReserve;
        public final long balance;
        public final long capacity;
        public final long unitsPerInterval;
        public final long intervalTicks;
        public final long lastAdvancedTick;
        public final boolean paused;
        public final long pausedAtTick;

        private Account(UUID site, int dimension, String owner, String resource, long initialReserve,
                        long remainingReserve, long balance, long capacity, long unitsPerInterval,
                        long intervalTicks, long lastAdvancedTick, boolean paused, long pausedAtTick) {
            this.site = Objects.requireNonNull(site, "site");
            this.dimension = dimension;
            this.owner = FactionIds.requireValid(owner);
            this.resource = requireResourceId(resource);
            if (initialReserve < 0 || initialReserve > MAX_UNITS || remainingReserve < 0
                    || remainingReserve > initialReserve || balance < 0 || capacity < 1
                    || capacity > MAX_UNITS || balance > capacity || unitsPerInterval < 0
                    || unitsPerInterval > MAX_UNITS || intervalTicks < 1
                    || intervalTicks > MAX_INTERVAL_TICKS || lastAdvancedTick < 0
                    || pausedAtTick < 0 || paused && pausedAtTick < lastAdvancedTick
                    || !paused && pausedAtTick != 0
                    || initialReserve > 0 && unitsPerInterval == 0
                    || initialReserve == 0 && unitsPerInterval != 0) {
                throw new IllegalArgumentException("Invalid military resource account");
            }
            this.initialReserve = initialReserve;
            this.remainingReserve = remainingReserve;
            this.balance = balance;
            this.capacity = capacity;
            this.unitsPerInterval = unitsPerInterval;
            this.intervalTicks = intervalTicks;
            this.lastAdvancedTick = lastAdvancedTick;
            this.paused = paused;
            this.pausedAtTick = pausedAtTick;
        }

        private Account advance(long now, boolean eligible) {
            if (now < lastAdvancedTick || paused && now < pausedAtTick) {
                throw new IllegalArgumentException("Military resource time moved backwards");
            }
            boolean canProduce = eligible && remainingReserve > 0 && balance < capacity;
            if (!canProduce) {
                if (paused) return this;
                return copy(remainingReserve, balance, lastAdvancedTick, true, now);
            }

            long resumedLastTick = lastAdvancedTick;
            if (paused) {
                resumedLastTick = saturatedAdd(resumedLastTick, now - pausedAtTick);
            }
            long elapsed = now - resumedLastTick;
            long intervals = elapsed / intervalTicks;
            if (intervals == 0) {
                return paused ? copy(remainingReserve, balance, resumedLastTick, false, 0) : this;
            }

            long requested = saturatedMultiply(unitsPerInterval, intervals);
            long produced = Math.min(requested, Math.min(remainingReserve, capacity - balance));
            long nextBalance = balance + produced;
            long nextReserve = remainingReserve - produced;
            long nextTick = resumedLastTick + intervals * intervalTicks;
            boolean reachedCapacity = nextBalance == capacity;
            if (reachedCapacity) {
                return copy(nextReserve, nextBalance, now, true, now);
            }
            return copy(nextReserve, nextBalance, nextTick, false, 0);
        }

        private Account withBalance(long nextBalance) {
            return copy(remainingReserve, nextBalance, lastAdvancedTick, paused, pausedAtTick);
        }

        private Account copy(long reserve, long nextBalance, long nextTick, boolean nextPaused,
                             long nextPausedAt) {
            return new Account(site, dimension, owner, resource, initialReserve, reserve, nextBalance,
                    capacity, unitsPerInterval, intervalTicks, nextTick, nextPaused, nextPausedAt);
        }

        private boolean sameDefinition(Account other) {
            return site.equals(other.site) && dimension == other.dimension && owner.equals(other.owner)
                    && resource.equals(other.resource) && initialReserve == other.initialReserve
                    && capacity == other.capacity && unitsPerInterval == other.unitsPerInterval
                    && intervalTicks == other.intervalTicks;
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Site", site);
            tag.setInteger("Dimension", dimension);
            tag.setString("Owner", owner);
            tag.setString("Resource", resource);
            tag.setLong("InitialReserve", initialReserve);
            tag.setLong("RemainingReserve", remainingReserve);
            tag.setLong("Balance", balance);
            tag.setLong("Capacity", capacity);
            tag.setLong("UnitsPerInterval", unitsPerInterval);
            tag.setLong("IntervalTicks", intervalTicks);
            tag.setLong("LastAdvancedTick", lastAdvancedTick);
            tag.setBoolean("Paused", paused);
            tag.setLong("PausedAtTick", pausedAtTick);
            return tag;
        }

        private static Account read(NBTTagCompound tag) {
            if (!tag.hasUniqueId("Site") || !hasType(tag, "Dimension", Constants.NBT.TAG_INT)
                    || !hasType(tag, "Owner", Constants.NBT.TAG_STRING)
                    || !hasType(tag, "Resource", Constants.NBT.TAG_STRING)
                    || !hasType(tag, "InitialReserve", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "RemainingReserve", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "Balance", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "Capacity", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "UnitsPerInterval", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "IntervalTicks", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "LastAdvancedTick", Constants.NBT.TAG_LONG)
                    || !hasType(tag, "Paused", Constants.NBT.TAG_BYTE)
                    || !hasType(tag, "PausedAtTick", Constants.NBT.TAG_LONG)) {
                throw new IllegalArgumentException("Invalid military resource account row");
            }
            return new Account(tag.getUniqueId("Site"), tag.getInteger("Dimension"), tag.getString("Owner"),
                    tag.getString("Resource"), tag.getLong("InitialReserve"), tag.getLong("RemainingReserve"),
                    tag.getLong("Balance"), tag.getLong("Capacity"), tag.getLong("UnitsPerInterval"),
                    tag.getLong("IntervalTicks"), tag.getLong("LastAdvancedTick"), tag.getBoolean("Paused"),
                    tag.getLong("PausedAtTick"));
        }
    }

    private static final class Transaction {
        private final UUID receipt;
        private final TransactionKind kind;
        private final UUID source;
        private final UUID destination;
        private final String resource;
        private final long amount;

        private Transaction(UUID receipt, TransactionKind kind, UUID source, UUID destination,
                            String resource, long amount) {
            this.receipt = Objects.requireNonNull(receipt, "receipt");
            this.kind = Objects.requireNonNull(kind, "kind");
            this.source = Objects.requireNonNull(source, "source");
            this.destination = destination;
            this.resource = requireResourceId(resource);
            if (amount < 1 || amount > MAX_UNITS
                    || kind == TransactionKind.TRANSFER && (destination == null || source.equals(destination))
                    || kind == TransactionKind.CONSUMPTION && destination != null) {
                throw new IllegalArgumentException("Invalid military resource transaction");
            }
            this.amount = amount;
        }

        private boolean matches(Transaction other) {
            return kind == other.kind && source.equals(other.source)
                    && Objects.equals(destination, other.destination) && resource.equals(other.resource)
                    && amount == other.amount;
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Receipt", receipt);
            tag.setString("Kind", kind.name());
            tag.setUniqueId("Source", source);
            if (destination != null) tag.setUniqueId("Destination", destination);
            tag.setString("Resource", resource);
            tag.setLong("Amount", amount);
            return tag;
        }

        private static Transaction read(NBTTagCompound tag) {
            if (!tag.hasUniqueId("Receipt") || !hasType(tag, "Kind", Constants.NBT.TAG_STRING)
                    || !tag.hasUniqueId("Source") || !hasType(tag, "Resource", Constants.NBT.TAG_STRING)
                    || !hasType(tag, "Amount", Constants.NBT.TAG_LONG)
                    || tag.hasKey("Destination") && !tag.hasUniqueId("Destination")) {
                throw new IllegalArgumentException("Invalid military resource transaction row");
            }
            return new Transaction(tag.getUniqueId("Receipt"), TransactionKind.valueOf(tag.getString("Kind")),
                    tag.getUniqueId("Source"), tag.hasUniqueId("Destination")
                    ? tag.getUniqueId("Destination") : null, tag.getString("Resource"), tag.getLong("Amount"));
        }
    }

    private final Thread ownerThread = Thread.currentThread();
    private Map<String, Account> accounts = new TreeMap<>();
    private final Set<String> producers = new TreeSet<>();
    private Map<UUID, Transaction> transactions = new TreeMap<>();
    private long latestAccountTick;
    private NBTTagCompound unreadable;

    public MilitaryResourceData(String name) {
        super(name);
    }

    public static MilitaryResourceData get(WorldServer world) {
        MinecraftServer server = world.getMinecraftServer();
        if (!server.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Military resource access requires the server thread");
        }
        MapStorage storage = server.getWorld(0).getPerWorldStorage();
        MilitaryResourceData data = (MilitaryResourceData) storage.getOrLoadData(
                MilitaryResourceData.class, DATA_NAME);
        if (data == null) {
            data = new MilitaryResourceData(DATA_NAME);
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    public boolean isReadable() {
        return unreadable == null;
    }

    public int accountCount() {
        requireReadable();
        return accounts.size();
    }

    public int transactionCount() {
        requireReadable();
        return transactions.size();
    }

    public Account getAccount(UUID site, String resource) {
        requireReadable();
        return accounts.get(key(Objects.requireNonNull(site, "site"), requireResourceId(resource)));
    }

    public Map<String, Account> accounts() {
        requireReadable();
        return Collections.unmodifiableMap(new TreeMap<>(accounts));
    }

    public RegistrationResult registerAccount(UUID siteId, String resource, long initialReserve,
                                              long capacity, long unitsPerInterval, long intervalTicks,
                                              long now, SimulationData simulation) {
        requireWritable();
        Objects.requireNonNull(simulation, "simulation");
        if (now < 0 || initialReserve < 0 || initialReserve > MAX_UNITS || capacity < 1
                || capacity > MAX_UNITS || unitsPerInterval < 0 || unitsPerInterval > MAX_UNITS
                || intervalTicks < 1 || intervalTicks > MAX_INTERVAL_TICKS
                || initialReserve > 0 && unitsPerInterval == 0
                || initialReserve == 0 && unitsPerInterval != 0) {
            throw new IllegalArgumentException("Invalid military resource account definition");
        }
        SimulationData.Site site = simulation.getSite(Objects.requireNonNull(siteId, "siteId"));
        if (site == null) throw new IllegalArgumentException("Resource account references a missing site");
        Account candidate = new Account(siteId, site.bounds.dimension, site.owner, resource, initialReserve,
                initialReserve, 0, capacity, unitsPerInterval, intervalTicks, now, false, 0);
        String key = key(siteId, candidate.resource);
        Account prior = accounts.get(key);
        if (prior != null) {
            if (!prior.sameDefinition(candidate)) {
                throw new IllegalArgumentException("Conflicting military resource account definition");
            }
            return RegistrationResult.REPLAYED;
        }
        if (accounts.size() >= MAX_ACCOUNTS) return RegistrationResult.CAPACITY;
        storeAccount(key, candidate);
        markDirty();
        return RegistrationResult.CREATED;
    }

    static MilitaryResourceData readSnapshot(NBTTagCompound tag) {
        MilitaryResourceData data = new MilitaryResourceData(DATA_NAME);
        data.load(tag);
        return data;
    }

    MilitaryResourceData snapshotCopy() {
        requireReadable();
        MilitaryResourceData copy = new MilitaryResourceData(DATA_NAME);
        copy.accounts.putAll(accounts);
        copy.producers.addAll(producers);
        copy.transactions.putAll(transactions);
        copy.latestAccountTick = latestAccountTick;
        return copy;
    }

    static final class Production {
        final MilitaryResourceData ledger;
        final long produced;

        private Production(MilitaryResourceData ledger, long produced) {
            this.ledger = ledger;
            this.produced = produced;
        }
    }

    Production prepareProduction(long now, SimulationData simulation) {
        Map<String, Account> updated = productionChanges(now, simulation);
        if (updated.isEmpty()) return null;
        MilitaryResourceData copy = snapshotCopy();
        return new Production(copy, copy.applyProduction(now, updated));
    }

    /** Advances production using saved site state without loading chunks. */
    public long advance(long now, SimulationData simulation) {
        return applyProduction(now, productionChanges(now, simulation));
    }

    private Map<String, Account> productionChanges(long now, SimulationData simulation) {
        requireWritable();
        Objects.requireNonNull(simulation, "simulation");
        if (now < latestAccountTick) throw new IllegalArgumentException("Military resource time moved backwards");
        Map<String, Account> updated = new HashMap<>();
        for (String key : producers) {
            Account account = accounts.get(key);
            SimulationData.Site site = simulation.getSite(account.site);
            boolean eligible = site != null && site.bounds.dimension == account.dimension
                    && site.owner.equals(account.owner) && simulation.serviceAvailable(account.site);
            Account next = account.advance(now, eligible);
            if (next != account) {
                updated.put(key, next);
            }
        }
        return updated;
    }

    private long applyProduction(long now, Map<String, Account> updated) {
        long produced = 0;
        for (Map.Entry<String, Account> change : updated.entrySet()) {
            produced += change.getValue().balance - accounts.get(change.getKey()).balance;
            storeAccount(change.getKey(), change.getValue());
        }
        if (!updated.isEmpty()) markDirty();
        latestAccountTick = now;
        return produced;
    }

    public boolean transfer(UUID receipt, UUID sourceSite, UUID destinationSite,
                            String resource, long amount, SimulationData simulation) {
        requireWritable();
        Objects.requireNonNull(simulation, "simulation");
        String resourceId = requireResourceId(resource);
        Transaction transaction = new Transaction(receipt, TransactionKind.TRANSFER, sourceSite,
                destinationSite, resourceId, amount);
        if (hasReceipt(transaction)) return false;
        Account source = requireOperationalAccount(sourceSite, resourceId, simulation);
        Account destination = requireOperationalAccount(destinationSite, resourceId, simulation);
        if (source.dimension != destination.dimension || !source.owner.equals(destination.owner)) {
            throw new IllegalArgumentException("Resource transfers require sites owned by the same faction and dimension");
        }
        if (source.balance < amount || amount > destination.capacity - destination.balance) {
            throw new IllegalArgumentException("Insufficient resource balance or destination capacity");
        }
        Account debit = source.withBalance(source.balance - amount);
        long creditedBalance = destination.balance + amount;
        Account credit = creditedBalance == destination.capacity && destination.remainingReserve > 0
                ? destination.copy(destination.remainingReserve, creditedBalance, latestAccountTick, true, latestAccountTick)
                : destination.withBalance(creditedBalance);
        record(transaction);
        storeAccount(key(source.site, resourceId), debit);
        storeAccount(key(destination.site, resourceId), credit);
        markDirty();
        return true;
    }

    public boolean consume(UUID receipt, UUID siteId, String resource, long amount, SimulationData simulation) {
        requireWritable();
        Objects.requireNonNull(simulation, "simulation");
        String resourceId = requireResourceId(resource);
        Transaction transaction = new Transaction(receipt, TransactionKind.CONSUMPTION,
                siteId, null, resourceId, amount);
        if (hasReceipt(transaction)) return false;
        Account source = requireOperationalAccount(siteId, resourceId, simulation);
        if (source.balance < amount) throw new IllegalArgumentException("Insufficient resource balance");
        Account next = source.withBalance(source.balance - amount);
        record(transaction);
        storeAccount(key(siteId, resourceId), next);
        markDirty();
        return true;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (unreadable != null) {
            tag.merge(unreadable);
            return tag;
        }
        tag.setInteger("SchemaVersion", SCHEMA_VERSION);
        NBTTagList accountRows = new NBTTagList();
        accounts.values().forEach(account -> accountRows.appendTag(account.write()));
        tag.setTag("Accounts", accountRows);
        NBTTagList transactionRows = new NBTTagList();
        transactions.values().forEach(transaction -> transactionRows.appendTag(transaction.write()));
        tag.setTag("Transactions", transactionRows);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        try {
            load(tag);
            unreadable = null;
        } catch (IllegalArgumentException exception) {
            unreadable = tag.copy();
            LOGGER.error("Cannot read military resource accounts. Preserving the saved data.", exception);
        }
    }

    private void load(NBTTagCompound tag) {
        if (!hasType(tag, "SchemaVersion", Constants.NBT.TAG_INT)
                || tag.getInteger("SchemaVersion") != SCHEMA_VERSION
                || !hasType(tag, "Accounts", Constants.NBT.TAG_LIST)
                || !hasType(tag, "Transactions", Constants.NBT.TAG_LIST)) {
            throw new IllegalArgumentException("Unsupported military resource save");
        }
        NBTTagList accountRows = tag.getTagList("Accounts", Constants.NBT.TAG_COMPOUND);
        NBTTagList transactionRows = tag.getTagList("Transactions", Constants.NBT.TAG_COMPOUND);
        if (accountRows.tagCount() > MAX_ACCOUNTS || transactionRows.tagCount() > MAX_TRANSACTIONS) {
            throw new IllegalArgumentException("Military resource save exceeds its record limit");
        }
        Map<String, Account> loadedAccounts = new TreeMap<>();
        for (int i = 0; i < accountRows.tagCount(); i++) {
            Account account = Account.read(accountRows.getCompoundTagAt(i));
            if (loadedAccounts.put(key(account.site, account.resource), account) != null) {
                throw new IllegalArgumentException("Duplicate military resource account");
            }
        }
        Map<UUID, Transaction> loadedTransactions = new TreeMap<>();
        for (int i = 0; i < transactionRows.tagCount(); i++) {
            Transaction transaction = Transaction.read(transactionRows.getCompoundTagAt(i));
            Account source = loadedAccounts.get(key(transaction.source, transaction.resource));
            Account destination = transaction.destination == null ? null
                    : loadedAccounts.get(key(transaction.destination, transaction.resource));
            if (source == null || transaction.kind == TransactionKind.TRANSFER
                    && (destination == null || source.dimension != destination.dimension
                    || !source.owner.equals(destination.owner))) {
                throw new IllegalArgumentException("Military resource transaction references invalid accounts");
            }
            if (loadedTransactions.put(transaction.receipt, transaction) != null) {
                throw new IllegalArgumentException("Duplicate military resource transaction receipt");
            }
        }
        accounts.clear();
        producers.clear();
        latestAccountTick = 0;
        loadedAccounts.forEach(this::storeAccount);
        transactions = loadedTransactions;
    }

    private void storeAccount(String key, Account account) {
        accounts.put(key, account);
        latestAccountTick = Math.max(latestAccountTick, Math.max(account.lastAdvancedTick, account.pausedAtTick));
        if (!account.paused || account.remainingReserve > 0 && account.balance < account.capacity) {
            producers.add(key);
        } else {
            producers.remove(key);
        }
    }

    private Account requireOperationalAccount(UUID siteId, String resource, SimulationData simulation) {
        Account account = accounts.get(key(Objects.requireNonNull(siteId, "siteId"), resource));
        SimulationData.Site site = simulation.getSite(siteId);
        if (account == null || site == null || site.bounds.dimension != account.dimension
                || !site.owner.equals(account.owner) || !simulation.serviceAvailable(siteId)) {
            throw new IllegalArgumentException("Resource account is not available at the authorized site");
        }
        return account;
    }

    private boolean hasReceipt(Transaction incoming) {
        Transaction prior = transactions.get(incoming.receipt);
        if (prior == null) return false;
        if (!prior.matches(incoming)) {
            throw new IllegalArgumentException("Conflicting military resource receipt");
        }
        return true;
    }

    private void record(Transaction transaction) {
        if (transactions.size() >= MAX_TRANSACTIONS) {
            throw new IllegalStateException("Military resource transaction capacity reached");
        }
        transactions.put(transaction.receipt, transaction);
    }

    private void requireWritable() {
        requireOwnerThread();
        requireReadable();
    }

    private void requireReadable() {
        requireOwnerThread();
        if (unreadable != null) {
            throw new IllegalStateException("Military resource save requires recovery");
        }
    }

    private void requireOwnerThread() {
        if (Thread.currentThread() != ownerThread) {
            throw new IllegalStateException("Military resource access requires its owning server thread");
        }
    }

    private static String key(UUID site, String resource) {
        return site.toString() + "/" + resource;
    }

    static boolean isResourceId(String resource) {
        return resource != null && resource.length() <= 128 && RESOURCE_ID.matcher(resource).matches();
    }

    private static String requireResourceId(String resource) {
        Objects.requireNonNull(resource, "resource");
        if (!isResourceId(resource)) {
            throw new IllegalArgumentException("Invalid strategic resource ID");
        }
        return resource;
    }

    private static boolean hasType(NBTTagCompound tag, String key, int type) {
        return tag.hasKey(key, type);
    }

    private static long saturatedAdd(long left, long right) {
        if (right > 0 && left > Long.MAX_VALUE - right) return Long.MAX_VALUE;
        return left + right;
    }

    private static long saturatedMultiply(long left, long right) {
        if (left == 0 || right == 0) return 0;
        return left > Long.MAX_VALUE / right ? Long.MAX_VALUE : left * right;
    }
}

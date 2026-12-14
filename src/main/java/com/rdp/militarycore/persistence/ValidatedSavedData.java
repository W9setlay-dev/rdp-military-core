package com.rdp.militarycore.persistence;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.*;
import java.util.function.Supplier;

/** MapStorage catches decoding exceptions and caches the failed instance; never use that as an empty ledger. */
public abstract class ValidatedSavedData extends WorldSavedData {
    private boolean initialized;
    private String loadFailure;
    private final String ledgerName;
    private boolean failureReported;
    public static final class Unavailable extends IllegalStateException {
        private Unavailable(String message) { super(message); }
    }
    protected ValidatedSavedData(String name) { super(name); ledgerName = name; }
    protected abstract void readValidated(NBTTagCompound root);
    protected abstract NBTTagCompound writeValidated(NBTTagCompound root);
    @Override public final void readFromNBT(NBTTagCompound root) {
        try { readValidated(root); initialized = true; loadFailure = null; }
        catch (RuntimeException invalid) {
            if (!initialized) loadFailure = invalid.getClass().getSimpleName() + ": " + invalid.getMessage();
            throw invalid;
        }
    }
    @Override public final NBTTagCompound writeToNBT(NBTTagCompound root) {
        if (loadFailure != null) throw new Unavailable("Saved ledger is unreadable: " + loadFailure);
        return writeValidated(root);
    }
    @Override public void markDirty() {
        if (loadFailure != null) throw new Unavailable("Saved ledger is unreadable: " + loadFailure);
        initialized = true; super.markDirty();
    }
    public final void requireReadable() {
        if (!initialized) {
            String reason = "Saved ledger " + ledgerName + " did not decode; restore or repair its file before using this service" + (loadFailure == null ? "" : ": " + loadFailure);
            if (!failureReported) { failureReported = true; org.apache.logging.log4j.LogManager.getLogger("rdp_military_persistence").error(reason); }
            throw new Unavailable(reason);
        }
    }
    public static <T extends ValidatedSavedData> T load(WorldServer world, Class<T> type, String name, Supplier<T> factory) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) throw new IllegalStateException("Saved ledger requires server thread");
        MapStorage storage = world.getPerWorldStorage();
        T data = type.cast(storage.getOrLoadData(type, name));
        if (data == null) {
            data = factory.get(); ((ValidatedSavedData)data).initialized = true;
            storage.setData(name, data);
        }
        data.requireReadable(); return data;
    }
}

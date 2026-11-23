package com.rdp.militarycore.simulation;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** A save-local atomic snapshot for transactions that must survive before the next world save. */
final class DurableSimulationFile {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private static final int MAX_NBT_BYTES = 16 * 1024 * 1024;
    private final Path path;
    private final Path previous;
    private final Path legacy;

    DurableSimulationFile(Path worldDirectory) {
        Path data = worldDirectory.resolve("data");
        path = data.resolve("rdp_military_core_v4.dat");
        previous = data.resolve("rdp_military_core_v3.dat");
        legacy = data.resolve("rdp_military_core_v2.dat");
    }

    NBTTagCompound read() throws IOException {
        return read(path);
    }

    NBTTagCompound readPrevious() throws IOException {
        return read(previous);
    }

    NBTTagCompound readLegacy() throws IOException {
        return read(legacy);
    }

    private static NBTTagCompound read(Path path) throws IOException {
        try (DataInputStream input = new DataInputStream(Files.newInputStream(path))) {
            NBTTagCompound data = CompressedStreamTools.read(input, new NBTSizeTracker(MAX_NBT_BYTES));
            if (input.read() != -1) {
                throw new IOException("Trailing data in " + path);
            }
            return data;
        } catch (NoSuchFileException missing) {
            if (Files.notExists(path)) {
                return null;
            }
            throw missing;
        }
    }

    void replace(NBTTagCompound data) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
        try {
            try (FileOutputStream file = new FileOutputStream(temporary.toFile());
                 DataOutputStream output = new DataOutputStream(new BufferedOutputStream(file))) {
                CompressedStreamTools.write(data, output);
                output.flush();
                if (file.getChannel().size() > MAX_NBT_BYTES / 2) {
                    throw new IOException("Military snapshot exceeds safe read budget");
                }
                file.getFD().sync();
            }
            // Verify the serialized shape against the allocation budget used on restart.
            try (DataInputStream input = new DataInputStream(Files.newInputStream(temporary))) {
                CompressedStreamTools.read(input, new NBTSizeTracker(MAX_NBT_BYTES));
            }
            // A Windows scanner can briefly hold a newly written snapshot open.
            // Keep the atomic move and retry only from the I/O caller.
            for (int attempt = 0; ; attempt++) {
                try {
                    Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    break;
                } catch (AccessDeniedException locked) {
                    if (attempt >= 3 || Files.isDirectory(path)) throw locked;
                    try {
                        Thread.sleep(25L << attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Interrupted while replacing Military snapshot", interrupted);
                    }
                }
            }
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException error) {
                LOGGER.warn("Could not remove temporary military snapshot {}", temporary, error);
            }
        }
    }

    @Override
    public String toString() {
        return path.toString();
    }
}

package com.rdp.militarycore.testing;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Save-local write-ahead snapshot. Failure prevents provider admission. */
final class TestJournal {
    private static final long BUDGET = 16 * 1024 * 1024;
    private final Path path;
    TestJournal(Path world) { path = world.resolve("data").resolve("rdp_faction_test_journal.dat"); }

    NBTTagCompound read() throws IOException {
        if (Files.notExists(path)) return null;
        try (DataInputStream input = new DataInputStream(Files.newInputStream(path))) {
            NBTTagCompound nbt = CompressedStreamTools.read(input, new NBTSizeTracker(BUDGET));
            if (input.read() != -1) throw new IOException("Trailing journal data");
            return nbt;
        }
    }

    void replace(NBTTagCompound snapshot) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "faction-tests-", ".tmp");
        try {
            try (FileOutputStream file = new FileOutputStream(temporary.toFile());
                 DataOutputStream output = new DataOutputStream(new BufferedOutputStream(file))) {
                CompressedStreamTools.write(snapshot, output);
                output.flush();
                if (file.getChannel().size() > BUDGET / 2) throw new IOException("Test journal exceeds allocation budget");
                file.getFD().sync();
            }
            try (DataInputStream input = new DataInputStream(Files.newInputStream(temporary))) {
                CompressedStreamTools.read(input, new NBTSizeTracker(BUDGET));
            }
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}

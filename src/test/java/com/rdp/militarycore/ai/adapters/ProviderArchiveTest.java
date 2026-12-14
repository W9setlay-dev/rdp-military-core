package com.rdp.militarycore.ai.adapters;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import static org.junit.Assert.*;

public class ProviderArchiveTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();
    @Test public void cachedArchiveMustBeReverifiedAfterItsFileChanges() throws Exception {
        Path path = directory.newFile("provider.jar").toPath(); byte[] first = new byte[]{1, 2, 3}, second = new byte[]{3, 2, 1};
        Files.write(path, first); String firstHash = hash(first), secondHash = hash(second);
        assertTrue(ProviderArchive.matches(path, firstHash)); assertTrue(ProviderArchive.matches(path, firstHash));
        long previous = Files.getLastModifiedTime(path).toMillis(); Files.write(path, second); Files.setLastModifiedTime(path, FileTime.fromMillis(previous + 2000));
        assertFalse(ProviderArchive.matches(path, firstHash)); assertTrue(ProviderArchive.matches(path, secondHash));
    }
    private static String hash(byte[] input) throws Exception {
        StringBuilder value = new StringBuilder(); for (byte b : MessageDigest.getInstance("SHA-256").digest(input)) value.append(String.format("%02x", b & 255)); return value.toString();
    }
}

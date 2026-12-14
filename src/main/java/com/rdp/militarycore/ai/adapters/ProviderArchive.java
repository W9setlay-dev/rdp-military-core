package com.rdp.militarycore.ai.adapters;

import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

public final class ProviderArchive {
    private static final Map<Path, ArchiveHash> HASHES = new LinkedHashMap<Path, ArchiveHash>(16, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Path, ArchiveHash> eldest) { return size() > 64; }
    };
    private static final class ArchiveHash {
        final BasicFileAttributes attributes; final String hash;
        ArchiveHash(BasicFileAttributes attributes, String hash) { this.attributes = attributes; this.hash = hash; }
        boolean matches(BasicFileAttributes other) {
            return attributes.size() == other.size() && attributes.lastModifiedTime().equals(other.lastModifiedTime())
                    && attributes.creationTime().equals(other.creationTime()) && Objects.equals(attributes.fileKey(), other.fileKey());
        }
    }
    private ProviderArchive() {}

    public static Path sourceOf(String modId) {
        ModContainer mod = Loader.instance().getIndexedModList().get(modId);
        return mod == null || mod.getSource() == null ? null : mod.getSource().toPath();
    }

    public static boolean matches(Path archive, String sha256) {
        return matchesAny(archive, sha256);
    }

    public static boolean matchesAny(Path archive, String... sha256) {
        return matchedHash(archive, sha256) != null;
    }

    public static String matchedHash(Path archive, String... sha256) {
        if (archive == null) return null;
        try {
            String actual = cachedDigest(archive);
            for (String expected : sha256) {
                if (expected.equals(actual)) return actual;
            }
        } catch (IOException failure) {
            LogManager.getLogger("rdp_military_ai")
                    .warn("Could not verify provider {}", archive, failure);
        }
        return null;
    }

    private static String cachedDigest(Path archive) throws IOException {
        Path path = archive.toRealPath();
        BasicFileAttributes before = Files.readAttributes(path, BasicFileAttributes.class);
        synchronized (HASHES) {
            ArchiveHash saved = HASHES.get(path); if (saved != null && saved.matches(before)) return saved.hash;
        }
        String hash = digest(path);
        BasicFileAttributes after = Files.readAttributes(path, BasicFileAttributes.class);
        ArchiveHash verified = new ArchiveHash(before, hash);
        if (!verified.matches(after)) throw new IOException("Provider archive changed while hashing: " + path);
        synchronized (HASHES) { HASHES.put(path, verified); }
        return hash;
    }

    private static String digest(Path archive) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        try (InputStream input = Files.newInputStream(archive)) {
            byte[] buffer = new byte[16_384];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder value = new StringBuilder(64);
        for (byte b : digest.digest()) {
            value.append(Character.forDigit((b >>> 4) & 15, 16));
            value.append(Character.forDigit(b & 15, 16));
        }
        return value.toString();
    }
}

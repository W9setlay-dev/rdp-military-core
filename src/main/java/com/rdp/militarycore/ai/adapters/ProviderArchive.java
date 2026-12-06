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

public final class ProviderArchive {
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
            String actual = digest(archive);
            for (String expected : sha256) {
                if (expected.equals(actual)) return actual;
            }
        } catch (IOException failure) {
            LogManager.getLogger("rdp_military_ai")
                    .warn("Could not verify provider {}", archive, failure);
        }
        return null;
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

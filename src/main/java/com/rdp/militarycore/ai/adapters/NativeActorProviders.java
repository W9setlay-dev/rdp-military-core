package com.rdp.militarycore.ai.adapters;

import net.minecraft.entity.Entity;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class NativeActorProviders {
    private static final String TECHGUNS_CLASS = "techguns.entities.npcs.ArmySoldier";
    private static final String CUSTOM_NPC_CLASS = "noppes.npcs.entity.EntityCustomNpc";

    private static final Map<String, Pin> PINS;
    static {
        Map<String, Pin> pins = new HashMap<>();
        pins.put(TECHGUNS_CLASS, new Pin("techguns",
                "3a635790470150d5e13f79f71371a027c6c9ed1dc308847b8408036f5fabdaad"));
        pins.put(CUSTOM_NPC_CLASS, new Pin("customnpcs",
                "3cca966c65b6b6f84593813864176a518cfa47de7f5355ec4897adead5416df9"));
        PINS = Collections.unmodifiableMap(pins);
    }

    private final CompletableFuture<Map<String, String>> verified;

    public NativeActorProviders(Executor reader) {
        Map<String, Path> sources = new HashMap<>();
        PINS.forEach((className, pin) -> {
            ModContainer mod = Loader.instance().getIndexedModList().get(pin.mod);
            if (mod != null && mod.getSource() != null) sources.put(className, mod.getSource().toPath());
        });
        verified = CompletableFuture.supplyAsync(() -> verify(sources), reader);
    }

    public boolean isReady() {
        return verified.isDone();
    }

    public String verifiedHash(Entity entity) {
        return verified.getNow(Collections.emptyMap()).get(entity.getClass().getName());
    }

    public String describe() {
        if (!verified.isDone()) return "Actor provider fingerprinting pending";
        return "Matching actor provider archives " + verified.getNow(Collections.emptyMap()).keySet();
    }

    public java.util.function.BooleanSupplier nativeBusy(Entity entity) {
        if (!CUSTOM_NPC_CLASS.equals(entity.getClass().getName())) return () -> false;
        try {
            java.lang.reflect.Method interacting = entity.getClass().getMethod("isInteracting");
            java.lang.reflect.Method attacking = entity.getClass().getMethod("isAttacking");
            java.lang.reflect.Field ai = entity.getClass().getField("ais");
            java.lang.reflect.Method movingType = ai.getType().getMethod("getMovingType");
            java.lang.reflect.Field disabled = ai.getType().getField("aiDisabled");
            return () -> {
                try {
                    Object settings = ai.get(entity);
                    return disabled.getBoolean(settings) || ((Integer) movingType.invoke(settings)) != 0
                            || (Boolean) interacting.invoke(entity) || (Boolean) attacking.invoke(entity);
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException failure) {
            return () -> true;
        }
    }

    private static Map<String, String> verify(Map<String, Path> sources) {
        Map<String, String> result = new HashMap<>();
        sources.forEach((className, path) -> {
            try {
                String hash = digest(path);
                if (PINS.get(className).sha256.equals(hash)) result.put(className, hash);
            } catch (IOException failure) {
                org.apache.logging.log4j.LogManager.getLogger("rdp_military_ai")
                        .warn("Could not verify actor provider {}", path, failure);
            }
        });
        return Collections.unmodifiableMap(result);
    }

    private static String digest(Path path) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        try (InputStream input = Files.newInputStream(path)) {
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

    private static final class Pin {
        final String mod;
        final String sha256;

        Pin(String mod, String sha256) {
            this.mod = mod;
            this.sha256 = sha256;
        }
    }
}

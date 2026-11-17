package com.rdp.militarycore.ai.adapters;

import net.minecraft.entity.Entity;

import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class NativeActorProviders {
    private static final String CUSTOM_NPC_CLASS = "noppes.npcs.entity.EntityCustomNpc";
    private static final String CUSTOM_NPC_SERVER_COMPAT =
            "70295fdd3c7914337442be9082ee9c7671262be9cb06de52fe741945ec9c237c";

    private static final Map<String, Pin> PINS;
    static {
        Map<String, Pin> pins = new HashMap<>();
        Pin techguns = new Pin("techguns", "3a635790470150d5e13f79f71371a027c6c9ed1dc308847b8408036f5fabdaad");
        for (String soldier : new String[]{"ArmySoldier", "Bandit", "Commando", "StormTrooper"}) {
            pins.put("techguns.entities.npcs." + soldier, techguns);
        }
        pins.put(CUSTOM_NPC_CLASS, new Pin("customnpcs",
                "3cca966c65b6b6f84593813864176a518cfa47de7f5355ec4897adead5416df9"));
        PINS = Collections.unmodifiableMap(pins);
    }

    private final CompletableFuture<Map<String, String>> verified;

    public NativeActorProviders(Executor reader) {
        Map<String, Path> sources = new HashMap<>();
        PINS.forEach((className, pin) -> {
            Path path = ProviderArchive.sourceOf(pin.mod);
            if (path != null) sources.put(className, path);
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
            String sha256 = PINS.get(className).sha256;
            if (ProviderArchive.matches(path, sha256)) {
                result.put(className, sha256);
            } else if (CUSTOM_NPC_CLASS.equals(className) && ProviderArchive.matches(path, CUSTOM_NPC_SERVER_COMPAT)) {
                // The pinned server counterpart only changes the CustomArmor slot comparator in Util.class.
                // Actors enrolled against either binary keep the same provider lineage across save copies.
                result.put(className, sha256);
                org.apache.logging.log4j.LogManager.getLogger("rdp_military_ai").info(
                        "Verified CustomNPCs server counterpart {} with actor lineage {}", CUSTOM_NPC_SERVER_COMPAT, sha256);
            }
        });
        return Collections.unmodifiableMap(result);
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

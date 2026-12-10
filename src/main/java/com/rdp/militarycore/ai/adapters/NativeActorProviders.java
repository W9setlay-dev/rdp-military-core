package com.rdp.militarycore.ai.adapters;


import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class NativeActorProviders {
    public static final String WARTECH_GARRISON_SHA256 =
            "72f2b2e7e9694d70b70eb663f600f56a8166429c11e936596f80626b00cf963e";
    private static final String CUSTOM_NPC_CLASS = "noppes.npcs.entity.EntityCustomNpc";
    private static final String GARRISON_NPC_CLASS = "com.wartec.wartecmod.port.garrison.EntityGarrisonNpc";
    public static final String MCHELI_CREW_CLASS = "com.norwood.mcheli.mob.MCH_EntityGunner";
    public static final String MCHELI_PROVIDER_SHA256 =
            "7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703";
    public static final String MCHELI_LAB_SHA256 =
            "eaa3be682f1fd2961709edf87cc239bba05a031b04e55ffdb65139826ec91cab";
    public static final String MCHELI_RADAR_INVISIBLE_SHA256 =
            "cb363df5f6dfbbb83bfd85519212b69c56c75c78c1ef4f5f66151ec82c98d50d";
    public static final String MCHELI_INTERCEPTION_SHA256 =
            "542ea20d11639fd05fdda23db260e97e71910f0c2936dccd060c8fd9dd1d58ac";
    private static final ResourceLocation CALL_OF_THE_HIVE = new ResourceLocation("srparasites", "coth");
    private static final int CUSTOM_NPC_FLYING_NAVIGATION = 1;
    private static final String JETPACK_FLIGHT_TAG = "RdpMilitaryJetpackFlight";
    private static final String PRIOR_NAVIGATION_TAG = "RdpMilitaryPriorNavigation";
    private static final String CUSTOM_NPC_SERVER_COMPAT =
            "70295fdd3c7914337442be9082ee9c7671262be9cb06de52fe741945ec9c237c";

    private static final Map<String, Pin> PINS;
    static {
        Map<String, Pin> pins = new HashMap<>();
        Pin techguns = new Pin("techguns", "3a635790470150d5e13f79f71371a027c6c9ed1dc308847b8408036f5fabdaad");
        for (String soldier : new String[]{"ArmySoldier", "Bandit", "Commando", "StormTrooper"}) {
            pins.put("techguns.entities.npcs." + soldier, techguns);
        }
        pins.put(MCHELI_CREW_CLASS, new Pin("mcheli", MCHELI_PROVIDER_SHA256));
        pins.put(CUSTOM_NPC_CLASS, new Pin("customnpcs",
                "3cca966c65b6b6f84593813864176a518cfa47de7f5355ec4897adead5416df9"));
        pins.put(GARRISON_NPC_CLASS, new Pin("wartecmod", WARTECH_GARRISON_SHA256));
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

    public static boolean hasCallOfTheHive(Entity entity) {
        if (!(entity instanceof EntityLivingBase)) return false;
        Potion effect = ForgeRegistries.POTIONS.getValue(CALL_OF_THE_HIVE);
        return effect != null && "com.dhanantry.scapeandrunparasites.potion.PotionCOTH".equals(effect.getClass().getName())
                && ((EntityLivingBase) entity).isPotionActive(effect);
    }

    public String verifiedHash(Entity entity) {
        return verified.getNow(Collections.emptyMap()).get(entity.getClass().getName());
    }

    public boolean isVerifiedCustomNpc(Entity entity) {
        return entity != null && CUSTOM_NPC_CLASS.equals(entity.getClass().getName())
                && verifiedHash(entity) != null;
    }

    public void checkGarrisonEnrollment(Entity entity, String faction, java.util.UUID operator) {
        if (!GARRISON_NPC_CLASS.equals(entity.getClass().getName())) return;
        try {
            String team = (String) entity.getClass().getMethod("getOwnerTeam").invoke(entity);
            Object owner = entity.getClass().getField("owner").get(entity);
            if (!faction.equals(team) || (owner != null && !owner.equals(operator))) {
                throw new IllegalArgumentException("Enroll a WarTech recruit as its owner and into its existing faction");
            }
        } catch (ReflectiveOperationException failure) {
            throw new IllegalArgumentException("Verified WarTech recruit ownership is unavailable", failure);
        }
    }

    public String mobilityStatus(Entity entity) {
        if (!isVerifiedCustomNpc(entity)) return "CustomNPC provider is not verified";
        try {
            Object ai = customNpcAi(entity);
            int navigation = navigationType(ai);
            boolean jetpackFlight = entity.getEntityData().getBoolean(JETPACK_FLIGHT_TAG);
            return jetpackFlight ? "RDP jetpack flight (CustomNPC native flying navigation)"
                    : navigation == CUSTOM_NPC_FLYING_NAVIGATION
                    ? "CustomNPC native flight (not RDP jetpack mode)"
                    : navigation == 2 ? "CustomNPC native swimming navigation" : "ground navigation";
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not inspect verified CustomNPC navigation", failure);
        }
    }

    public String setJetpackFlight(Entity entity, boolean enabled) {
        if (!isVerifiedCustomNpc(entity)) {
            throw new IllegalArgumentException("Jetpack flight requires the verified CustomNPC provider");
        }
        try {
            Object ai = customNpcAi(entity);
            Method setNavigationType = ai.getClass().getMethod("setNavigationType", int.class);
            NBTTagCompound persistent = entity.getEntityData();
            boolean alreadyEnabled = persistent.getBoolean(JETPACK_FLIGHT_TAG);
            int current = navigationType(ai);
            if (enabled && (Boolean) ai.getClass().getMethod("isAIDisabled").invoke(ai)) {
                throw new IllegalArgumentException("CustomNPC AI must be enabled for flight");
            }
            if (!enabled && !alreadyEnabled) return mobilityStatus(entity);
            if (enabled && alreadyEnabled && current == CUSTOM_NPC_FLYING_NAVIGATION) {
                return mobilityStatus(entity);
            }

            int navigation;
            if (enabled) {
                if (!alreadyEnabled) persistent.setInteger(PRIOR_NAVIGATION_TAG, current);
                navigation = CUSTOM_NPC_FLYING_NAVIGATION;
            } else {
                navigation = persistent.hasKey(PRIOR_NAVIGATION_TAG, 3)
                        ? persistent.getInteger(PRIOR_NAVIGATION_TAG) : 0;
                if (navigation < 0 || navigation > 2) {
                    throw new IllegalStateException("Saved CustomNPC navigation mode is invalid");
                }
            }

            if (entity instanceof net.minecraft.entity.EntityLiving) {
                ((net.minecraft.entity.EntityLiving) entity).getNavigator().clearPath();
            }
            setNavigationType.invoke(ai, navigation);
            entity.getClass().getField("updateAI").setBoolean(entity, true);
            if (enabled) {
                persistent.setBoolean(JETPACK_FLIGHT_TAG, true);
            } else {
                persistent.removeTag(JETPACK_FLIGHT_TAG);
                persistent.removeTag(PRIOR_NAVIGATION_TAG);
            }
            entity.getClass().getMethod("updateClient").invoke(entity);
            return mobilityStatus(entity);
        } catch (InvocationTargetException failure) {
            throw new IllegalStateException("CustomNPC rejected the requested navigation mode",
                    failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Verified CustomNPC mobility API is unavailable", failure);
        }
    }

    public void reconcileJetpackFlight(Entity entity) {
        if (!isVerifiedCustomNpc(entity) || !entity.getEntityData().getBoolean(JETPACK_FLIGHT_TAG)) return;
        try {
            if (navigationType(customNpcAi(entity)) != CUSTOM_NPC_FLYING_NAVIGATION) {
                setJetpackFlight(entity, true);
            }
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not reconcile verified CustomNPC navigation", failure);
        }
    }

    private static Object customNpcAi(Entity entity) throws ReflectiveOperationException {
        Field ai = entity.getClass().getField("ais");
        return ai.get(entity);
    }

    private static int navigationType(Object ai) throws ReflectiveOperationException {
        return (Integer) ai.getClass().getMethod("getNavigationType").invoke(ai);
    }

    public String describe() {
        if (!verified.isDone()) return "Actor provider fingerprinting pending";
        return "Matching actor provider archives " + verified.getNow(Collections.emptyMap()).keySet();
    }

    public java.util.function.BooleanSupplier nativeBusy(Entity entity) {
        if ("com.norwood.mcheli.mob.MCH_EntityGunner".equals(entity.getClass().getName())) return entity::isRiding;
        if (!CUSTOM_NPC_CLASS.equals(entity.getClass().getName())) return () -> false;
        try {
            java.lang.reflect.Method interacting = entity.getClass().getMethod("isInteracting");
            java.lang.reflect.Method attacking = entity.getClass().getMethod("isAttacking");
            java.lang.reflect.Field ai = entity.getClass().getField("ais");
            java.lang.reflect.Method movingType = ai.getType().getMethod("getMovingType");
            java.lang.reflect.Method navigationType = ai.getType().getMethod("getNavigationType");
            java.lang.reflect.Field disabled = ai.getType().getField("aiDisabled");
            return () -> {
                try {
                    Object settings = ai.get(entity);
                    return isNativeBusy(disabled.getBoolean(settings), (Integer) movingType.invoke(settings),
                            (Integer) navigationType.invoke(settings), (Boolean) interacting.invoke(entity),
                            (Boolean) attacking.invoke(entity));
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException failure) {
            return () -> true;
        }
    }

    static boolean isNativeBusy(boolean disabled, int movingState, int navigationType,
                                boolean interacting, boolean attacking) {
        return disabled || (movingState != 0 && navigationType != CUSTOM_NPC_FLYING_NAVIGATION)
                || interacting || attacking;
    }

    private static Map<String, String> verify(Map<String, Path> sources) {
        Map<String, String> result = new HashMap<>();
        sources.forEach((className, path) -> {
            String sha256 = PINS.get(className).sha256;
            boolean verifiedArchive = MCHELI_CREW_CLASS.equals(className)
                    ? verifiedMcHeliArchive(path) != null : ProviderArchive.matches(path, sha256);
            if (verifiedArchive) {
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

    public static String verifiedMcHeliArchive(Path archive) {
        return ProviderArchive.matchedHash(archive, MCHELI_PROVIDER_SHA256, MCHELI_LAB_SHA256,
                MCHELI_INTERCEPTION_SHA256, MCHELI_RADAR_INVISIBLE_SHA256);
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

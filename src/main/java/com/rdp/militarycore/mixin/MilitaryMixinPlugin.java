package com.rdp.militarycore.mixin;

import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.integration.HbmMissileDefense;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/** Inspect optional targets without defining them during early mixin discovery. */
public final class MilitaryMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".MixinWarTechTracking")) {
            return ProviderArchive.matches(ProviderArchive.sourceOf("wartecmod"), com.rdp.militarycore.integration.WarTechProvider.GARRISON_SHA256)
                    && hasNativeMethod(targetClassName, "updateRadarSweep", "(Lnet/minecraft/world/World;IDDDDDILjava/lang/String;I)I")
                    && hasNativeMethod(targetClassName, "selectDefenseThreat", "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;IZILjava/util/function/Predicate;)Lnet/minecraft/entity/Entity;");
        }
        if (mixinClassName.endsWith(".MixinHbmUidCharge")) {
            return ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), com.rdp.militarycore.warfare.uid.HbmUidCharge.SHA256)
                    && hasNativeMethod(targetClassName, "func_77279_a", "(Z)V");
        }
        if (mixinClassName.endsWith(".MixinTechgunsHelicopterVolley")) {
            boolean supported = hasNativeMethod(targetClassName, "func_75250_a", "()Z");
            if (!supported) org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn("Techguns native volley task unavailable; retaining native helicopter AI");
            return supported;
        }
        if (mixinClassName.endsWith(".MixinHbmRadarContacts") || mixinClassName.endsWith(".MixinCoreRadarDetectable")) {
            boolean supported = ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), HbmMissileDefense.SHA256)
                    && hasNativeMethod("com.hbm.api.entity.IRadarDetectableNT", "canBeSeenBy", "(Ljava/lang/Object;)Z")
                    && hasNativeMethod("com.hbm.tileentity.machine.TileEntityMachineRadarNT", "allocateTargets", "()V");
            if (!supported) org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn("HBM radar bridge disabled: verified radar API/archive unavailable");
            return supported;
        }
        if (mixinClassName.endsWith(".MixinTechgunsFactionFriendship")) {
            return hasNativeMethod(targetClassName, "isFriendlyEntity", "(Lnet/minecraft/entity/Entity;)Z");
        }
        if (mixinClassName.endsWith(".MixinCustomNpcMissionDialogue")
                || mixinClassName.endsWith(".MixinCustomNpcNativeQuest")
                || mixinClassName.endsWith(".MixinCustomNpcNativePayout")) {
            String player = "Lnet/minecraft/entity/player/EntityPlayer;";
            String playerMp = "Lnet/minecraft/entity/player/EntityPlayerMP;";
            String npc = "Lnoppes/npcs/entity/EntityNPCInterface;";
            String dialog = "Lnoppes/npcs/controllers/data/Dialog;";
            String quest = "Lnoppes/npcs/controllers/data/Quest;";
            String controller = "noppes.npcs.controllers.PlayerQuestController";
            return hasNativeMethod("noppes.npcs.EventHooks", "onNPCDialog", "(" + npc + player + dialog + ")Z")
                    && hasNativeMethod("noppes.npcs.EventHooks", "onNPCDialogOption", "(" + npc + playerMp + dialog
                            + "Lnoppes/npcs/controllers/data/DialogOption;)Z")
                    && hasNativeMethod(controller, "addActiveQuest", "(" + quest + player + "Z)V")
                    && hasNativeMethod(controller, "setQuestFinished", "(" + quest + player + ")V")
                    && hasNativeMethod("noppes.npcs.NoppesUtilPlayer", "questCompletion",
                            "(" + playerMp + "ILnet/minecraft/item/ItemStack;)V");
        }
        if (mixinClassName.endsWith(".MixinMCHFrontlineTank")) {
            return hasNativeMethod(targetClassName, "onUpdate_Control", "()V");
        }
        if (mixinClassName.endsWith(".MixinMCHSiteAccess")) {
            String player = "(Lnet/minecraft/entity/player/EntityPlayer;)Z";
            return hasNativeMethod(targetClassName, "interactFirstSeat", player)
                    && hasNativeMethod(targetClassName, "func_70300_a", player)
                    && hasNativeMethod(targetClassName, "func_184230_a",
                            "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z")
                    && hasNativeMethod(targetClassName, "useCurrentWeapon",
                            "(Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z")
                    && hasNativeMethod(targetClassName, "supplyAmmo",
                            "(Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)V");
        }
        if (mixinClassName.endsWith(".MixinMCHSiteGunner")) {
            String aircraft = "(Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)V";
            return hasNativeMethod(targetClassName, "shotTarget", aircraft)
                    && hasNativeMethod(targetClassName, "autoUseCountermeasures", aircraft);
        }
        if (mixinClassName.endsWith(".MixinMCHWingmanFpv")) {
            String entity = "Lnet/minecraft/entity/Entity;";
            String wingmanEntry = "Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;";
            String resolve = "(Lnet/minecraft/world/WorldServer;" + entity + wingmanEntry + ")" + entity;
            String fire = "(" + entity + entity + entity + "FFLjava/lang/String;)V";
            return ProviderArchive.matchedHash(ProviderArchive.sourceOf("mcheli"),
                    "eaa3be682f1fd2961709edf87cc239bba05a031b04e55ffdb65139826ec91cab",
                    com.rdp.militarycore.ai.adapters.NativeActorProviders.MCHELI_INTERCEPTION_SHA256,
                    com.rdp.militarycore.ai.adapters.NativeActorProviders.MCHELI_RADAR_INVISIBLE_SHA256) != null
                    && hasNativeMethod(targetClassName, "resolveTarget", resolve)
                    && hasNativeMethod(targetClassName, "tryFire", fire)
                    && hasNativeMethod("com.norwood.mcheli.weapon.MCH_WeaponSet", "use",
                    "(Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z");
        }
        if (mixinClassName.endsWith(".MixinMCHStrikeGuidance")) {
            return com.rdp.militarycore.ai.adapters.NativeActorProviders.verifiedMcHeliArchive(ProviderArchive.sourceOf("mcheli")) != null
                    && (hasNativeMethod(targetClassName, "onUpdate", "()V") || hasNativeMethod(targetClassName, "func_70071_h_", "()V"));
        }
        if (mixinClassName.endsWith(".MixinMCHAirTargeting")) {
            return hasNativeMethod(targetClassName, "isValidAATarget", "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z");
        }
        if (mixinClassName.endsWith(".MixinMCHAAMissileDecoys")) {
            return (hasNativeMethod(targetClassName, "onUpdate", "()V")
                    || hasNativeMethod(targetClassName, "func_70071_h_", "()V"))
                    && hasNativeMethod(targetClassName, "findSeekerDecoy",
                    "(Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/flare/MCH_EntityFlare;");
        }
        if (mixinClassName.endsWith(".MixinCustomNpcCheckpointTarget")) {
            String target = "(Lnet/minecraft/entity/EntityLivingBase;)V";
            return hasNativeMethod(targetClassName, "func_70624_b", target)
                    || hasNativeMethod(targetClassName, "setAttackTarget", target);
        }
        if (mixinClassName.endsWith(".MixinWarTechTechgunsDecoy")) {
            return hasNativeMethod(targetClassName, "tickAirToAir", "()V");
        }
        if (mixinClassName.endsWith(".MixinWarTechBlockDefense")) {
            return hasNativeMethod(targetClassName, "engageTarget", "(Lnet/minecraft/entity/Entity;)Z")
                    && hasNativeMethod("com.wartec.wartecmod.port.integration.HbmPoweredTileEntity",
                    "getOwnerTeam", "()Ljava/lang/String;");
        }
        if (mixinClassName.endsWith(".MixinWarTechLegacySiteDefense")) {
            return ProviderArchive.matches(ProviderArchive.sourceOf("wartecmod"),
                    com.rdp.militarycore.integration.WarTechProvider.GARRISON_SHA256)
                    && hasNativeMethod(targetClassName, "tickShorad", "()V")
                    && hasNativeMethod(targetClassName, "releaseShorad", "(Lnet/minecraft/entity/Entity;)V")
                    && hasNativeMethod(targetClassName, "isGunTargetValid", "(Lnet/minecraft/entity/Entity;)Z")
                    && hasNativeMethod(targetClassName, "fireGunBurst", "(Lnet/minecraft/entity/Entity;DDDD)V");
        }
        if (mixinClassName.endsWith(".MixinWarTechSiteDefense")) {
            return hasNativeMethod(targetClassName, "eligible", "(Lnet/minecraft/entity/Entity;)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechGarrisonTarget")) {
            return hasNativeMethod(targetClassName, "scan", "()V")
                    && hasNativeMethod(targetClassName, "dutyTick", "()V");
        }
        if (mixinClassName.endsWith(".MixinWarTechDefenseFlight")) {
            return hasNativeMethod(targetClassName, "tick",
                    "(Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;I)V");
        }
        if (mixinClassName.endsWith(".MixinWarTechCoreProjectile")
                || mixinClassName.endsWith(".MixinWarTechCoreProjectileTeam")) {
            String entity = "(Lnet/minecraft/entity/Entity;)";
            return ProviderArchive.matches(ProviderArchive.sourceOf("wartecmod"),
                    com.rdp.militarycore.integration.WarTechProvider.GARRISON_SHA256)
                    && hasNativeMethod("com.wartec.wartecmod.port.network.MissileTrackingService",
                            "getTargetTier", entity + "I")
                    && hasNativeMethod("com.wartec.wartecmod.port.integration.NetworkTeamHelper",
                            "getEntityTeam", entity + "Ljava/lang/String;")
                    && hasNativeMethod("com.wartec.wartecmod.port.integration.NetworkTeamHelper",
                            "isFriendly", "(Ljava/lang/String;Lnet/minecraft/entity/Entity;)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechSiteRepair")) {
            return hasNativeMethod(targetClassName, "tryRepairDefense",
                    "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechSiteStrikeImpact")) {
            return hasNativeMethod(targetClassName, "moveToWithImpact", "(DDD)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechFactionImpactBlocks")) {
            return hasNativeMethod(targetClassName, "processBlocks",
                    "(Lnet/minecraft/world/World;Lnet/minecraft/world/Explosion;Ljava/util/Set;"
                            + "Lnet/minecraft/block/state/IBlockState;)V");
        }
        if (mixinClassName.endsWith(".MixinWarTechLinkedMlrs")) {
            return hasNativeMethod(targetClassName, "beginSalvo", "(Lnet/minecraft/entity/player/EntityPlayer;I)Z")
                    && hasNativeMethod(targetClassName, "writeTarget", "(IIIII)V")
                    && hasNativeMethod(targetClassName, "cancelQueue", "()V")
                    && hasNativeMethod(targetClassName, "tickQueue", "()V");
        }
        if (mixinClassName.endsWith(".MixinWarTechParkedVehicle")) {
            return hasNativeMethod(targetClassName, "canManage", "(Lnet/minecraft/entity/player/EntityPlayer;)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechContainedArtillery")) {
            return ProviderArchive.matches(ProviderArchive.sourceOf("wartecmod"),
                    com.rdp.militarycore.integration.WarTechProvider.GARRISON_SHA256)
                    && hasNativeMethod(targetClassName, "func_70071_h_", "()V")
                    && hasNativeMethod(targetClassName, "func_184230_a",
                            "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z")
                    && hasNativeMethod(targetClassName, "func_70097_a", "(Lnet/minecraft/util/DamageSource;F)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechPlanningTerminal")) {
            String descriptor = "(Lnet/minecraft/entity/player/EntityPlayer;)Z";
            return hasNativeMethod(targetClassName, "func_75145_c", descriptor);
        }
        if (mixinClassName.endsWith(".MixinTechgunsCheckpointDamage")) {
            return hasNativeMethod(targetClassName, "isFriendlyDamage", "(Lnet/minecraft/util/DamageSource;)Z");
        }
        if (mixinClassName.endsWith(".MixinTechgunsWorldgenStructure")) {
            return hasNativeMethod(targetClassName, "spawnStructureWorldgen",
                    "(Lnet/minecraft/world/World;IIIIILjava/util/Random;Lnet/minecraft/world/biome/Biome;)V")
                    && hasNativeMethod(targetClassName, "setBlocks",
                    "(Lnet/minecraft/world/World;IIIIIIILtechguns/world/structures/WorldgenStructure$BiomeColorType;Ljava/util/Random;)V");
        }
        if (mixinClassName.endsWith(".MixinTechgunsMilitaryBaseStructure")) {
            return hasNativeMethod(targetClassName, "spawnStructureWorldgen",
                    "(Lnet/minecraft/world/World;IIIIILjava/util/Random;Lnet/minecraft/world/biome/Biome;)V")
                    && hasNativeMethod("techguns.world.structures.MilitaryCamp", "setBlocks",
                    "(Lnet/minecraft/world/World;Ljava/util/Random;)V");
        }
        if (mixinClassName.endsWith(".MixinHbmOilGarrison")) {
            return hasNativeMethod(targetClassName, "canPump", "()Z");
        }
        if (mixinClassName.endsWith(".MixinHbmGenericMissileImpact")) {
            return hasNativeMethod(targetClassName, "onMissileImpact",
                    "(Lnet/minecraft/util/math/RayTraceResult;)V");
        }
        if (mixinClassName.endsWith(".MixinHbmFactionImpactBlocks")) {
            return hasNativeMethod(targetClassName, "process", "(Lcom/hbm/explosion/vanillant/ExplosionVNT;"
                    + "Lnet/minecraft/world/World;DDDLjava/util/HashSet;)V");
        }
        if (mixinClassName.endsWith(".MixinHbmStructureTurret")
                || mixinClassName.endsWith(".MixinHbmStructureSentry")
                || mixinClassName.endsWith(".MixinHbmStructureArtillery")) {
            if (!ProviderArchive.matches(ProviderArchive.sourceOf("hbm"),
                    "43b0a3f71e58cca548d3ff1aa01faf45ad2eaa5477adfcaa9d161300b589266d")) return false;
            String target = "(Lnet/minecraft/entity/Entity;)Z";
            if (mixinClassName.endsWith(".MixinHbmStructureArtillery")) {
                return hasNativeMethod(targetClassName, "sendCommandEntity", target);
            }
            return hasNativeMethod(targetClassName, "entityAcceptableTarget", target)
                    && (!mixinClassName.endsWith(".MixinHbmStructureTurret")
                        || hasNativeMethod(targetClassName, "seekNewTarget", "()V")
                        && hasNativeMethod(targetClassName, "func_73660_a", "()V")
                        && hasNativeMethod(targetClassName, "updateFiringTick", "()V"));
        }
        if (mixinClassName.endsWith(".MixinHbmDefensePad")
                || mixinClassName.endsWith(".MixinHbmDefenseInterception")
                || mixinClassName.endsWith(".MixinHbmBallisticDestruction")) {
            String entity = "Lnet/minecraft/entity/Entity;";
            String result = "Lcom/hbm/interfaces/IBomb$BombReturnCode;";
            return ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), HbmMissileDefense.SHA256)
                    && hasNativeMethod(HbmMissileDefense.BALLISTIC, "killMissile", "()V")
                    && hasNativeMethod(HbmMissileDefense.LAUNCH_PAD, "launchToEntity", "(" + entity + ")" + result)
                    && hasNativeMethod(HbmMissileDefense.LAUNCH_PAD, "launchToCoordinate", "(II)" + result)
                    && hasNativeMethod(HbmMissileDefense.LAUNCH_PAD, "launchFromDesignator", "()" + result)
                    && hasNativeMethod(HbmMissileDefense.LAUNCH_PAD, "finalizeLaunch", "(" + entity + ")V")
                    && hasNativeMethod(HbmMissileDefense.INTERCEPTOR, "func_70071_h_", "()V");
        }
        return true;
    }

    private static boolean hasNativeMethod(String owner, String name, String descriptor) {
        try {
            ClassNode target = MixinService.getService().getBytecodeProvider().getClassNode(owner, false);
            return target != null && target.methods.stream().anyMatch(method ->
                    name.equals(method.name) && descriptor.equals(method.desc));
        } catch (IOException | ClassNotFoundException | LinkageError unavailable) {
            return false;
        }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {}
    @Override public void postApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {
        if (mixinName.endsWith(".MixinHbmUidCharge")) com.rdp.militarycore.warfare.uid.HbmUidCharge.transformed();
    }
}

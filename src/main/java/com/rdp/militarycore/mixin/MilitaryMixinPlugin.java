package com.rdp.militarycore.mixin;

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
                            "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z");
        }
        if (mixinClassName.endsWith(".MixinMCHSiteGunner")) {
            String aircraft = "(Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)V";
            return hasNativeMethod(targetClassName, "shotTarget", aircraft)
                    && hasNativeMethod(targetClassName, "autoUseCountermeasures", aircraft);
        }
        if (mixinClassName.endsWith(".MixinMCHAirTargeting")) {
            return hasNativeMethod(targetClassName, "isValidAATarget", "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z");
        }
        if (mixinClassName.endsWith(".MixinMCHAAMissileDecoys")) {
            return hasNativeMethod(targetClassName, "findSeekerDecoy",
                    "(Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/flare/MCH_EntityFlare;");
        }
        if (mixinClassName.endsWith(".MixinWarTechSiteDefense")) {
            return hasNativeMethod(targetClassName, "eligible", "(Lnet/minecraft/entity/Entity;)Z");
        }
        if (mixinClassName.endsWith(".MixinWarTechParkedVehicle")) {
            return hasNativeMethod(targetClassName, "canManage", "(Lnet/minecraft/entity/player/EntityPlayer;)Z");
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
    @Override public void postApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {}
}

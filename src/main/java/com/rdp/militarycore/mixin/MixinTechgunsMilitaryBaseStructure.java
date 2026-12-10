package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.TechgunsStructurePlacement;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import techguns.world.structures.MilitaryCamp;

import java.util.Random;

@Mixin(value = techguns.world.structures.MilitaryBaseStructure.class, remap = false)
public abstract class MixinTechgunsMilitaryBaseStructure {
    @Redirect(method = "spawnStructureWorldgen", at = @At(value = "INVOKE",
            target = "Ltechguns/world/structures/MilitaryCamp;setBlocks(Lnet/minecraft/world/World;Ljava/util/Random;)V"),
            remap = false)
    private void rdp$recordCompletedCamp(MilitaryCamp camp, World world, Random random) {
        int minX = camp.posX;
        int minY = camp.posY;
        int minZ = camp.posZ;
        int sizeX = camp.sizeX;
        int sizeZ = camp.sizeZ;
        camp.setBlocks(world, random);
        TechgunsStructurePlacement.militaryCampCompleted(world, minX, minY, minZ, sizeX, sizeZ);
    }
}

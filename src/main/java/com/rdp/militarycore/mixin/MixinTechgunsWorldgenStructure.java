package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.TechgunsStructurePlacement;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import techguns.world.structures.WorldgenStructure;
import techguns.world.structures.WorldgenStructure.BiomeColorType;

import java.util.Random;

@Mixin(value = techguns.world.structures.WorldgenStructure.class, remap = false)
public abstract class MixinTechgunsWorldgenStructure {
    @Redirect(method = "spawnStructureWorldgen", at = @At(value = "INVOKE",
            target = "Ltechguns/world/structures/WorldgenStructure;setBlocks(Lnet/minecraft/world/World;IIIIIIILtechguns/world/structures/WorldgenStructure$BiomeColorType;Ljava/util/Random;)V"),
            remap = false)
    private void rdp$recordCompletedPlacement(WorldgenStructure structure, World world,
                                               int minX, int minY, int minZ,
                                               int sizeX, int sizeY, int sizeZ, int rotation,
                                               BiomeColorType biomeColor, Random random) {
        structure.setBlocks(world, minX, minY, minZ, sizeX, sizeY, sizeZ, rotation, biomeColor, random);
        TechgunsStructurePlacement.completed(world, structure.getClass().getSimpleName(), minX, minY, minZ,
                sizeX, sizeY, sizeZ, rotation);
    }
}

package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.RducSpawnerBinding;
import com.rdp.militarycore.integration.TechgunsSiteSpawns;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.tileentity.MobSpawnerBaseLogic;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import techguns.entities.npcs.AttackHelicopter;
import techguns.tileentities.TGSpawnerTileEnt;

@Mixin(value = TGSpawnerTileEnt.class, remap = false)
public abstract class MixinTechgunsSiteSpawner {
    @Shadow protected int delay;
    @Shadow protected int spawndelay;
    @Shadow protected java.util.LinkedList<techguns.entities.npcs.ITGSpawnerNPC> activeMobs;

    @Inject(method = "func_73660_a()V", at = @At("HEAD"), remap = false)
    private void rdp$bindStructureSpawner(CallbackInfo callback) {
        RducSpawnerBinding.reconcile((TileEntity) (Object) this, activeMobs);
    }

    @WrapOperation(method = "func_73660_a()V", at = @At(value = "INVOKE", target =
            "Lnet/minecraftforge/event/ForgeEventFactory;doSpecialSpawn(Lnet/minecraft/entity/EntityLiving;Lnet/minecraft/world/World;FFFLnet/minecraft/tileentity/MobSpawnerBaseLogic;)Z"))
    private boolean rdp$skipSpentSiteHelicopters(EntityLiving mob, World world, float x, float y, float z,
                                                  MobSpawnerBaseLogic spawner, Operation<Boolean> original) {
        if (mob instanceof AttackHelicopter && world instanceof WorldServer) {
            SimulationData.Site site = TechgunsSiteSpawns.at(world, ((TileEntity) (Object) this).getPos());
            if (site != null && TechgunsSiteSpawns.get((WorldServer) world).atLimit(site.id)) {
                delay = spawndelay;
                return true;
            }
        }
        return original.call(mob, world, x, y, z, spawner);
    }

    @WrapOperation(method = "func_73660_a()V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/chunk/storage/AnvilChunkLoader;func_186052_a(Lnet/minecraft/entity/Entity;Lnet/minecraft/world/World;)V"))
    private void rdp$countSuccessfulSiteHelicopters(Entity entity, World world, Operation<Void> original) {
        original.call(entity, world);
        RducSpawnerBinding.onSpawn(world, entity, (TileEntity) (Object) this);
        if (!(entity instanceof AttackHelicopter) || !(world instanceof WorldServer)) return;
        WorldServer serverWorld = (WorldServer) world;
        if (serverWorld.getEntityFromUuid(entity.getUniqueID()) != entity) return;
        SimulationData.Site site = TechgunsSiteSpawns.at(world, ((TileEntity) (Object) this).getPos());
        if (site != null) TechgunsSiteSpawns.get(serverWorld).recordSpawn(site.id);
    }
}

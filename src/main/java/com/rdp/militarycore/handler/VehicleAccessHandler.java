package com.rdp.militarycore.handler;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.aircraft.MCH_EntityHitBox;
import com.norwood.mcheli.aircraft.MCH_EntitySeat;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.integration.GameStagesBridge;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import techguns.entities.npcs.AttackHelicopter;
import net.minecraft.world.WorldServer;

import java.util.Objects;

public final class VehicleAccessHandler {
    public static final String REQUIRED_STAGE = "vehicle_access";

    private final FactionCore core;
    private final TamperDetectionHandler tamperDetection;

    public VehicleAccessHandler(FactionCore core, TamperDetectionHandler tamperDetection) {
        this.core = Objects.requireNonNull(core, "core");
        this.tamperDetection = Objects.requireNonNull(tamperDetection, "tamperDetection");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        Entity vehicle = getSupportedVehicle(target);
        if (vehicle == null || event.getWorld().isRemote
                || !(event.getWorld() instanceof WorldServer) || event.isCanceled()
                || target.world != event.getWorld() || vehicle.world != event.getWorld()
                || vehicle.isDead) {
            return;
        }

        ResourceLocation ownerId = core.getEntityFaction(vehicle);
        if (ownerId == null) {
            return;
        }

        EntityPlayer player = event.getEntityPlayer();
        if (player.world != vehicle.world) {
            return;
        }
        String actorFactionId = FactionPlayerCapability.get(player).getFactionId();
        boolean hasStage = GameStagesBridge.hasStage(player, REQUIRED_STAGE);
        FactionRelation relation = actorFactionId == null ? null
                : core.getRelation(actorFactionId, ownerId.toString());
        if (VehicleAccessPolicy.isAuthorized(actorFactionId, ownerId.toString(),
                relation, hasStage)) {
            return;
        }

        event.setCanceled(true);
        tamperDetection.detonateForVehicle(player, vehicle, ownerId.toString());
    }

    private static Entity getSupportedVehicle(Entity entity) {
        if (entity instanceof MCH_EntityAircraft || entity instanceof AttackHelicopter) {
            return entity;
        }
        if (entity instanceof MCH_EntitySeat) {
            return ((MCH_EntitySeat) entity).getParent();
        }
        if (entity instanceof MCH_EntityHitBox) {
            return ((MCH_EntityHitBox) entity).parent;
        }
        return null;
    }
}

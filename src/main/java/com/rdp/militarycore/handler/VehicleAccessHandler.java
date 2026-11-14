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
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import techguns.entities.npcs.AttackHelicopter;
import net.minecraft.world.WorldServer;

import java.util.Objects;

public final class VehicleAccessHandler {
    public static final String REQUIRED_STAGE = "vehicle_access";

    private final FactionCore core;
    private final TamperDetectionHandler tamperDetection;
    private String mcheliHealth = "MISSING";

    public VehicleAccessHandler(FactionCore core, TamperDetectionHandler tamperDetection) {
        this.core = Objects.requireNonNull(core, "core");
        this.tamperDetection = Objects.requireNonNull(tamperDetection, "tamperDetection");
    }

    public void resolveOptionalVehicles() {
        ModContainer mcheli = Loader.instance().getIndexedModList().get("mcheli");
        if (mcheli == null) {
            mcheliHealth = "MISSING";
        } else {
            mcheliHealth = "1.5".equals(mcheli.getVersion()) && McHeliVehicles.isAvailable()
                    ? "LIMITED: aircraft, seat and hitbox entity interaction"
                    : "INCOMPATIBLE: aircraft, seat or hitbox API differs";
        }
    }

    public String mcheliHealth() {
        return mcheliHealth;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        Entity vehicle = target instanceof AttackHelicopter ? target
                : mcheliHealth.startsWith("LIMITED") ? McHeliVehicles.resolve(target) : null;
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

    private static final class McHeliVehicles {
        static boolean isAvailable() {
            try {
                return Entity.class.isAssignableFrom(MCH_EntityAircraft.class)
                        && Entity.class.isAssignableFrom(MCH_EntitySeat.class)
                        && Entity.class.isAssignableFrom(MCH_EntityHitBox.class)
                        && MCH_EntitySeat.class.getMethod("getParent").getReturnType() == MCH_EntityAircraft.class
                        && MCH_EntityHitBox.class.getField("parent").getType() == MCH_EntityAircraft.class;
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return false;
            }
        }

        static Entity resolve(Entity entity) {
            if (entity instanceof MCH_EntityAircraft) {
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
}

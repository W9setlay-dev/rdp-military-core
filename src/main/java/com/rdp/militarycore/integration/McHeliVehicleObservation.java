package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.weapon.MCH_WeaponInfo;
import com.norwood.mcheli.weapon.MCH_WeaponSet;
import net.minecraft.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Current loaded-world evidence only; observing equipment grants no service or control authority. */
public final class McHeliVehicleObservation {
    private static final int PAGE_SIZE = 12;
    private static final int SLOT_LIMIT = 256;

    private McHeliVehicleObservation() {}

    public static List<String> describe(Entity entity, int page) {
        if (!McHeliVehicleProvider.canObserveState()) {
            return Collections.singletonList("McHeliCE state observation unavailable for this provider archive");
        }
        if (!(entity instanceof MCH_EntityAircraft) || entity.isDead) {
            return Collections.singletonList("No live loaded McHeliCE vehicle with that UUID");
        }
        MCH_EntityAircraft vehicle = (MCH_EntityAircraft) entity;
        if (vehicle.getAcInfo() == null) {
            return Collections.singletonList("UNKNOWN native vehicle definition unavailable");
        }
        int sets = vehicle.getWeaponNum();
        int pages = sets == 0 ? 1 : (sets - 1) / PAGE_SIZE + 1;
        if (page < 1 || page > pages) throw new IllegalArgumentException("Choose page 1 through " + pages);
        List<String> output = new ArrayList<>();
        output.add("McHeliCE vehicle " + vehicle.getUniqueID() + " dimension=" + vehicle.dimension
                + " model=" + vehicle.getTypeName() + " destroyed=" + vehicle.isDestroyed()
                + " fuel=" + vehicle.getFuel() + "/" + vehicle.getMaxFuel()
                + "; current observation only");
        int slots = vehicle.getInventory().getSlots();
        int sampled = Math.min(slots, SLOT_LIMIT);
        int occupied = 0;
        for (int slot = 0; slot < sampled; slot++) {
            if (!vehicle.getInventory().getStackInSlot(slot).isEmpty()) occupied++;
        }
        output.add("Native inventory occupied=" + occupied + " sampledSlots=" + sampled + " totalSlots=" + slots
                + "; includes provider utility slots; cargo custody unverified");
        if (McHeliVehicleProvider.canObserveLabHardpoints()) {
            output.add("Native hardpoints stored=" + vehicle.getHardpointPayloads().tagCount()
                    + " unmapped=" + vehicle.getUnmappedPayloadCount()
                    + " externalMass=" + vehicle.getExternalPayloadMass()
                    + " revision=" + vehicle.getPayloadLoadoutRevision());
        }
        output.add("Native equipment sets=" + sets + " page=" + page + "/" + pages
                + "; ammunition and cooldowns do not prove firing capability");
        int start = (page - 1) * PAGE_SIZE;
        int end = (int) Math.min((long) start + PAGE_SIZE, sets);
        for (int index = start; index < end; index++) {
            MCH_WeaponSet weapon = vehicle.getWeapon(index);
            if (weapon == null) {
                output.add("Equipment set=" + index + " UNKNOWN native state unavailable");
                continue;
            }
            String status = getStatus(index, weapon);
            output.add(status);
        }
        return output;
    }

    @NotNull
    private static String getStatus(int index, MCH_WeaponSet weapon) {
        String status = "Equipment set=" + index + " name=" + weapon.getName()
                + " magazine=" + weapon.getAmmo() + "/" + weapon.getMagSize()
                + " reserve=" + weapon.getRestAllAmmoNum() + " maxAmmo=" + weapon.getMaxAmmo()
                + " cooldown=" + weapon.cooldown + " reloadCooldown=" + weapon.reloadCooldown;
        if (McHeliVehicleProvider.canObserveInterceptionFlags()) {
            MCH_WeaponInfo info = weapon.getInfo();
            if (info != null) status += " canLockMissile=" + info.canLockMissile
                    + " canBeIntercepted=" + info.canBeIntercepted;
        }
        return status;
    }
}

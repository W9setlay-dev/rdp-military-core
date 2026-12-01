package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;

import java.util.Objects;

/** Definition evidence recorded on an enrolled vehicle. Service compatibility requires a native replay. */
public final class AircraftProfile {
    public enum Category { HELICOPTER, FIXED_WING, NAVAL }

    public final Category category;
    public final String definition;
    public final int seats;
    public final int racks;
    public final int cargoSlots;
    public final int fuelCapacity;
    public final boolean uav;

    public AircraftProfile(Category category, String definition, int seats, int racks, int cargoSlots,
                           int fuelCapacity, boolean uav) {
        if (definition == null || definition.trim().isEmpty() || definition.length() > 192
                || definition.chars().anyMatch(Character::isISOControl)
                || seats < 0 || racks < 0 || cargoSlots < 0 || fuelCapacity < 0) {
            throw new IllegalArgumentException("Invalid aircraft definition evidence");
        }
        this.category = Objects.requireNonNull(category, "category");
        this.definition = definition;
        this.seats = seats;
        this.racks = racks;
        this.cargoSlots = cargoSlots;
        this.fuelCapacity = fuelCapacity;
        this.uav = uav;
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Category", category.name());
        tag.setString("Definition", definition);
        tag.setInteger("Seats", seats);
        tag.setInteger("Racks", racks);
        tag.setInteger("CargoSlots", cargoSlots);
        tag.setInteger("FuelCapacity", fuelCapacity);
        tag.setBoolean("Uav", uav);
        return tag;
    }

    static AircraftProfile read(NBTTagCompound tag) {
        if (!tag.hasKey("Category", 8) || !tag.hasKey("Definition", 8)
                || !tag.hasKey("Seats", 3) || !tag.hasKey("Racks", 3) || !tag.hasKey("CargoSlots", 3)
                || !tag.hasKey("FuelCapacity", 3) || !tag.hasKey("Uav", 1)) {
            throw new IllegalArgumentException("Malformed aircraft definition evidence");
        }
        return new AircraftProfile(Category.valueOf(tag.getString("Category")), tag.getString("Definition"),
                tag.getInteger("Seats"), tag.getInteger("Racks"), tag.getInteger("CargoSlots"),
                tag.getInteger("FuelCapacity"), tag.getBoolean("Uav"));
    }

    boolean sameDefinition(AircraftProfile other) {
        return category == other.category && definition.equals(other.definition);
    }

    public String describe() {
        return category + " definition=" + definition + " seats=" + seats + " racks=" + racks
                + " cargoSlots=" + cargoSlots + " fuelCapacity=" + fuelCapacity + " uav=" + uav;
    }
}

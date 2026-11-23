package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.Event;

public final class TechgunsStructurePlacedEvent extends Event {
    public final World world;
    public final String structure;
    public final SiteBounds bounds;

    TechgunsStructurePlacedEvent(World world, String structure, SiteBounds bounds) {
        this.world = world;
        this.structure = structure;
        this.bounds = bounds;
    }
}

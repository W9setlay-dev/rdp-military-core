package com.rdp.militarycore.campaign;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import noppes.npcs.api.NpcAPI;
import noppes.npcs.api.entity.ICustomNpc;
import noppes.npcs.api.handler.data.IDialog;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.data.DialogCategory;
import noppes.npcs.entity.EntityCustomNpc;

/** Isolates the optional Custom NPCs 4.431 linkage from the archive and site ledger. */
final class FieldStationNpc {
    private static final String SITE_TAG = "RdpCampaignFacility";
    private static final String ACTOR_TAG = "RdpCampaignActor";
    private static final String OPENING = "mireya_havel_opening";

    private FieldStationNpc() {}

    static Entity find(WorldServer world, FieldStationData site) {
        Entity entity = world.getEntityFromUuid(site.actor());
        return entity instanceof EntityCustomNpc && entity.isEntityAlive()
                && site.facility().equals(entity.getEntityData().getUniqueId(SITE_TAG))
                && FieldStationData.ACTOR.equals(entity.getEntityData().getString(ACTOR_TAG)) ? entity : null;
    }

    static void reconcile(WorldServer world, FieldStationData site) {
        BlockPos home = CampaignTemplate.anchor(world, FieldStationData.SITE, site.facility(), "actor", FieldStationLayout.actor(site.origin()));
        Entity loaded = find(world, site);
        if (loaded != null) {
            attach(((EntityCustomNpc) loaded).wrappedNPC, site);
            site.establishActor();
            return;
        }
        if (site.actorEstablished() || world.getEntityFromUuid(site.actor()) != null
                || !world.isBlockLoaded(home) || !world.isAirBlock(home) || !world.isAirBlock(home.up())
                || !world.getBlockState(home.down()).isFullCube()
                || !world.getEntitiesWithinAABBExcludingEntity(null,
                        new net.minecraft.util.math.AxisAlignedBB(home, home.add(1, 2, 1))).isEmpty()) {
            return;
        }
        ICustomNpc<?> npc = NpcAPI.Instance().createNPC(world);
        Entity entity = npc.getMCEntity();
        entity.setUniqueId(site.actor());
        entity.getEntityData().setUniqueId(SITE_TAG, site.facility());
        entity.getEntityData().setString(ACTOR_TAG, FieldStationData.ACTOR);
        npc.getDisplay().setName("Dr. Mireya Havel");
        npc.setPosition(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        npc.setHome(home.getX(), home.getY(), home.getZ());
        npc.getAi().setMovingType(0);
        npc.getAi().setReturnsHome(true);
        attach(npc, site);
        if (world.spawnEntity(entity)) site.establishActor();
    }

    private static void attach(ICustomNpc<?> npc, FieldStationData site) {
        String name = "rdp_station_" + site.facility().toString().replace("-", "");
        EntityCustomNpc entity = (EntityCustomNpc) npc.getMCEntity();
        IDialog prior = entity.dialogs.length == 0 ? null : npc.getDialog(0);
        if (prior != null && OPENING.equals(prior.getName()) && prior.getCategory() != null
                && name.equals(prior.getCategory().getName())) {
            return;
        }
        DialogController controller = DialogController.instance;
        DialogCategory category = controller.categories.values().stream()
                .filter(entry -> name.equals(entry.getName())).findFirst().orElse(null);
        if (category == null) {
            category = new DialogCategory();
            category.title = name;
            controller.saveCategory(category);
        }
        IDialog dialog = category.dialogs.values().stream()
                .filter(entry -> OPENING.equals(entry.getName())).findFirst().orElse(null);
        if (dialog == null) {
            dialog = category.create();
            dialog.setName(OPENING);
            dialog.setText("Cross-calibrate instruments. I can only report what our instruments and witnesses support."
                    + "\n\nMy priority is to cross-calibrate instruments. The field record is incomplete.");
            dialog.save();
        }
        npc.setDialog(0, dialog);
        npc.updateClient();
    }
}

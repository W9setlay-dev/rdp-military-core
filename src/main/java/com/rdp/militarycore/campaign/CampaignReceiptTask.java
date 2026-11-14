package com.rdp.militarycore.campaign;

import betterquesting.api.properties.NativeProps;
import betterquesting.api.questing.IQuest;
import betterquesting.api.questing.tasks.ITask;
import betterquesting.api2.client.gui.misc.IGuiRect;
import betterquesting.api2.client.gui.panels.IGuiPanel;
import betterquesting.api2.client.gui.panels.content.PanelTextBox;
import betterquesting.api2.registry.IFactoryData;
import betterquesting.api2.storage.DBEntry;
import betterquesting.api2.utils.ParticipantInfo;
import betterquesting.questing.QuestDatabase;
import betterquesting.questing.tasks.ITaskTickable;
import betterquesting.questing.tasks.TaskRegistry;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Personal Better Questing 4.3.2 view of a Military-owned receipt. */
public final class CampaignReceiptTask implements ITaskTickable {
    static final int OLD_FACTORY_QUEST_ID = 1783000100;
    static final int LIVING_PERIMETER_QUEST_ID = 1783000101;
    private static final ResourceLocation ID = new ResourceLocation("rdp-military-core", "campaign_receipt");
    private final Set<UUID> complete = ConcurrentHashMap.newKeySet();
    private String quest = OldFactoryData.QUEST;

    public static void register() {
        TaskRegistry.INSTANCE.register(new IFactoryData<ITask, NBTTagCompound>() {
            @Override
            public ResourceLocation getRegistryName() { return ID; }

            @Override
            public ITask createNew() { return new CampaignReceiptTask(); }

            @Override
            public ITask loadFromData(NBTTagCompound tag) {
                ITask task = createNew();
                task.readFromNBT(tag);
                return task;
            }
        });
        FMLCommonHandler.instance().bus().register(CampaignReceiptTask.class);
    }

    @SubscribeEvent
    public static void reconcileLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP) || !(event.player.world instanceof WorldServer)) return;
        ParticipantInfo participant = new ParticipantInfo(event.player);
        reconcile(participant, OLD_FACTORY_QUEST_ID);
        reconcile(participant, LIVING_PERIMETER_QUEST_ID);
    }

    private static void reconcile(ParticipantInfo participant, int id) {
        IQuest quest = QuestDatabase.INSTANCE.getValue(id);
        if (quest == null || !isPersonalMirror(quest)) return;
        ITask task = quest.getTasks().getValue(0);
        if (!(task instanceof CampaignReceiptTask)) return;

        CampaignReceiptTask mirror = (CampaignReceiptTask) task;
        mirror.detect(participant, new DBEntry<>(id, quest));
        if (mirror.isComplete(participant.UUID)) {
            quest.update(participant.PLAYER);
        } else if (quest.isComplete(participant.UUID)) {
            quest.resetUser(participant.UUID, false);
            participant.markDirty(Collections.singletonList(id));
        }
    }

    private static boolean isPersonalMirror(IQuest quest) {
        return quest.getRewards().size() == 0 && quest.getTasks().size() == 1
                && !quest.getProperty(NativeProps.GLOBAL) && !quest.getProperty(NativeProps.GLOBAL_SHARE);
    }

    @Override
    public String getUnlocalisedName() { return "Military campaign receipt"; }

    @Override
    public ResourceLocation getFactoryID() { return ID; }

    @Override
    public List<String> getTextForSearch() { return Collections.singletonList(quest); }

    @Override
    public boolean isComplete(UUID player) { return complete.contains(player); }

    @Override
    public void setComplete(UUID player) {
        // Only detect may derive personal progress from a Military receipt.
    }

    @Override
    public void resetUser(UUID player) {
        if (player == null) complete.clear();
        else complete.remove(player);
    }

    @Override
    public void tickTask(ParticipantInfo participant, DBEntry<IQuest> entry) {
        if (participant.PLAYER.ticksExisted % 20 == 0) detect(participant, entry);
    }

    @Override
    public void detect(ParticipantInfo participant, DBEntry<IQuest> entry) {
        if (!(participant.PLAYER instanceof EntityPlayerMP) || !(participant.PLAYER.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) participant.PLAYER.world;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread() || !isPersonalMirror(entry.getValue())) return;
        UUID player = participant.PLAYER.getUniqueID();
        boolean earned = (entry.getID() == OLD_FACTORY_QUEST_ID && OldFactoryData.QUEST.equals(quest)
                && OldFactoryData.get(world).completedQuest(player))
                || (entry.getID() == LIVING_PERIMETER_QUEST_ID && LivingPerimeterData.QUEST.equals(quest)
                && LivingPerimeterData.get(world).completedQuest(player));
        boolean changed = earned ? complete.add(participant.UUID) : complete.remove(participant.UUID);
        if (changed) participant.markDirty(Collections.singletonList(entry.getID()));
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("rdpSchema", 1);
        tag.setString("rdpQuest", quest);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        quest = tag.getInteger("rdpSchema") == 1 ? tag.getString("rdpQuest") : "";
    }

    @Override
    public NBTTagCompound writeProgressToNBT(NBTTagCompound tag, List<UUID> users) {
        NBTTagList list = new NBTTagList();
        for (UUID uuid : complete) {
            if (users != null && !users.contains(uuid)) continue;
            NBTTagCompound entry = new NBTTagCompound();
            entry.setUniqueId("Player", uuid);
            list.appendTag(entry);
        }
        tag.setTag("receipts", list);
        return tag;
    }

    @Override
    public void readProgressFromNBT(NBTTagCompound tag, boolean merge) {
        if (!merge) complete.clear();
        NBTTagList list = tag.getTagList("receipts", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (entry.hasUniqueId("Player")) complete.add(entry.getUniqueId("Player"));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IGuiPanel getTaskGui(IGuiRect rect, DBEntry<IQuest> entry) {
        if (LivingPerimeterData.QUEST.equals(quest)) {
            return new PanelTextBox(rect, "Aim at a live colony beckon and use /rdpperimeter monitor. "
                    + "Alternatively, help the farmstead resident reach the refuge and sign its register.");
        }
        return new PanelTextBox(rect, "Survey the Old Factory scar or read the architect's manifest "
                + "in the Foundation duty archive. Military Core files the evidence.");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public GuiScreen getTaskEditor(GuiScreen parent, DBEntry<IQuest> entry) { return parent; }
}

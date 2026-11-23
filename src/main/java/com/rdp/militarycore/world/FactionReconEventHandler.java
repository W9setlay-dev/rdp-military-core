package com.rdp.militarycore.world;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.FactionReconReportEvent;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.FactionReconReport;
import com.rdp.militarycore.player.IFactionData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class FactionReconEventHandler {
    private final Supplier<FactionReconSavedData> dataSupplier;
    private final List<FactionEventBus.Subscription> subscriptions =
            new ArrayList<FactionEventBus.Subscription>();
    private FactionEventBus startedEventBus;

    public FactionReconEventHandler(Supplier<FactionReconSavedData> dataSupplier) {
        this.dataSupplier = Objects.requireNonNull(dataSupplier, "dataSupplier");
    }

    public synchronized void start(FactionEventBus eventBus) {
        Objects.requireNonNull(eventBus, "eventBus");
        if (startedEventBus != null) {
            if (startedEventBus == eventBus) {
                return;
            }
            throw new IllegalStateException(
                    "Faction recon event handler is already started on another event bus.");
        }
        subscriptions.add(eventBus.subscribe(FactionReconReportEvent.class, this::onReconReport));
        startedEventBus = eventBus;
    }

    public synchronized void stop() {
        for (FactionEventBus.Subscription subscription : subscriptions) {
            subscription.close();
        }
        subscriptions.clear();
        startedEventBus = null;
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        EntityPlayer player = event.player;
        if (!(player.world instanceof WorldServer) || player.world.isRemote) {
            return;
        }
        IFactionData playerData = FactionPlayerCapability.get(player);
        String factionId = playerData.getFactionId();
        if (factionId == null) {
            return;
        }

        WorldServer world = (WorldServer) player.world;
        long cursor = playerData.getLastReconReportSequence(factionId);
        List<FactionReconSavedData.ReportEntry> pending = dataSupplier.get().getReportsAfter(
                factionId, cursor, overworldTime(world),
                FactionReconSavedData.MAX_LOGIN_DELIVERY_BATCH);
        for (FactionReconSavedData.ReportEntry entry : pending) {
            player.sendMessage(new TextComponentString(formatSummary(entry)));
            cursor = entry.getSequence();
            playerData.setLastReconReportSequence(factionId, cursor);
        }
    }

    private void onReconReport(FactionReconReportEvent event) {
        FactionReconSavedData data = dataSupplier.get();
        data.appendReport(event.getFactionId(), event.getReporterId(), event.getReporterName(),
                event.getCreatedAt(), event.getReport());
    }

    private static long overworldTime(WorldServer world) {
        return world.getMinecraftServer().getWorld(0).getTotalWorldTime();
    }

    private static String formatSummary(FactionReconSavedData.ReportEntry entry) {
        FactionReconReport report = entry.getReport();
        int cells = report.getCells().size();
        int contacts = report.getContacts().size();
        return "[RDP] Recon report from " + entry.getReporterName() + " (dimension "
                + report.getDimension() + "): " + cells + " survey cells, "
                + contacts + " contacts.";
    }
}

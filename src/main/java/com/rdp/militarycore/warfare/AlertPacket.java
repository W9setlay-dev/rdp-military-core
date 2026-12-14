package com.rdp.militarycore.warfare;

import com.rdp.militarycore.FactionCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;

/** Client receives a category, compass bearing and confidence, never an entity ID or sensor position. */
public final class AlertPacket implements IMessage {
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("rdp_mil_alert");
    private int kind, bearing, confidence;
    public AlertPacket() {}
    public static void register() { CHANNEL.registerMessage(Handler.class, AlertPacket.class, 0, Side.CLIENT); }
    public static void send(EntityPlayerMP player, ThreatBoard.Kind kind, int bearing, int confidence) {
        AlertPacket packet = new AlertPacket(); packet.kind = kind.ordinal(); packet.bearing = bearing; packet.confidence = confidence; CHANNEL.sendTo(packet, player);
    }
    @Override public void toBytes(ByteBuf out) { out.writeByte(kind); out.writeShort(bearing); out.writeByte(confidence); }
    @Override public void fromBytes(ByteBuf in) {
        kind = in.readUnsignedByte(); bearing = in.readUnsignedShort(); confidence = in.readUnsignedByte();
        if (kind >= ThreatBoard.Kind.values().length || bearing >= 360 || confidence > 100) throw new IllegalArgumentException("Invalid alert summary");
    }
    public static final class Handler implements IMessageHandler<AlertPacket, IMessage> {
        @Override public IMessage onMessage(AlertPacket packet, MessageContext context) {
            FactionCore.PROXY.alert(ThreatBoard.Kind.values()[packet.kind].name(), packet.bearing, packet.confidence); return null;
        }
    }
}

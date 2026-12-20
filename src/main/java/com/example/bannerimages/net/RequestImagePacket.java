package com.example.bannerimages.net;

import com.example.bannerimages.ImageStore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Client -> server: "send me the image with this id". */
public final class RequestImagePacket {
    private final String id;

    public RequestImagePacket(String id) {
        this.id = id;
    }

    public static void encode(RequestImagePacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.id, 64);
    }

    public static RequestImagePacket decode(FriendlyByteBuf buf) {
        return new RequestImagePacket(buf.readUtf(64));
    }

    public static void handle(RequestImagePacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) return;
            // An unknown or malformed id just yields an empty reply ("not found").
            byte[] data = ImageStore.load(msg.id).orElse(new byte[0]);
            BannerNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ImageDataPacket(msg.id, data));
        });
        c.setPacketHandled(true);
    }
}

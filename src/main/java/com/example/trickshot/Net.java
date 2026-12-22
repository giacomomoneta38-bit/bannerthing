package com.example.trickshot;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** Optional on both ends: a server or client without Trickshot is fine (it just doesn't talk). */
public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Trickshot.MODID, "main"), () -> VERSION, v -> true, v -> true);

    private Net() {}

    static void register() {
        int id = 0;
        CHANNEL.messageBuilder(SetStyle.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetStyle::encode).decoder(SetStyle::decode).consumerMainThread(SetStyle::handle).add();
        CHANNEL.messageBuilder(Landed.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Landed::encode).decoder(Landed::decode).consumerMainThread(Landed::handle).add();
    }

    /** Does this player have Trickshot? */
    public static boolean has(ServerPlayer p) {
        return CHANNEL.isRemotePresent(p.connection.connection);
    }

    public static void to(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    /** Your shot style. */
    public record SetStyle(byte style, byte strength) {
        static void encode(SetStyle m, FriendlyByteBuf b) { b.writeByte(m.style); b.writeByte(m.strength); }
        static SetStyle decode(FriendlyByteBuf b) { return new SetStyle(b.readByte(), b.readByte()); }
        static void handle(SetStyle m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) ShotServer.setStyle(p, Style.byId(m.style()), m.strength());
            ctx.get().setPacketHandled(true);
        }
    }

    /** One of your arrows landed: on something (hit) or not. distance in blocks from you. */
    public record Landed(boolean hit, float distance) {
        static void encode(Landed m, FriendlyByteBuf b) { b.writeBoolean(m.hit); b.writeFloat(m.distance); }
        static Landed decode(FriendlyByteBuf b) { return new Landed(b.readBoolean(), b.readFloat()); }
        static void handle(Landed m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.trickshot.client.Score.landed(m.hit(), m.distance()));
            ctx.get().setPacketHandled(true);
        }
    }
}

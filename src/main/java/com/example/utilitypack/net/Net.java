package com.example.utilitypack.net;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.module.Overclock;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** Everything the server and the client tell each other. The mod is required on both sides. */
public final class Net {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(UtilityPack.MODID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private Net() {}

    public static void init() {
        int id = 0;
        CHANNEL.messageBuilder(ToggleSandy.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleSandy::encode).decoder(ToggleSandy::decode).consumerMainThread(ToggleSandy::handle).add();
        CHANNEL.messageBuilder(Zone.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Zone::encode).decoder(Zone::decode).consumerMainThread(Zone::handle).add();
        CHANNEL.messageBuilder(Trail.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Trail::encode).decoder(Trail::decode).consumerMainThread(Trail::handle).add();
        CHANNEL.messageBuilder(Dash.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Dash::encode).decoder(Dash::decode).consumerMainThread(Dash::handle).add();
        CHANNEL.messageBuilder(ParryFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ParryFx::encode).decoder(ParryFx::decode).consumerMainThread(ParryFx::handle).add();
    }

    public static void toPlayer(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    public static void toTrackingAndSelf(Entity e, Object msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), msg);
    }

    public static void toLevel(Entity e, Object msg) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(() -> e.level().dimension()), msg);
    }

    // ------------------------------------------------------------------ client -> server

    /** The Sandevistan key was pressed. */
    public record ToggleSandy() {
        static void encode(ToggleSandy m, FriendlyByteBuf b) {}
        static ToggleSandy decode(FriendlyByteBuf b) { return new ToggleSandy(); }
        static void handle(ToggleSandy m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) Overclock.toggle(p);
            ctx.get().setPacketHandled(true);
        }
    }

    // ------------------------------------------------------------------ server -> client

    /** A time-slow field around an entity switched on/off. entityId -1 = forget all fields. */
    public record Zone(int entityId, boolean active, float radius, float slow) {
        static void encode(Zone m, FriendlyByteBuf b) {
            b.writeInt(m.entityId); b.writeBoolean(m.active); b.writeFloat(m.radius); b.writeFloat(m.slow);
        }
        static Zone decode(FriendlyByteBuf b) {
            return new Zone(b.readInt(), b.readBoolean(), b.readFloat(), b.readFloat());
        }
        static void handle(Zone m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ClientPackets.zone(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Draw afterimages behind an entity. style: 0 = Sandevistan, 1 = Jarona rainbow, 2 = white flash. */
    public record Trail(int entityId, byte style, int ticks) {
        public static final byte SANDY = 0, JARONA = 1, FLASH = 2;
        static void encode(Trail m, FriendlyByteBuf b) { b.writeInt(m.entityId); b.writeByte(m.style); b.writeVarInt(m.ticks); }
        static Trail decode(FriendlyByteBuf b) { return new Trail(b.readInt(), b.readByte(), b.readVarInt()); }
        static void handle(Trail m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ClientPackets.trail(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Push the local player along a direction for a few ticks (ticks 0 = stop now). */
    public record Dash(float dx, float dy, float dz, float speed, int ticks) {
        static void encode(Dash m, FriendlyByteBuf b) {
            b.writeFloat(m.dx); b.writeFloat(m.dy); b.writeFloat(m.dz); b.writeFloat(m.speed); b.writeVarInt(m.ticks);
        }
        static Dash decode(FriendlyByteBuf b) {
            return new Dash(b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt());
        }
        static void handle(Dash m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ClientPackets.dash(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** You parried something. */
    public record ParryFx() {
        static void encode(ParryFx m, FriendlyByteBuf b) {}
        static ParryFx decode(FriendlyByteBuf b) { return new ParryFx(); }
        static void handle(ParryFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ClientPackets.parry());
            ctx.get().setPacketHandled(true);
        }
    }
}

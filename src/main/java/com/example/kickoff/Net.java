package com.example.kickoff;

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

public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Kickoff.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {}

    static void register() {
        int id = 0;
        CHANNEL.messageBuilder(KickPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(KickPacket::encode).decoder(KickPacket::decode).consumerMainThread(KickPacket::handle).add();
        CHANNEL.messageBuilder(ShakePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShakePacket::encode).decoder(ShakePacket::decode).consumerMainThread(ShakePacket::handle).add();
        CHANNEL.messageBuilder(GoalPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GoalPacket::encode).decoder(GoalPacket::decode).consumerMainThread(GoalPacket::handle).add();
    }

    public static void to(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    /** Kick (or pass) a ball. */
    public record KickPacket(int ball, float yaw, float pitch, float power, float curl, float top, boolean chip, boolean pass,
                             boolean perfect, boolean volley) {
        static void encode(KickPacket m, FriendlyByteBuf b) {
            b.writeVarInt(m.ball);
            b.writeFloat(m.yaw);
            b.writeFloat(m.pitch);
            b.writeFloat(m.power);
            b.writeFloat(m.curl);
            b.writeFloat(m.top);
            b.writeBoolean(m.chip);
            b.writeBoolean(m.pass);
            b.writeBoolean(m.perfect);
            b.writeBoolean(m.volley);
        }

        static KickPacket decode(FriendlyByteBuf b) {
            return new KickPacket(b.readVarInt(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readBoolean());
        }

        static void handle(KickPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && Float.isFinite(m.yaw) && Float.isFinite(m.pitch) && Float.isFinite(m.power) && Float.isFinite(m.curl) && Float.isFinite(m.top)) {
                Entity e = p.level().getEntity(m.ball);
                if (e instanceof SoccerBall ball)
                    ball.kick(p, new BallPhysics.Kick(m.yaw, m.pitch, m.power, m.curl, m.top, m.chip, m.pass, false, m.perfect, m.volley));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** Shake the screen (a super shot nearby). */
    public record ShakePacket(int ticks) {
        static void encode(ShakePacket m, FriendlyByteBuf b) { b.writeVarInt(m.ticks); }
        static ShakePacket decode(FriendlyByteBuf b) { return new ShakePacket(b.readVarInt()); }
        static void handle(ShakePacket m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.kickoff.client.KickoffClient.shake(m.ticks()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** GOAL! team = the team that scored. */
    public record GoalPacket(int team, String scorer, int red, int blue) {
        static void encode(GoalPacket m, FriendlyByteBuf b) {
            b.writeByte(m.team);
            b.writeUtf(m.scorer, 32);
            b.writeVarInt(m.red);
            b.writeVarInt(m.blue);
        }

        static GoalPacket decode(FriendlyByteBuf b) {
            return new GoalPacket(b.readByte(), b.readUtf(32), b.readVarInt(), b.readVarInt());
        }

        static void handle(GoalPacket m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.kickoff.client.KickoffClient.goal(m));
            ctx.get().setPacketHandled(true);
        }
    }
}

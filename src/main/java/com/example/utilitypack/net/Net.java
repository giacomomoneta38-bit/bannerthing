package com.example.utilitypack.net;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.module.Bully;
import com.example.utilitypack.module.Jarona;
import com.example.utilitypack.module.RainBoots;
import com.example.utilitypack.module.Overclock;
import com.example.utilitypack.module.Parry;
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
    private static final String PROTOCOL = "5";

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
        CHANNEL.messageBuilder(ParryRequest.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ParryRequest::encode).decoder(ParryRequest::decode).consumerMainThread(ParryRequest::handle).add();
        CHANNEL.messageBuilder(FinalRideFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FinalRideFx::encode).decoder(FinalRideFx::decode).consumerMainThread(FinalRideFx::handle).add();
        CHANNEL.messageBuilder(Holo.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Holo::encode).decoder(Holo::decode).consumerMainThread(Holo::handle).add();
        CHANNEL.messageBuilder(QteResult.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(QteResult::encode).decoder(QteResult::decode).consumerMainThread(QteResult::handle).add();
        CHANNEL.messageBuilder(CineFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CineFx::encode).decoder(CineFx::decode).consumerMainThread(CineFx::handle).add();
        CHANNEL.messageBuilder(OmegaState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OmegaState::encode).decoder(OmegaState::decode).consumerMainThread(OmegaState::handle).add();
        CHANNEL.messageBuilder(HealFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HealFx::encode).decoder(HealFx::decode).consumerMainThread(HealFx::handle).add();
        CHANNEL.messageBuilder(RainStep.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RainStep::encode).decoder(RainStep::decode).consumerMainThread(RainStep::handle).add();
        CHANNEL.messageBuilder(EyeConfig.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(EyeConfig::encode).decoder(EyeConfig::decode).consumerMainThread(EyeConfig::handle).add();
        CHANNEL.messageBuilder(OpenEyeEditor.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenEyeEditor::encode).decoder(OpenEyeEditor::decode).consumerMainThread(OpenEyeEditor::handle).add();
        CHANNEL.messageBuilder(Music.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Music::encode).decoder(Music::decode).consumerMainThread(Music::handle).add();
        CHANNEL.messageBuilder(Whip.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Whip::encode).decoder(Whip::decode).consumerMainThread(Whip::handle).add();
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

    /** Right-click with a sword: sent straight from the input, so it works whatever you're looking at. */
    public record ParryRequest() {
        static void encode(ParryRequest m, FriendlyByteBuf b) {}
        static ParryRequest decode(FriendlyByteBuf b) { return new ParryRequest(); }
        static void handle(ParryRequest m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) Parry.open(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** The Last Jarona QTE was answered (true = countered in time). */
    public record QteResult(boolean success) {
        static void encode(QteResult m, FriendlyByteBuf b) { b.writeBoolean(m.success); }
        static QteResult decode(FriendlyByteBuf b) { return new QteResult(b.readBoolean()); }
        static void handle(QteResult m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) Jarona.qteAnswer(p, m.success());
            ctx.get().setPacketHandled(true);
        }
    }

    /** Rain Boots: the client hopped on a raindrop. */
    public record RainStep() {
        static void encode(RainStep m, FriendlyByteBuf b) {}
        static RainStep decode(FriendlyByteBuf b) { return new RainStep(); }
        static void handle(RainStep m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) RainBoots.step(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Bully eye placement from the /bully gui editor. preview = keep the eyes glowing for a moment. */
    public record EyeConfig(float spacing, float height, float depth) {
        static void encode(EyeConfig m, FriendlyByteBuf b) { b.writeFloat(m.spacing); b.writeFloat(m.height); b.writeFloat(m.depth); }
        static EyeConfig decode(FriendlyByteBuf b) { return new EyeConfig(b.readFloat(), b.readFloat(), b.readFloat()); }
        static void handle(EyeConfig m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.hasPermissions(2)) Bully.setEyes(p, m.spacing(), m.height(), m.depth());
            ctx.get().setPacketHandled(true);
        }
    }

    // ------------------------------------------------------------------ server -> client

    /** Open the Bully eye editor with the current values. */
    public record OpenEyeEditor(float spacing, float height, float depth) {
        static void encode(OpenEyeEditor m, FriendlyByteBuf b) { b.writeFloat(m.spacing); b.writeFloat(m.height); b.writeFloat(m.depth); }
        static OpenEyeEditor decode(FriendlyByteBuf b) { return new OpenEyeEditor(b.readFloat(), b.readFloat(), b.readFloat()); }
        static void handle(OpenEyeEditor m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.EyeEditorScreen.open(m.spacing(), m.height(), m.depth()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Draw a Scarf Whip from this player for `ticks`. */
    public record Whip(int entityId, int ticks) {
        static void encode(Whip m, FriendlyByteBuf b) { b.writeInt(m.entityId); b.writeVarInt(m.ticks); }
        static Whip decode(FriendlyByteBuf b) { return new Whip(b.readInt(), b.readVarInt()); }
        static void handle(Whip m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ScarfClient.whip(m.entityId()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** A player's song changed (track id from Themes.Track, 0 = none). */
    public record Music(int entityId, byte track) {
        static void encode(Music m, FriendlyByteBuf b) { b.writeInt(m.entityId); b.writeByte(m.track); }
        static Music decode(FriendlyByteBuf b) { return new Music(b.readInt(), b.readByte()); }
        static void handle(Music m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.MusicClient.set(m.entityId(), m.track()));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * Jarona cinematics. FINISHER: black screen + finisher sfx. QTE: Last Jarona counter prompt.
     * DIALOGUE: fade to white, then Deltarune boxes (text = lines split by newline).
     * END: back to normal. OMEGA_SUB: "Omega [text]!!!" subtitle for `ticks`.
     */
    public record CineFx(byte type, int ticks, String text) {
        public static final byte FINISHER = 0, QTE = 1, DIALOGUE = 2, END = 3, OMEGA_SUB = 4, HUSH = 5;
        static void encode(CineFx m, FriendlyByteBuf b) { b.writeByte(m.type); b.writeVarInt(m.ticks); b.writeUtf(m.text, 2048); }
        static CineFx decode(FriendlyByteBuf b) { return new CineFx(b.readByte(), b.readVarInt(), b.readUtf(2048)); }
        static void handle(CineFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.Cinematics.packet(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Omega Flowery state of a player: 0 off, 1 transforming (aura), 2 active (aura + theme). */
    public record OmegaState(int entityId, byte phase) {
        static void encode(OmegaState m, FriendlyByteBuf b) { b.writeInt(m.entityId); b.writeByte(m.phase); }
        static OmegaState decode(FriendlyByteBuf b) { return new OmegaState(b.readInt(), b.readByte()); }
        static void handle(OmegaState m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.OmegaClient.state(m.entityId(), m.phase()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Someone was healed: show the green number. */
    public record HealFx(int entityId, float amount) {
        static void encode(HealFx m, FriendlyByteBuf b) { b.writeInt(m.entityId); b.writeFloat(m.amount); }
        static HealFx decode(FriendlyByteBuf b) { return new HealFx(b.readInt(), b.readFloat()); }
        static void handle(HealFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.HealNumbers.add(m.entityId(), m.amount()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Final Ride: phase 0 = start (play the song), 1 = screen goes black, 2 = subtitle line, 3 = back to normal. */
    public record FinalRideFx(byte phase, String text) {
        public static final byte START = 0, BLACK = 1, LINE = 2, END = 3;
        static void encode(FinalRideFx m, FriendlyByteBuf b) { b.writeByte(m.phase); b.writeUtf(m.text, 256); }
        static FinalRideFx decode(FriendlyByteBuf b) { return new FinalRideFx(b.readByte(), b.readUtf(256)); }
        static void handle(FinalRideFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ClientPackets.finalRide(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** A Cyberpunk-style holo message popup. */
    public record Holo(String from, String message) {
        static void encode(Holo m, FriendlyByteBuf b) { b.writeUtf(m.from, 64); b.writeUtf(m.message, 1024); }
        static Holo decode(FriendlyByteBuf b) { return new Holo(b.readUtf(64), b.readUtf(1024)); }
        static void handle(Holo m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.HoloMessages.show(m.from(), m.message()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** A time field around an entity switched on/off. entityId -1 = forget all fields. stop = time stop (Final Ride). */
    public record Zone(int entityId, boolean active, float radius, float slow, boolean stop) {
        public Zone(int entityId, boolean active, float radius, float slow) {
            this(entityId, active, radius, slow, false);
        }
        static void encode(Zone m, FriendlyByteBuf b) {
            b.writeInt(m.entityId); b.writeBoolean(m.active); b.writeFloat(m.radius); b.writeFloat(m.slow); b.writeBoolean(m.stop);
        }
        static Zone decode(FriendlyByteBuf b) {
            return new Zone(b.readInt(), b.readBoolean(), b.readFloat(), b.readFloat(), b.readBoolean());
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
    public record Dash(float dx, float dy, float dz, float speed, int ticks, boolean steer) {
        public Dash(float dx, float dy, float dz, float speed, int ticks) {
            this(dx, dy, dz, speed, ticks, false);
        }
        static void encode(Dash m, FriendlyByteBuf b) {
            b.writeFloat(m.dx); b.writeFloat(m.dy); b.writeFloat(m.dz); b.writeFloat(m.speed); b.writeVarInt(m.ticks); b.writeBoolean(m.steer);
        }
        static Dash decode(FriendlyByteBuf b) {
            return new Dash(b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readBoolean());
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

package com.example.utilitypack.net;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.module.Bully;
import com.example.utilitypack.module.Jarona;
import com.example.utilitypack.module.Juggernaut;
import java.util.List;
import java.util.UUID;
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
    private static final String PROTOCOL = "20";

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
        CHANNEL.messageBuilder(JuggLoadImage.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(JuggLoadImage::encode).decoder(JuggLoadImage::decode).consumerMainThread(JuggLoadImage::handle).add();
        CHANNEL.messageBuilder(JuggApply.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(JuggApply::encode).decoder(JuggApply::decode).consumerMainThread(JuggApply::handle).add();
        CHANNEL.messageBuilder(JuggClear.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(JuggClear::encode).decoder(JuggClear::decode).consumerMainThread(JuggClear::handle).add();
        CHANNEL.messageBuilder(JuggOpen.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(JuggOpen::encode).decoder(JuggOpen::decode).consumerMainThread(JuggOpen::handle).add();
        CHANNEL.messageBuilder(JuggImage.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(JuggImage::encode).decoder(JuggImage::decode).consumerMainThread(JuggImage::handle).add();
        CHANNEL.messageBuilder(JuggState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(JuggState::encode).decoder(JuggState::decode).consumerMainThread(JuggState::handle).add();
        CHANNEL.messageBuilder(JuggHealth.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(JuggHealth::encode).decoder(JuggHealth::decode).consumerMainThread(JuggHealth::handle).add();
        CHANNEL.messageBuilder(JuggRemove.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(JuggRemove::encode).decoder(JuggRemove::decode).consumerMainThread(JuggRemove::handle).add();
        CHANNEL.messageBuilder(Evil.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Evil::encode).decoder(Evil::decode).consumerMainThread(Evil::handle).add();
        CHANNEL.messageBuilder(AmbienceSet.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AmbienceSet::encode).decoder(AmbienceSet::decode).consumerMainThread(AmbienceSet::handle).add();
        CHANNEL.messageBuilder(BossSongs.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BossSongs::encode).decoder(BossSongs::decode).consumerMainThread(BossSongs::handle).add();
        CHANNEL.messageBuilder(HowCute.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HowCute::encode).decoder(HowCute::decode).consumerMainThread(HowCute::handle).add();
        CHANNEL.messageBuilder(WhipRequest.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WhipRequest::encode).decoder(WhipRequest::decode).consumerMainThread(WhipRequest::handle).add();
        CHANNEL.messageBuilder(CyberKey.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CyberKey::encode).decoder(CyberKey::decode).consumerMainThread(CyberKey::handle).add();
        CHANNEL.messageBuilder(MantisLeap.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MantisLeap::encode).decoder(MantisLeap::decode).consumerMainThread(MantisLeap::handle).add();
        CHANNEL.messageBuilder(CyberState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CyberState::encode).decoder(CyberState::decode).consumerMainThread(CyberState::handle).add();
        CHANNEL.messageBuilder(Scan.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Scan::encode).decoder(Scan::decode).consumerMainThread(Scan::handle).add();
        CHANNEL.messageBuilder(Zone.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Zone::encode).decoder(Zone::decode).consumerMainThread(Zone::handle).add();
        CHANNEL.messageBuilder(Trail.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Trail::encode).decoder(Trail::decode).consumerMainThread(Trail::handle).add();
        CHANNEL.messageBuilder(Dash.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Dash::encode).decoder(Dash::decode).consumerMainThread(Dash::handle).add();
        CHANNEL.messageBuilder(ParryFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ParryFx::encode).decoder(ParryFx::decode).consumerMainThread(ParryFx::handle).add();
        CHANNEL.messageBuilder(RoaringState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RoaringState::encode).decoder(RoaringState::decode).consumerMainThread(RoaringState::handle).add();
        CHANNEL.messageBuilder(RoaringCine.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RoaringCine::encode).decoder(RoaringCine::decode).consumerMainThread(RoaringCine::handle).add();
        CHANNEL.messageBuilder(RoaringOffer.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RoaringOffer::encode).decoder(RoaringOffer::decode).consumerMainThread(RoaringOffer::handle).add();
        CHANNEL.messageBuilder(RoaringAnswer.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RoaringAnswer::encode).decoder(RoaringAnswer::decode).consumerMainThread(RoaringAnswer::handle).add();
        CHANNEL.messageBuilder(SnowgraveFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SnowgraveFx::encode).decoder(SnowgraveFx::decode).consumerMainThread(SnowgraveFx::handle).add();
        CHANNEL.messageBuilder(PartyState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PartyState::encode).decoder(PartyState::decode).consumerMainThread(PartyState::handle).add();
        CHANNEL.messageBuilder(PartyList.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PartyList::encode).decoder(PartyList::decode).consumerMainThread(PartyList::handle).add();
        CHANNEL.messageBuilder(PartyTextBox.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PartyTextBox::encode).decoder(PartyTextBox::decode).consumerMainThread(PartyTextBox::handle).add();
        CHANNEL.messageBuilder(PartyMenuAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PartyMenuAction::encode).decoder(PartyMenuAction::decode).consumerMainThread(PartyMenuAction::handle).add();
        CHANNEL.messageBuilder(GravityState.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GravityState::encode).decoder(GravityState::decode).consumerMainThread(GravityState::handle).add();
        CHANNEL.messageBuilder(GravityOther.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GravityOther::encode).decoder(GravityOther::decode).consumerMainThread(GravityOther::handle).add();
        CHANNEL.messageBuilder(WebState.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WebState::encode).decoder(WebState::decode).consumerMainThread(WebState::handle).add();
        CHANNEL.messageBuilder(WebLine.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WebLine::encode).decoder(WebLine::decode).consumerMainThread(WebLine::handle).add();
        CHANNEL.messageBuilder(RocketThrust.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RocketThrust::encode).decoder(RocketThrust::decode).consumerMainThread(RocketThrust::handle).add();
        CHANNEL.messageBuilder(DoubleJump.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(DoubleJump::encode).decoder(DoubleJump::decode).consumerMainThread(DoubleJump::handle).add();
        CHANNEL.messageBuilder(JaronaCancel.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(JaronaCancel::encode).decoder(JaronaCancel::decode).consumerMainThread(JaronaCancel::handle).add();
        CHANNEL.messageBuilder(BikeHonk.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BikeHonk::encode).decoder(BikeHonk::decode).consumerMainThread(BikeHonk::handle).add();
        CHANNEL.messageBuilder(UsurperPower.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UsurperPower::encode).decoder(UsurperPower::decode).consumerMainThread(UsurperPower::handle).add();
        CHANNEL.messageBuilder(SwordKey.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SwordKey::encode).decoder(SwordKey::decode).consumerMainThread(SwordKey::handle).add();
        CHANNEL.messageBuilder(SwordFx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SwordFx::encode).decoder(SwordFx::decode).consumerMainThread(SwordFx::handle).add();
        CHANNEL.messageBuilder(DuelState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DuelState::encode).decoder(DuelState::decode).consumerMainThread(DuelState::handle).add();
    }

    public static void toPlayer(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    public static void toTrackingAndSelf(Entity e, Object msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), msg);
    }

    public static void toTracking(Entity e, Object msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> e), msg);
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

    // ---- Juggernaut (admin GUI -> server). Every one of these checks for operator.

    public record JuggLoadImage(String url) {
        static void encode(JuggLoadImage m, FriendlyByteBuf b) { b.writeUtf(m.url, 2048); }
        static JuggLoadImage decode(FriendlyByteBuf b) { return new JuggLoadImage(b.readUtf(2048)); }
        static void handle(JuggLoadImage m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.hasPermissions(2)) Juggernaut.loadImage(p, m.url());
            ctx.get().setPacketHandled(true);
        }
    }

    /** iconMode: 0 none, 1 the player's face, 2 image. newImage = crop the image loaded with JuggLoadImage. */
    public record JuggApply(String target, String display, int color, float maxHealth, String music, boolean loop,
                            boolean removeOnDeath, byte iconMode, boolean newImage, float cx, float cy, float zoom) {
        static void encode(JuggApply m, FriendlyByteBuf b) {
            b.writeUtf(m.target, 64); b.writeUtf(m.display, 64); b.writeInt(m.color); b.writeFloat(m.maxHealth);
            b.writeUtf(m.music, 256); b.writeBoolean(m.loop); b.writeBoolean(m.removeOnDeath); b.writeByte(m.iconMode);
            b.writeBoolean(m.newImage); b.writeFloat(m.cx); b.writeFloat(m.cy); b.writeFloat(m.zoom);
        }
        static JuggApply decode(FriendlyByteBuf b) {
            return new JuggApply(b.readUtf(64), b.readUtf(64), b.readInt(), b.readFloat(), b.readUtf(256), b.readBoolean(),
                    b.readBoolean(), b.readByte(), b.readBoolean(), b.readFloat(), b.readFloat(), b.readFloat());
        }
        static void handle(JuggApply m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.hasPermissions(2)) Juggernaut.apply(p, m);
            ctx.get().setPacketHandled(true);
        }
    }

    public record JuggClear(String target) {
        static void encode(JuggClear m, FriendlyByteBuf b) { b.writeUtf(m.target, 64); }
        static JuggClear decode(FriendlyByteBuf b) { return new JuggClear(b.readUtf(64)); }
        static void handle(JuggClear m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.hasPermissions(2)) Juggernaut.clear(p, m.target());
            ctx.get().setPacketHandled(true);
        }
    }

    // ------------------------------------------------------------------ server -> client

    /** Save an Ambience Block's settings (creative or operator only, within reach). */
    public record AmbienceSet(net.minecraft.core.BlockPos pos, String song, int radius, float volume) {
        static void encode(AmbienceSet m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); b.writeUtf(m.song, 256); b.writeVarInt(m.radius); b.writeFloat(m.volume); }
        static AmbienceSet decode(FriendlyByteBuf b) { return new AmbienceSet(b.readBlockPos(), b.readUtf(256), b.readVarInt(), b.readFloat()); }
        static void handle(AmbienceSet m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && com.example.utilitypack.block.AmbienceBlock.canEdit(p)
                    && p.distanceToSqr(m.pos.getX() + 0.5, m.pos.getY() + 0.5, m.pos.getZ() + 0.5) < 100
                    && p.level().getBlockEntity(m.pos) instanceof com.example.utilitypack.block.AmbienceBlockEntity be) {
                be.set(m.song, m.radius, m.volume);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** The songs for Ender Dragon and Wither fights. */
    public record BossSongs(String dragon, String wither) {
        static void encode(BossSongs m, FriendlyByteBuf b) { b.writeUtf(m.dragon, 256); b.writeUtf(m.wither, 256); }
        static BossSongs decode(FriendlyByteBuf b) { return new BossSongs(b.readUtf(256), b.readUtf(256)); }
        static void handle(BossSongs m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.WorldMusic.bossSongs(m.dragon(), m.wither()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** /howcute: pink frame, floating hearts and "BEST FRIENDS <3" for these two. */
    public record HowCute(String a, String b, int ticks) {
        static void encode(HowCute m, FriendlyByteBuf buf) { buf.writeUtf(m.a, 64); buf.writeUtf(m.b, 64); buf.writeVarInt(m.ticks); }
        static HowCute decode(FriendlyByteBuf buf) { return new HowCute(buf.readUtf(64), buf.readUtf(64), buf.readVarInt()); }
        static void handle(HowCute m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.HowCuteClient.show(m.a(), m.b(), m.ticks()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Sneak + right-click with an empty hand while wearing the Red Scarf. */
    public record WhipRequest() {
        static void encode(WhipRequest m, FriendlyByteBuf b) {}
        static WhipRequest decode(FriendlyByteBuf b) { return new WhipRequest(); }
        static void handle(WhipRequest m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.module.Scarf.tryWhip(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** A cyberware key was pressed (see Cyberware.KEY_*). */
    public record CyberKey(byte key) {
        static void encode(CyberKey m, FriendlyByteBuf b) { b.writeByte(m.key); }
        static CyberKey decode(FriendlyByteBuf b) { return new CyberKey(b.readByte()); }
        static void handle(CyberKey m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.module.Cyberware.key(p, m.key());
            ctx.get().setPacketHandled(true);
        }
    }

    /** Empty-hand right-click with Mantis Blades out: pounce. */
    public record MantisLeap() {
        static void encode(MantisLeap m, FriendlyByteBuf b) {}
        static MantisLeap decode(FriendlyByteBuf b) { return new MantisLeap(); }
        static void handle(MantisLeap m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.module.Mantis.pounce(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** A player's visible cyberware state: part 0 = Mantis Blades out, 1 = Optical Camo on. */
    public record CyberState(int entityId, byte part, boolean on) {
        static void encode(CyberState m, FriendlyByteBuf b) { b.writeInt(m.entityId); b.writeByte(m.part); b.writeBoolean(m.on); }
        static CyberState decode(FriendlyByteBuf b) { return new CyberState(b.readInt(), b.readByte(), b.readBoolean()); }
        static void handle(CyberState m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.CyberClient.state(m.entityId(), m.part(), m.on()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Kiroshi scan pulse for the local player. */
    public record Scan(int ticks, int radius) {
        static void encode(Scan m, FriendlyByteBuf b) { b.writeVarInt(m.ticks); b.writeVarInt(m.radius); }
        static Scan decode(FriendlyByteBuf b) { return new Scan(b.readVarInt(), b.readVarInt()); }
        static void handle(Scan m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.CyberClient.scan(m.ticks(), m.radius()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Deltarune-style "... don't forget, Kris..." message. */
    public record Evil(String text) {
        static void encode(Evil m, FriendlyByteBuf b) { b.writeUtf(m.text, 512); }
        static Evil decode(FriendlyByteBuf b) { return new Evil(b.readUtf(512)); }
        static void handle(Evil m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.EvilMessage.show(m.text()));
            ctx.get().setPacketHandled(true);
        }
    }

    public record JuggOpen(List<String> players, List<String> juggernauts) {
        static void encode(JuggOpen m, FriendlyByteBuf b) {
            b.writeCollection(m.players, (bb, s) -> bb.writeUtf(s, 64));
            b.writeCollection(m.juggernauts, (bb, s) -> bb.writeUtf(s, 64));
        }
        static JuggOpen decode(FriendlyByteBuf b) {
            return new JuggOpen(b.readList(bb -> bb.readUtf(64)), b.readList(bb -> bb.readUtf(64)));
        }
        static void handle(JuggOpen m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.JuggernautScreen.open(m.players(), m.juggernauts()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** The image the admin asked for (a preview to crop), or an error. */
    public record JuggImage(byte[] preview, String error) {
        static void encode(JuggImage m, FriendlyByteBuf b) { b.writeByteArray(m.preview); b.writeUtf(m.error, 512); }
        static JuggImage decode(FriendlyByteBuf b) { return new JuggImage(b.readByteArray(1_000_000), b.readUtf(512)); }
        static void handle(JuggImage m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.JuggernautScreen.imageLoaded(m.preview(), m.error()));
            ctx.get().setPacketHandled(true);
        }
    }

    public record JuggState(UUID id, String display, int color, byte iconMode, byte[] icon, String music, boolean loop) {
        static void encode(JuggState m, FriendlyByteBuf b) {
            b.writeUUID(m.id); b.writeUtf(m.display, 64); b.writeInt(m.color); b.writeByte(m.iconMode);
            b.writeByteArray(m.icon); b.writeUtf(m.music, 256); b.writeBoolean(m.loop);
        }
        static JuggState decode(FriendlyByteBuf b) {
            return new JuggState(b.readUUID(), b.readUtf(64), b.readInt(), b.readByte(), b.readByteArray(200_000), b.readUtf(256), b.readBoolean());
        }
        static void handle(JuggState m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.JuggernautClient.state(m));
            ctx.get().setPacketHandled(true);
        }
    }

    public record JuggHealth(UUID id, float health, float max) {
        static void encode(JuggHealth m, FriendlyByteBuf b) { b.writeUUID(m.id); b.writeFloat(m.health); b.writeFloat(m.max); }
        static JuggHealth decode(FriendlyByteBuf b) { return new JuggHealth(b.readUUID(), b.readFloat(), b.readFloat()); }
        static void handle(JuggHealth m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.JuggernautClient.health(m.id(), m.health(), m.max()));
            ctx.get().setPacketHandled(true);
        }
    }

    public record JuggRemove(UUID id) {
        static void encode(JuggRemove m, FriendlyByteBuf b) { b.writeUUID(m.id); }
        static JuggRemove decode(FriendlyByteBuf b) { return new JuggRemove(b.readUUID()); }
        static void handle(JuggRemove m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.JuggernautClient.remove(m.id()));
            ctx.get().setPacketHandled(true);
        }
    }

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
    /** The Roaring's state for this client. */
    public record RoaringState(byte stage, float progress, String usurper, int flags, long fountain, int endingTick) {
        static void encode(RoaringState m, FriendlyByteBuf b) {
            b.writeByte(m.stage); b.writeFloat(m.progress); b.writeUtf(m.usurper, 40); b.writeVarInt(m.flags); b.writeLong(m.fountain); b.writeVarInt(m.endingTick);
        }
        static RoaringState decode(FriendlyByteBuf b) {
            return new RoaringState(b.readByte(), b.readFloat(), b.readUtf(40), b.readVarInt(), b.readLong(), b.readVarInt());
        }
        static void handle(RoaringState m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.RoaringClient.state(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** One-off Roaring moments for the client to show. */
    public record RoaringCine(byte kind, int ticks, String text) {
        public static final byte REVEAL = 0, MUSIC_STOP = 1, FOCUS = 2, FINAL_FORM = 3, MUSIC_CLIMAX = 4, END_DARK = 5,
                MUSIC_FADE = 6, RESTORE = 7, END_LIGHT = 8, END_DEFEAT = 9, CORRUPT = 10, HERO_RIDE = 11, HERO_FALTER = 12;
        static void encode(RoaringCine m, FriendlyByteBuf b) { b.writeByte(m.kind); b.writeVarInt(m.ticks); b.writeUtf(m.text, 64); }
        static RoaringCine decode(FriendlyByteBuf b) { return new RoaringCine(b.readByte(), b.readVarInt(), b.readUtf(64)); }
        static void handle(RoaringCine m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.RoaringClient.cine(m.kind(), m.ticks(), m.text()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Opens the secret "become the Usurper?" screen. */
    public record RoaringOffer() {
        static void encode(RoaringOffer m, FriendlyByteBuf b) {}
        static RoaringOffer decode(FriendlyByteBuf b) { return new RoaringOffer(); }
        static void handle(RoaringOffer m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.RoaringClient.openOffer());
            ctx.get().setPacketHandled(true);
        }
    }

    public record RoaringAnswer(boolean accept) {
        static void encode(RoaringAnswer m, FriendlyByteBuf b) { b.writeBoolean(m.accept); }
        static RoaringAnswer decode(FriendlyByteBuf b) { return new RoaringAnswer(b.readBoolean()); }
        static void handle(RoaringAnswer m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.roaring.Roaring.answer(p, m.accept());
            ctx.get().setPacketHandled(true);
        }
    }

    /** Snowgrave's storm on an entity: START, or END (the storm clears). */
    public record SnowgraveFx(int entityId, byte phase) {
        public static final byte START = 0, END = 1;
        static void encode(SnowgraveFx m, FriendlyByteBuf b) { b.writeVarInt(m.entityId); b.writeByte(m.phase); }
        static SnowgraveFx decode(FriendlyByteBuf b) { return new SnowgraveFx(b.readVarInt(), b.readByte()); }
        static void handle(SnowgraveFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.SnowgraveClient.packet(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Your party and everyone's bars. name "" = not in a party. */
    public record PartyState(String name, String leader, boolean hud, java.util.List<Member> members) {
        public record Member(java.util.UUID id, String name, boolean online, float hp, float maxHp, int armor, int food, float absorb) {}
        static void encode(PartyState m, FriendlyByteBuf b) {
            b.writeUtf(m.name, 64); b.writeUtf(m.leader, 64); b.writeBoolean(m.hud);
            b.writeVarInt(m.members.size());
            for (Member x : m.members) {
                b.writeUUID(x.id); b.writeUtf(x.name, 32); b.writeBoolean(x.online);
                b.writeFloat(x.hp); b.writeFloat(x.maxHp); b.writeVarInt(x.armor); b.writeVarInt(x.food); b.writeFloat(x.absorb);
            }
        }
        static PartyState decode(FriendlyByteBuf b) {
            String n = b.readUtf(64), l = b.readUtf(64);
            boolean hud = b.readBoolean();
            int c = Math.min(b.readVarInt(), 256);
            java.util.List<Member> ms = new java.util.ArrayList<>();
            for (int i = 0; i < c; i++) ms.add(new Member(b.readUUID(), b.readUtf(32), b.readBoolean(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readFloat()));
            return new PartyState(n, l, hud, ms);
        }
        static void handle(PartyState m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.PartyClient.state(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Every party, for the menu. force = the operator's force-join menu. */
    public record PartyList(boolean force, java.util.List<Entry> entries) {
        public record Entry(String name, String leader, String members, boolean mine, boolean requested) {}
        static void encode(PartyList m, FriendlyByteBuf b) {
            b.writeBoolean(m.force);
            b.writeVarInt(m.entries.size());
            for (Entry e : m.entries) { b.writeUtf(e.name, 64); b.writeUtf(e.leader, 32); b.writeUtf(e.members, 2048); b.writeBoolean(e.mine); b.writeBoolean(e.requested); }
        }
        static PartyList decode(FriendlyByteBuf b) {
            boolean f = b.readBoolean();
            int c = Math.min(b.readVarInt(), 512);
            java.util.List<Entry> es = new java.util.ArrayList<>();
            for (int i = 0; i < c; i++) es.add(new Entry(b.readUtf(64), b.readUtf(32), b.readUtf(2048), b.readBoolean(), b.readBoolean()));
            return new PartyList(f, es);
        }
        static void handle(PartyList m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.PartyClient.openMenu(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** A Deltarune text box above the hotbar. */
    public record PartyTextBox(String text) {
        static void encode(PartyTextBox m, FriendlyByteBuf b) { b.writeUtf(m.text, 256); }
        static PartyTextBox decode(FriendlyByteBuf b) { return new PartyTextBox(b.readUtf(256)); }
        static void handle(PartyTextBox m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.PartyClient.textBox(m.text()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** A click in the party menu. */
    public record PartyMenuAction(boolean force, String name) {
        static void encode(PartyMenuAction m, FriendlyByteBuf b) { b.writeBoolean(m.force); b.writeUtf(m.name, 64); }
        static PartyMenuAction decode(FriendlyByteBuf b) { return new PartyMenuAction(b.readBoolean(), b.readUtf(64)); }
        static void handle(PartyMenuAction m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.party.Parties.menuAction(p, m.force(), m.name());
            ctx.get().setPacketHandled(true);
        }
    }

    /** Which surface you're standing on in a Gravity Disrupter bubble (0 = floor), and your view on it. */
    public record GravityState(byte face, float yaw, float pitch) {
        static void encode(GravityState m, FriendlyByteBuf b) { b.writeByte(m.face); b.writeFloat(m.yaw); b.writeFloat(m.pitch); }
        static GravityState decode(FriendlyByteBuf b) { return new GravityState(b.readByte(), b.readFloat(), b.readFloat()); }
        static void handle(GravityState m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && Float.isFinite(m.yaw()) && Float.isFinite(m.pitch()))
                com.example.utilitypack.gravity.GravityServer.state(p, m.face(), m.yaw(), m.pitch());
            ctx.get().setPacketHandled(true);
        }
    }

    public record GravityOther(int entityId, byte face, float yaw, float pitch) {
        static void encode(GravityOther m, FriendlyByteBuf b) { b.writeVarInt(m.entityId); b.writeByte(m.face); b.writeFloat(m.yaw); b.writeFloat(m.pitch); }
        static GravityOther decode(FriendlyByteBuf b) { return new GravityOther(b.readVarInt(), b.readByte(), b.readFloat(), b.readFloat()); }
        static void handle(GravityOther m, Supplier<NetworkEvent.Context> ctx) {
            if (m.face() >= 0 && m.face() <= 5)
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.GravityClient.other(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Your web attached (or let go). hand 0 = right, 1 = left. */
    public record WebState(byte hand, boolean on, double x, double y, double z) {
        static void encode(WebState m, FriendlyByteBuf b) { b.writeByte(m.hand); b.writeBoolean(m.on); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z); }
        static WebState decode(FriendlyByteBuf b) { return new WebState(b.readByte(), b.readBoolean(), b.readDouble(), b.readDouble(), b.readDouble()); }
        static void handle(WebState m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && Double.isFinite(m.x()) && Double.isFinite(m.y()) && Double.isFinite(m.z()))
                com.example.utilitypack.module.Webs.state(p, m.hand(), m.on(), new net.minecraft.world.phys.Vec3(m.x(), m.y(), m.z()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Someone's web line, for drawing. */
    public record WebLine(int entityId, byte hand, boolean on, double x, double y, double z) {
        static void encode(WebLine m, FriendlyByteBuf b) { b.writeVarInt(m.entityId); b.writeByte(m.hand); b.writeBoolean(m.on); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z); }
        static WebLine decode(FriendlyByteBuf b) { return new WebLine(b.readVarInt(), b.readByte(), b.readBoolean(), b.readDouble(), b.readDouble(), b.readDouble()); }
        static void handle(WebLine m, Supplier<NetworkEvent.Context> ctx) {
            if (m.hand() >= 0 && m.hand() <= 1)
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.WebClient.packet(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Rocket Boots jet power (0 = off). */
    public record RocketThrust(float power) {
        static void encode(RocketThrust m, FriendlyByteBuf b) { b.writeFloat(m.power); }
        static RocketThrust decode(FriendlyByteBuf b) { return new RocketThrust(b.readFloat()); }
        static void handle(RocketThrust m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && Float.isFinite(m.power())) com.example.utilitypack.module.Jets.thrust(p, m.power());
            ctx.get().setPacketHandled(true);
        }
    }

    public record DoubleJump() {
        static void encode(DoubleJump m, FriendlyByteBuf b) {}
        static DoubleJump decode(FriendlyByteBuf b) { return new DoubleJump(); }
        static void handle(DoubleJump m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.module.Jets.doubleJump(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Left-click while holding a base-form Jarona. */
    public record JaronaCancel() {
        static void encode(JaronaCancel m, FriendlyByteBuf b) {}
        static JaronaCancel decode(FriendlyByteBuf b) { return new JaronaCancel(); }
        static void handle(JaronaCancel m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.module.JaKidding.cancel(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Right-click while riding Lancer's bike. */
    public record BikeHonk() {
        static void encode(BikeHonk m, FriendlyByteBuf b) {}
        static BikeHonk decode(FriendlyByteBuf b) { return new BikeHonk(); }
        static void handle(BikeHonk m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.getVehicle() instanceof com.example.utilitypack.entity.LancerBike bike) bike.honk();
            ctx.get().setPacketHandled(true);
        }
    }

    public record UsurperPower(byte ability) {
        static void encode(UsurperPower m, FriendlyByteBuf b) { b.writeByte(m.ability); }
        static UsurperPower decode(FriendlyByteBuf b) { return new UsurperPower(b.readByte()); }
        static void handle(UsurperPower m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.roaring.Roaring.power(p, m.ability());
            ctx.get().setPacketHandled(true);
        }
    }

    /** The sword ultimate key (Solstice / Eternal Night). */
    public record SwordKey() {
        static void encode(SwordKey m, FriendlyByteBuf b) {}
        static SwordKey decode(FriendlyByteBuf b) { return new SwordKey(); }
        static void handle(SwordKey m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.example.utilitypack.module.Swords.ultimate(p);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Sword screen effects: kind 0 = Daybreak flash. */
    public record SwordFx(byte kind, float strength) {
        static void encode(SwordFx m, FriendlyByteBuf b) { b.writeByte(m.kind); b.writeFloat(m.strength); }
        static SwordFx decode(FriendlyByteBuf b) { return new SwordFx(b.readByte(), b.readFloat()); }
        static void handle(SwordFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.SwordClient.fx(m.kind(), m.strength()));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Dawnwalker vs Nightfall duel: phase 1 collision, 2 fighting, 0 over. */
    public record DuelState(byte phase, double x, double y, double z) {
        static void encode(DuelState m, FriendlyByteBuf b) { b.writeByte(m.phase); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z); }
        static DuelState decode(FriendlyByteBuf b) { return new DuelState(b.readByte(), b.readDouble(), b.readDouble(), b.readDouble()); }
        static void handle(DuelState m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.SwordClient.duel(m.phase(), m.x(), m.y(), m.z()));
            ctx.get().setPacketHandled(true);
        }
    }

    public record ParryFx() {
        static void encode(ParryFx m, FriendlyByteBuf b) {}
        static ParryFx decode(FriendlyByteBuf b) { return new ParryFx(); }
        static void handle(ParryFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.ClientPackets.parry());
            ctx.get().setPacketHandled(true);
        }
    }
}

package com.example.bannerimages.net;

import com.example.bannerimages.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: open the crop editor on this preview image. */
public final class OpenEditorPacket {
    private static final int MAX_BYTES = 1_000_000;

    private final String sessionId;
    private final byte[] preview;
    private final int targetW;
    private final int targetH;
    private final String title;

    public OpenEditorPacket(String sessionId, byte[] preview, int targetW, int targetH, String title) {
        this.title = title;
        this.sessionId = sessionId;
        this.preview = preview;
        this.targetW = targetW;
        this.targetH = targetH;
    }

    public static void encode(OpenEditorPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.sessionId, 64);
        buf.writeByteArray(msg.preview);
        buf.writeVarInt(msg.targetW);
        buf.writeVarInt(msg.targetH);
        buf.writeUtf(msg.title, 64);
    }

    public static OpenEditorPacket decode(FriendlyByteBuf buf) {
        return new OpenEditorPacket(buf.readUtf(64), buf.readByteArray(MAX_BYTES), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64));
    }

    public static void handle(OpenEditorPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientHooks.openEditor(msg.sessionId, msg.preview, msg.targetW, msg.targetH, msg.title)));
        c.setPacketHandled(true);
    }
}

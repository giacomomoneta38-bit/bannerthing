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

    public OpenEditorPacket(String sessionId, byte[] preview) {
        this.sessionId = sessionId;
        this.preview = preview;
    }

    public static void encode(OpenEditorPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.sessionId, 64);
        buf.writeByteArray(msg.preview);
    }

    public static OpenEditorPacket decode(FriendlyByteBuf buf) {
        return new OpenEditorPacket(buf.readUtf(64), buf.readByteArray(MAX_BYTES));
    }

    public static void handle(OpenEditorPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientHooks.openEditor(msg.sessionId, msg.preview)));
        c.setPacketHandled(true);
    }
}

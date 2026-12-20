package com.example.bannerimages.net;

import com.example.bannerimages.client.ClientImageCache;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: the PNG bytes for an id (empty array = server doesn't have it). */
public final class ImageDataPacket {
    private static final int MAX_BYTES = 1_000_000;

    private final String id;
    private final byte[] data;

    public ImageDataPacket(String id, byte[] data) {
        this.id = id;
        this.data = data;
    }

    public static void encode(ImageDataPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.id, 64);
        buf.writeByteArray(msg.data);
    }

    public static ImageDataPacket decode(FriendlyByteBuf buf) {
        return new ImageDataPacket(buf.readUtf(64), buf.readByteArray(MAX_BYTES));
    }

    public static void handle(ImageDataPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientImageCache.receive(msg.id, msg.data)));
        c.setPacketHandled(true);
    }
}

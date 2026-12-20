package com.example.bannerimages.net;

import com.example.bannerimages.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: this painting entity shows this image. */
public final class PaintingImagePacket {
    private final int entityId;
    private final String imageId;

    public PaintingImagePacket(int entityId, String imageId) {
        this.entityId = entityId;
        this.imageId = imageId;
    }

    public static void encode(PaintingImagePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeUtf(msg.imageId, 64);
    }

    public static PaintingImagePacket decode(FriendlyByteBuf buf) {
        return new PaintingImagePacket(buf.readVarInt(), buf.readUtf(64));
    }

    public static void handle(PaintingImagePacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientHooks.setPaintingImage(msg.entityId, msg.imageId)));
        c.setPacketHandled(true);
    }
}

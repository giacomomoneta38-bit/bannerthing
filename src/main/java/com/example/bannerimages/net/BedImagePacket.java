package com.example.bannerimages.net;

import com.example.bannerimages.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: the bed half at pos shows this image ("" = none). */
public final class BedImagePacket {
    private final BlockPos pos;
    private final String imageId;

    public BedImagePacket(BlockPos pos, String imageId) {
        this.pos = pos;
        this.imageId = imageId;
    }

    public static void encode(BedImagePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeUtf(msg.imageId, 64);
    }

    public static BedImagePacket decode(FriendlyByteBuf buf) {
        return new BedImagePacket(buf.readBlockPos(), buf.readUtf(64));
    }

    public static void handle(BedImagePacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientHooks.setBedImage(msg.pos, msg.imageId)));
        c.setPacketHandled(true);
    }
}

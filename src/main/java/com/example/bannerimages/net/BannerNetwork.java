package com.example.bannerimages.net;

import com.example.bannerimages.BannerImages;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class BannerNetwork {
    private static final String PROTOCOL = "6";

    /** Marked optional on both sides so vanilla clients (who just see white banners) can still join. */
    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(BannerImages.MODID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .simpleChannel();

    private BannerNetwork() {}

    public static void init() {
        int id = 0;
        CHANNEL.registerMessage(id++, RequestImagePacket.class,
                RequestImagePacket::encode, RequestImagePacket::decode, RequestImagePacket::handle);
        CHANNEL.registerMessage(id++, OpenEditorPacket.class,
                OpenEditorPacket::encode, OpenEditorPacket::decode, OpenEditorPacket::handle);
        CHANNEL.registerMessage(id++, ApplyEditPacket.class,
                ApplyEditPacket::encode, ApplyEditPacket::decode, ApplyEditPacket::handle);
        CHANNEL.registerMessage(id++, PaintingImagePacket.class,
                PaintingImagePacket::encode, PaintingImagePacket::decode, PaintingImagePacket::handle);
        CHANNEL.registerMessage(id++, BedImagePacket.class,
                BedImagePacket::encode, BedImagePacket::decode, BedImagePacket::handle);
        CHANNEL.registerMessage(id++, ImageDataPacket.class,
                ImageDataPacket::encode, ImageDataPacket::decode, ImageDataPacket::handle);
    }
}

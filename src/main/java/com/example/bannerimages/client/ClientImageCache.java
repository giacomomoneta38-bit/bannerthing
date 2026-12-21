package com.example.bannerimages.client;

import com.example.bannerimages.BannerImages;
import com.example.bannerimages.net.BannerNetwork;
import com.example.bannerimages.net.RequestImagePacket;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Client-side texture cache. Only touched from the render/main thread. */
@OnlyIn(Dist.CLIENT)
public final class ClientImageCache {
    private static final Map<String, ResourceLocation> READY = new HashMap<>();
    private static final Set<String> PENDING = new HashSet<>();
    private static final Set<String> FAILED = new HashSet<>();

    private ClientImageCache() {}

    /**
     * Returns the texture for an id, or null while it is still being fetched
     * (the first call asks the server for it) or if it isn't available.
     */
    private static final java.util.Map<String, int[]> SIZES = new java.util.HashMap<>();

    /** {width, height} of a loaded image, or null. */
    public static int[] size(String id) {
        return SIZES.get(id);
    }

    public static ResourceLocation get(String id) {
        ResourceLocation ready = READY.get(id);
        if (ready != null) return ready;
        if (PENDING.contains(id) || FAILED.contains(id)) return null;

        ClientPacketListener conn = Minecraft.getInstance().getConnection();
        if (conn == null || !BannerNetwork.CHANNEL.isRemotePresent(conn.getConnection())) {
            FAILED.add(id); // vanilla server: nobody to ask
            return null;
        }
        PENDING.add(id);
        BannerNetwork.CHANNEL.sendToServer(new RequestImagePacket(id));
        return null;
    }

    public static void receive(String id, byte[] data) {
        PENDING.remove(id);
        if (data.length == 0) {
            FAILED.add(id);
            return;
        }
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(data));
            DynamicTexture texture = new DynamicTexture(image); // owns the NativeImage now
            texture.setFilter(true, false);                     // smooth scaling, a photo not pixel art
            ResourceLocation location = new ResourceLocation(BannerImages.MODID, "banner/" + id);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            READY.put(id, location);
            SIZES.put(id, new int[]{image.getWidth(), image.getHeight()});
        } catch (IOException | RuntimeException e) {
            BannerImages.LOGGER.warn("Could not load banner image {}", id, e);
            FAILED.add(id);
        }
    }

    /** Called when leaving a world/server so textures don't pile up and failures get retried. */
    public static void clear() {
        SIZES.clear();
        for (ResourceLocation location : READY.values()) {
            Minecraft.getInstance().getTextureManager().release(location);
        }
        READY.clear();
        PENDING.clear();
        FAILED.clear();
    }
}

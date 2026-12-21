package com.example.bannerimages.client;

import com.example.bannerimages.BannerData;
import com.example.bannerimages.BannerImages;
import com.example.bannerimages.net.ApplyEditPacket;
import com.example.bannerimages.net.BannerNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.io.IOException;

/** Entry points called by packets; kept in one client-only class so the server never loads GUI code. */
@OnlyIn(Dist.CLIENT)
public final class ClientHooks {
    private ClientHooks() {}

    public static void openEditor(String sessionId, byte[] preview, int targetW, int targetH, String title,
                                  boolean bed, boolean pillow, boolean lock) {
        try {
            Minecraft.getInstance().setScreen(new BannerEditorScreen(sessionId, preview, targetW, targetH, title, bed, pillow, lock));
        } catch (IOException | RuntimeException e) {
            BannerImages.LOGGER.error("Could not open image editor", e);
            BannerNetwork.CHANNEL.sendToServer(ApplyEditPacket.cancel(sessionId));
        }
    }

    /** Which image each bed half shows (beds don't sync their data on their own). */
    public static final java.util.Map<net.minecraft.core.BlockPos, String> BED_IMAGES = new java.util.HashMap<>();

    public static void setBedImage(net.minecraft.core.BlockPos pos, String imageId) {
        if (imageId.isEmpty()) BED_IMAGES.remove(pos);
        else BED_IMAGES.put(pos.immutable(), imageId);
    }

    /** Remember which image a painting shows (the renderer reads it back from the entity). */
    public static void setPaintingImage(int entityId, String imageId) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity entity = level.getEntity(entityId);
        if (entity instanceof Painting) {
            entity.getPersistentData().putString(BannerData.KEY, imageId);
        }
    }
}

package com.example.bannerimages.client;

import com.example.bannerimages.BannerImages;
import com.example.bannerimages.net.ApplyEditPacket;
import com.example.bannerimages.net.BannerNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.io.IOException;

/** Entry points called by packets; kept in one client-only class so the server never loads GUI code. */
@OnlyIn(Dist.CLIENT)
public final class ClientHooks {
    private ClientHooks() {}

    public static void openEditor(String sessionId, byte[] preview) {
        try {
            Minecraft.getInstance().setScreen(new BannerEditorScreen(sessionId, preview));
        } catch (IOException | RuntimeException e) {
            BannerImages.LOGGER.error("Could not open banner editor", e);
            BannerNetwork.CHANNEL.sendToServer(ApplyEditPacket.cancel(sessionId));
        }
    }
}

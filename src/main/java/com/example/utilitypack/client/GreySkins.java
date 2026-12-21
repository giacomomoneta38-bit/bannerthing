package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Greyscale copies of skins (Mimic Knights, the Green Hat), made once per skin on the render thread. */
public final class GreySkins {
    private static final Map<ResourceLocation, ResourceLocation> CACHE = new HashMap<>();
    private static int next;

    private GreySkins() {}

    public static ResourceLocation get(ResourceLocation skin) {
        ResourceLocation done = CACHE.get(skin);
        if (done != null) return done;
        try {
            RenderSystem.assertOnRenderThread();
            AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(skin);
            tex.bind();
            NativeImage img = new NativeImage(64, 64, false);
            img.downloadTexture(0, false);
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int c = img.getPixelRGBA(x, y); // ABGR
                    int a = (c >>> 24) & 0xFF, b = (c >>> 16) & 0xFF, g = (c >>> 8) & 0xFF, r = c & 0xFF;
                    int l = (int) (0.3 * r + 0.59 * g + 0.11 * b);
                    l = Math.min(255, Math.max(0, (int) ((l - 128) * 1.15 + 120)));
                    img.setPixelRGBA(x, y, (a << 24) | (l << 16) | (l << 8) | l);
                }
            }
            ResourceLocation rl = new ResourceLocation(UtilityPack.MODID, "grey_skin/" + (next++));
            Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
            CACHE.put(skin, rl);
            return rl;
        } catch (Exception ex) {
            UtilityPack.LOGGER.warn("Couldn't make a grey skin", ex);
            CACHE.put(skin, skin);
            return skin;
        }
    }

    public static void clear() {
        for (ResourceLocation rl : CACHE.values()) {
            if (rl.getNamespace().equals(UtilityPack.MODID)) Minecraft.getInstance().getTextureManager().release(rl);
        }
        CACHE.clear();
    }
}

package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Eternal Night / duel screen distortion: a slow warp, violet grade, colour split and heavy vignette. */
public final class NightFx {
    private static final ResourceLocation CHAIN = new ResourceLocation(UtilityPack.MODID, "shaders/post/nightfall.json");
    private static PostChain chain;
    private static List<PostPass> passes = List.of();
    private static boolean broken;
    private static int width = -1, height = -1;
    private static float time;

    private NightFx() {}

    public static void tick() {
        time += 0.05f;
    }

    public static void render(float partial) {
        float v = SwordClient.distortion(partial);
        if (v <= 0.001f || broken) return;
        Minecraft mc = Minecraft.getInstance();
        if (chain == null && !load(mc)) return;
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
        if (w != width || h != height) {
            chain.resize(w, h);
            width = w;
            height = h;
        }
        for (PostPass pass : passes) {
            EffectInstance fx = pass.getEffect();
            fx.safeGetUniform("Intensity").set(v);
            fx.safeGetUniform("Phase").set(time + partial * 0.05f);
        }
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        chain.process(partial);
        mc.getMainRenderTarget().bindWrite(true);
    }

    @SuppressWarnings("unchecked")
    private static boolean load(Minecraft mc) {
        try {
            chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), CHAIN);
            width = height = -1;
            passes = new ArrayList<>();
            for (Field f : PostChain.class.getDeclaredFields()) {
                if (!List.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                List<?> list = (List<?>) f.get(chain);
                if (!list.isEmpty() && list.get(0) instanceof PostPass) {
                    passes = (List<PostPass>) list;
                    break;
                }
            }
            return true;
        } catch (Exception e) {
            UtilityPack.LOGGER.warn("Nightfall screen effect could not load; carrying on without it", e);
            broken = true;
            chain = null;
            return false;
        }
    }

    public static void reset() {
        if (chain != null) chain.close();
        chain = null;
        passes = List.of();
        broken = false;
    }
}

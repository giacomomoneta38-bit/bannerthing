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

/**
 * The Sandevistan screen look for the user: green grade, RGB split, motion smear and vignette
 * (shaders/post/sandevistan.json), plus a quick zoom kick when it switches on.
 */
public final class ScreenFx {
    private static final ResourceLocation CHAIN = new ResourceLocation(UtilityPack.MODID, "shaders/post/sandevistan.json");

    private static PostChain chain;
    private static List<PostPass> passes = List.of();
    private static boolean broken;
    private static int width = -1, height = -1;

    private static float intensity, prevIntensity;
    private static boolean wasActive;
    private static int kick, prevKick;
    private static final int KICK_TICKS = 10;

    private ScreenFx() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        boolean active = mc.player != null && ClientTimeSlow.isOwner(mc.player);
        if (active && !wasActive) kick = KICK_TICKS;
        wasActive = active;
        prevKick = kick;
        if (kick > 0) kick--;
        prevIntensity = intensity;
        intensity = active ? Math.min(1f, intensity + 0.2f) : Math.max(0f, intensity - 0.12f);
    }

    /** FOV multiplier: a short zoom-in that eases back out. */
    public static float fovFactor(float partial) {
        float k = (prevKick + (kick - prevKick) * partial) / KICK_TICKS;
        return 1f - 0.14f * k * k;
    }

    /** Called before the HUD is drawn, so the HUD itself stays clean. */
    public static void render(float partial) {
        float v = prevIntensity + (intensity - prevIntensity) * partial;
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
            // PostChain keeps its passes private; find the list by type so this works with any mappings.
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
            UtilityPack.LOGGER.warn("Sandevistan screen effect could not load; carrying on without it", e);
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
        intensity = prevIntensity = 0;
        kick = prevKick = 0;
        wasActive = false;
    }
}

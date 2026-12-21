package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What Snowgrave looks like for everyone near it: the screen fills with big falling snow over a cold
 * blue wash, and a pillar of snowflakes climbs out of the victim.
 */
public final class SnowgraveClient {
    private static final ResourceLocation FLAKE = new ResourceLocation(UtilityPack.MODID, "textures/misc/snowflake.png");
    private static final int FADE = 30;

    private static final class Storm {
        int age, fadeOut = -1;
        Vec3 last;
    }

    private static final Map<Integer, Storm> STORMS = new HashMap<>();
    private static float screen, prevScreen;

    private SnowgraveClient() {}

    public static void packet(Net.SnowgraveFx m) {
        if (m.phase() == Net.SnowgraveFx.START) STORMS.put(m.entityId(), new Storm());
        else {
            Storm s = STORMS.get(m.entityId());
            if (s != null && s.fadeOut < 0) s.fadeOut = FADE;
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        prevScreen = screen;
        if (mc.level == null || mc.player == null) {
            STORMS.clear();
            screen = prevScreen = 0;
            return;
        }
        float want = 0;
        Iterator<Map.Entry<Integer, Storm>> it = STORMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Storm> e = it.next();
            Storm s = e.getValue();
            s.age++;
            if (s.fadeOut >= 0 && --s.fadeOut <= 0 || s.age > 400) {
                it.remove();
                continue;
            }
            Entity v = mc.level.getEntity(e.getKey());
            if (v != null) s.last = v.position();
            if (s.last == null) continue;
            double d = mc.player.position().distanceTo(s.last);
            float k = (float) Mth.clamp(1 - (d - 16) / 32, 0, 1);              // full within 16 blocks, gone past 48
            if (e.getKey() == mc.player.getId()) k = 1;
            k *= Math.min(1f, s.age / 25f);
            if (s.fadeOut >= 0) k *= s.fadeOut / (float) FADE;
            want = Math.max(want, k);
        }
        screen += Mth.clamp(want - screen, -0.08f, 0.08f);
    }

    public static void reset() {
        STORMS.clear();
        screen = prevScreen = 0;
    }

    // ------------------------------------------------------------------ the screen

    public static void renderHud(GuiGraphics g, int w, int h, float partial) {
        float k = Mth.lerp(partial, prevScreen, screen);
        if (k < 0.01f) return;
        Minecraft mc = Minecraft.getInstance();
        float time = (mc.level == null ? 0 : mc.level.getGameTime()) + partial;
        // a cold wash, grey up top fading to deep blue at the bottom
        int top = (int) (k * 110) << 24 | 0x8A93AE, bottom = (int) (k * 170) << 24 | 0x14147A;
        g.fillGradient(0, 0, w, h, top, bottom);
        // big round flakes drifting down
        int a = (int) (k * 235);
        for (int i = 0; i < 110; i++) {
            float seed = i * 12.9898f;
            float fx = frac(Mth.sin(seed) * 43758.55f);
            float sp = 0.6f + frac(Mth.sin(seed * 1.7f) * 2131.3f) * 1.6f;
            int size = 2 + (int) (frac(Mth.sin(seed * 3.1f) * 913.7f) * 4);    // 2..5 (in pixels of 2)
            float y = (frac(Mth.sin(seed * 2.3f) * 777.7f) * (h + 40) + time * sp * 1.6f) % (h + 40) - 20;
            float x = fx * w + Mth.sin(time * 0.04f + i) * 6;
            int col = (size <= 2 ? a * 2 / 3 : a) << 24 | (size <= 2 ? 0xB8BCD8 : 0xFFFFFF);
            dot(g, (int) x, (int) y, size * 2, col);
        }
    }

    /** A chunky pixel-art circle. */
    private static void dot(GuiGraphics g, int cx, int cy, int r, int col) {
        for (int dy = -r; dy < r; dy += 2) {
            int half = (int) Math.sqrt(r * r - (dy + 1) * (dy + 1));
            half = half / 2 * 2;
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 2, col);
        }
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    // ------------------------------------------------------------------ the pillar

    public static void renderWorld(PoseStack ps, Camera cam, float partial) {
        if (STORMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cp = cam.getPosition();
        Vector3f left = cam.getLeftVector(), up = cam.getUpVector();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(FLAKE));
        Matrix4f m = ps.last().pose();
        boolean any = false;
        for (Map.Entry<Integer, Storm> e : STORMS.entrySet()) {
            Storm s = e.getValue();
            Entity v = mc.level.getEntity(e.getKey());
            Vec3 base = v != null ? v.getPosition(partial) : s.last;
            if (base == null) continue;
            float width = v != null ? v.getBbWidth() : 0.6f;
            float t = s.age + partial;
            float grow = Math.min(1f, t / 30f);
            float alpha = s.fadeOut >= 0 ? (s.fadeOut - partial) / FADE : 1f;
            Vec3 b = base.subtract(cp);
            int n = 70;
            for (int i = 0; i < n; i++) {
                float seed = i * 7.31f;
                float ang = seed * 2.39996f + t * (0.04f + (i % 5) * 0.01f);
                float rad = (0.35f + width * 0.7f + frac(Mth.sin(seed) * 437.5f) * 1.1f) * (0.6f + 0.4f * grow);
                float height = 18f * grow;
                float y = (frac(Mth.sin(seed * 1.3f) * 91.7f) * height + t * 0.18f) % Math.max(0.1f, height);
                float size = 0.35f + frac(Mth.sin(seed * 2.7f) * 53.1f) * 0.75f;
                float fadeTop = 1f - y / Math.max(0.1f, height);
                float br = alpha * (0.45f + 0.55f * fadeTop);
                float x = (float) b.x + Mth.cos(ang) * rad, z = (float) b.z + Mth.sin(ang) * rad, yy = (float) b.y + y;
                quad(vc, m, x, yy, z, left, up, size, br, t * 0.03f + i);
            }
            any = true;
        }
        if (any) buffers.endBatch(RenderType.eyes(FLAKE));
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x, float y, float z, Vector3f left, Vector3f up, float s, float br, float spin) {
        float c = Mth.cos(spin) * s, sn = Mth.sin(spin) * s;
        // rotate the billboard's corners in the camera plane so each flake turns slowly
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            float u = corners[i][0], v = corners[i][1];
            float ru = u * c - v * sn, rv = u * sn + v * c;
            vc.vertex(m, x - left.x() * ru + up.x() * rv, y - left.y() * ru + up.y() * rv, z - left.z() * ru + up.z() * rv)
                    .color(br, br, br, br).uv(uv[i][0], uv[i][1]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        }
    }
}

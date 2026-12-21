package com.example.utilitypack.client;

import com.example.utilitypack.module.Scarf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Draws the Scarf Whip: a red ribbon that unrolls from the neck knot toward where you look, then snaps back. */
public final class ScarfClient {
    public static final float R = 0.84f, G = 0.15f, B = 0.29f;      // scarf red
    public static final float R2 = 1.0f, G2 = 0.84f, B2 = 0.88f;    // pale stripe at the ends

    private static final Map<Integer, Long> WHIPS = new HashMap<>();

    private ScarfClient() {}

    public static void whip(int entityId) {
        WHIPS.put(entityId, ClientTimeSlow.counter());
    }

    public static void clear() {
        WHIPS.clear();
    }

    public static void render(PoseStack ps, Camera cam, float partial) {
        if (WHIPS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = ClientTimeSlow.counter();
        WHIPS.values().removeIf(start -> now - start > Scarf.OUT + Scarf.BACK + 1);
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(Afterimages.white());
        VertexConsumer vc = buffers.getBuffer(type);

        for (Map.Entry<Integer, Long> en : WHIPS.entrySet()) {
            Entity e = mc.level.getEntity(en.getKey());
            if (!(e instanceof Player p)) continue;
            float age = now - en.getValue() + partial;
            double reach = Scarf.reach(age);
            if (reach <= 0.01) continue;
            Vec3 base = new Vec3(Mth.lerp(partial, p.xo, p.getX()), Mth.lerp(partial, p.yo, p.getY()) + p.getBbHeight() * 0.78,
                    Mth.lerp(partial, p.zo, p.getZ()));
            Vec3 dir = p.getViewVector(partial);
            double len = Scarf.RANGE * reach;
            Vec3 side0 = dir.cross(new Vec3(0, 1, 0));
            if (side0.lengthSqr() < 1e-4) side0 = new Vec3(1, 0, 0);
            side0 = side0.normalize();

            int n = 18;
            Vec3 prev = null;
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n;
                // a travelling wave, strongest mid-ribbon, so it reads as cloth
                double wave = Math.sin(t * Math.PI * 2.5 - age * 1.1) * 0.22 * Math.sin(t * Math.PI);
                Vec3 pt = base.add(dir.scale(len * t)).add(side0.scale(wave)).add(0, -0.15 * t * t, 0);
                if (prev != null) {
                    boolean stripe = t > 0.86;
                    quad(ps, vc, cp, prev, pt, 0.2 - 0.06 * t, stripe ? R2 : R, stripe ? G2 : G, stripe ? B2 : B);
                }
                prev = pt;
            }
        }
        buffers.endBatch(type);
    }

    /** A ribbon segment from a to b, turned to face the camera. */
    private static void quad(PoseStack ps, VertexConsumer vc, Vec3 cp, Vec3 a, Vec3 b, double width, float r, float g, float bl) {
        Vec3 along = b.subtract(a);
        Vec3 toCam = cp.subtract(a.add(b).scale(0.5));
        Vec3 side = along.cross(toCam);
        if (side.lengthSqr() < 1e-8) return;
        side = side.normalize().scale(width / 2);
        Matrix4f m = ps.last().pose();
        Matrix3f nm = ps.last().normal();
        Vec3[] v = {a.add(side), a.subtract(side), b.subtract(side), b.add(side)};
        for (Vec3 q : v) {
            vc.vertex(m, (float) (q.x - cp.x), (float) (q.y - cp.y), (float) (q.z - cp.z))
                    .color(r, g, bl, 1f).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(0xF000F0).normal(nm, 0, 1, 0).endVertex();
        }
    }
}

package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.roaring.RoaringShared;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * The Usurper: red eyes from the reveal on, the full dark armour from stage 3 (bigger, crowned and
 * brighter in the final form). Also draws the two reward cosmetics: the Lightbearer's Halo and the
 * Usurper's Horns.
 */
public class UsurperLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int GLOW = LightTexture.FULL_BRIGHT;
    private static final float[] PLATE = {0.08f, 0.05f, 0.1f}, EDGE = {0.2f, 0.1f, 0.22f}, CRACK = {0.95f, 0.15f, 0.25f},
            VIOLET = {0.6f, 0.2f, 0.95f}, GOLD = {1f, 0.85f, 0.4f};

    public UsurperLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static void box(PoseStack ps, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1, float[] c) {
        ScarfLayer.box(ps, vc, light, x0, y0, z0, x1, y1, z1, c[0], c[1], c[2]);
    }

    private static void part(PoseStack ps, ModelPart p, Runnable r) {
        ps.pushPose();
        p.translateAndRotate(ps);
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
        r.run();
        ps.popPose();
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbAmount, float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        var head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (head.is(ModItems.LIGHTBEARER_HALO.get())) part(ps, m.head, () -> halo(ps, vc, age));
        if (head.is(ModItems.USURPER_HORNS.get())) part(ps, m.head, () -> horns(ps, vc, light, 1f, false));
        if (!RoaringShared.isRevealedUsurper(p) && !(RoaringShared.corrupted() && p.getUUID().equals(RoaringShared.usurper))) return;
        boolean full = RoaringShared.transformed() || RoaringClient.finalForm();
        boolean fin = RoaringClient.finalForm();
        float pulse = 0.7f + 0.3f * (float) Math.sin(age * 0.2f);
        float[] eye = {CRACK[0] * pulse, CRACK[1] * pulse, CRACK[2] * pulse};
        part(ps, m.head, () -> {
            box(ps, vc, GLOW, -3.2f, -4.6f, -4.3f, -1.2f, -3.6f, -4.05f, eye);
            box(ps, vc, GLOW, 1.2f, -4.6f, -4.3f, 3.2f, -3.6f, -4.05f, eye);
            if (full) {
                box(ps, vc, light, -4.6f, -8.6f, -4.6f, 4.6f, -6.8f, 4.6f, PLATE);
                box(ps, vc, light, -4.7f, -6.8f, -4.7f, 4.7f, -5.0f, -4.2f, PLATE);
                horns(ps, vc, light, fin ? 1.5f : 1.1f, fin);
            }
        });
        if (!full) return;
        part(ps, m.body, () -> {
            box(ps, vc, light, -4.5f, -0.3f, -2.6f, 4.5f, 12.2f, 2.6f, PLATE);
            box(ps, vc, GLOW, -1.2f, 3.0f, -2.75f, 1.2f, 5.6f, -2.55f, fin ? GOLD : CRACK);
            for (int i = 0; i < 4; i++) box(ps, vc, GLOW, -3.6f + i * 2.1f, 6.5f + (i % 2) * 1.6f, -2.72f, -3.2f + i * 2.1f, 9.5f + (i % 2), -2.6f, CRACK);
            box(ps, vc, light, -4.7f, 10.5f, -2.8f, 4.7f, 12.4f, 2.8f, EDGE);
            // a tattered cape
            float sway = (float) Math.sin(age * 0.08f) * 5f;
            for (int k = -3; k <= 3; k++) {
                ps.pushPose();
                ps.translate(k * 1.2f, 0.2f, 2.7f);
                ps.mulPose(Axis.XP.rotationDegrees(6 + sway + Math.abs(k)));
                float len = 18 - Math.abs(k) * 1.4f;
                box(ps, vc, light, -0.6f, 0, -0.1f, 0.6f, len, 0.1f, k % 2 == 0 ? PLATE : EDGE);
                box(ps, vc, GLOW, -0.45f, len, -0.08f, 0.45f, len + 0.5f, 0.08f, CRACK);
                ps.popPose();
            }
        });
        for (int side = -1; side <= 1; side += 2) {
            final int sd = side;
            part(ps, side < 0 ? m.rightArm : m.leftArm, () -> {
                float cx = sd * 1.0f;
                box(ps, vc, light, cx - 3.4f, -3.4f, -3.1f, cx + 3.4f, -1.2f, 3.1f, PLATE);
                for (int i = 0; i < 3; i++) {
                    ps.pushPose();
                    ps.translate(cx + sd * 1.4f, -3.2f, -1.6f + i * 1.6f);
                    ps.mulPose(Axis.ZP.rotationDegrees(sd * (20 + i * 15)));
                    box(ps, vc, light, -0.45f, fin ? -5.5f : -4f, -0.45f, 0.45f, 0, 0.45f, EDGE);
                    box(ps, vc, GLOW, -0.22f, fin ? -6.3f : -4.8f, -0.22f, 0.22f, fin ? -5.5f : -4f, 0.22f, CRACK);
                    ps.popPose();
                }
                box(ps, vc, light, -2.3f + (sd > 0 ? 1 : -1) * 1, 5.5f, -2.3f, 2.3f + (sd > 0 ? 1 : -1) * 1, 10.3f, 2.3f, PLATE);
                box(ps, vc, GLOW, -2.4f + (sd > 0 ? 1 : -1) * 1, 7.6f, -2.45f, 2.4f + (sd > 0 ? 1 : -1) * 1, 8.0f, -2.3f, CRACK);
            });
            part(ps, side < 0 ? m.rightLeg : m.leftLeg, () -> {
                box(ps, vc, light, -2.3f, 0.5f, -2.3f, 2.3f, 12.2f, 2.3f, PLATE);
                box(ps, vc, GLOW, -0.4f, 4.6f, -2.45f, 0.4f, 7.0f, -2.3f, CRACK);
            });
        }
    }

    private static void horns(PoseStack ps, VertexConsumer vc, int light, float scale, boolean crown) {
        for (int side = -1; side <= 1; side += 2) {
            ps.pushPose();
            ps.translate(side * 3.6f, -7.5f, -0.5f);
            float[][] seg = {{1.6f, 2.8f, 30}, {1.3f, 2.6f, 22}, {1.0f, 2.4f, 12}, {0.7f, 2.2f, -5}};
            for (float[] g : seg) {
                float w = g[0] / 2 * scale;
                ps.mulPose(Axis.ZP.rotationDegrees(side * g[2]));
                box(ps, vc, light, -w, -g[1] * scale, -w, w, 0, w, PLATE);
                ps.translate(0, -g[1] * scale + 0.2f, 0);
            }
            box(ps, vc, GLOW, -0.3f, -1.0f, -0.3f, 0.3f, 0, 0.3f, crown ? GOLD : CRACK);
            ps.popPose();
        }
        if (crown) {
            for (int i = -2; i <= 2; i++) box(ps, vc, GLOW, i * 1.6f - 0.3f, -11.5f + Math.abs(i) * 0.8f, -4.4f, i * 1.6f + 0.3f, -8.6f, -3.8f, CRACK);
        }
    }

    private static void halo(PoseStack ps, VertexConsumer vc, float age) {
        ps.pushPose();
        ps.translate(0, -11.5f + (float) Math.sin(age * 0.08f) * 0.3f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(age * 2f));
        int n = 18;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            float x = (float) Math.cos(a) * 4.6f, z = (float) Math.sin(a) * 4.6f;
            box(ps, vc, GLOW, x - 0.6f, -0.35f, z - 0.6f, x + 0.6f, 0.35f, z + 0.6f, i % 3 == 0 ? new float[]{1f, 1f, 0.9f} : GOLD);
        }
        ps.popPose();
    }
}

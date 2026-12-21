package com.example.utilitypack.client;

import com.example.utilitypack.module.Scarf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Ralsei's scarf, worn: a wrap around the neck with a knot, and two tails that stream out behind
 * you when you move and sway when you stand. Shown while the scarf is worn in the head slot.
 */
public class ScarfLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public ScarfLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
        if (!Scarf.holding(p) || p.isInvisible()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        float r = ScarfClient.R, g = ScarfClient.G, b = ScarfClient.B;
        float dr = r * 0.7f, dg = g * 0.7f, db = b * 0.7f;

        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);

        // the wrap and the knot
        box(ps, vc, light, -4.6f, -0.7f, -2.7f, 4.6f, 1.9f, 2.7f, r, g, b);
        box(ps, vc, light, -4.7f, 0.8f, -2.8f, 4.7f, 1.2f, 2.8f, dr, dg, db);
        box(ps, vc, light, 1.2f, 0.2f, -3.6f, 3.4f, 2.6f, -2.6f, dr, dg, db);

        // tails: blown back by speed, plus a gentle sway
        double vx = p.getX() - p.xo, vz = p.getZ() - p.zo;
        float speed = (float) Math.sqrt(vx * vx + vz * vz);
        float blow = Mth.clamp(speed * 5f, 0f, 1f);
        if (p.isFallFlying()) blow = 1f;
        float sway = Mth.sin(age * 0.18f) * 5f;
        tail(ps, vc, light, -1.8f, 12f + blow * 58f + sway, 9.5f, r, g, b);
        tail(ps, vc, light, 0.6f, 8f + blow * 64f - sway * 0.7f, 8f, r, g, b);
        ps.popPose();
    }

    private static void tail(PoseStack ps, VertexConsumer vc, int light, float x, float angle, float length, float r, float g, float b) {
        ps.pushPose();
        ps.translate(x, 1.0f, 2.7f);
        ps.mulPose(Axis.XP.rotationDegrees(angle));
        box(ps, vc, light, 0f, 0f, 0f, 2.2f, length, 0.6f, r, g, b);
        box(ps, vc, light, -0.05f, length - 1.4f, -0.05f, 2.25f, length - 0.6f, 0.65f, ScarfClient.R2, ScarfClient.G2, ScarfClient.B2);
        ps.popPose();
    }

    /** A plain coloured box (pixel units), all six faces. */
    static void box(PoseStack ps, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1,
                    float r, float g, float b) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float[][] faces = {
                {x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1},
                {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1},
                {x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0},
                {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0},
                {x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0},
                {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0},
        };
        for (float[] f : faces) {
            for (int i = 0; i < 4; i++) {
                vc.vertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).color(r, g, b, 1f).uv(0.5f, 0.5f)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, f[12], f[13], f[14]).endVertex();
            }
        }
    }
}

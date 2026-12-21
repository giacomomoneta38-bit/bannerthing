package com.example.utilitypack.client;

import com.example.utilitypack.item.sword.CrownItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

/** Solar Crown (gold band, sun rays, amber gem) and Void Crown (black band, violet horns and gem). */
public class CrownLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public CrownLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
        if (p.isInvisible() || !(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof CrownItem crown)) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
        if (crown.solar()) solar(ps, vc, light, age);
        else voidCrown(ps, vc, light, age);
        ps.popPose();
    }

    private static void band(PoseStack ps, VertexConsumer vc, int light, float r, float g, float b) {
        float y0 = -9.2f, y1 = -7.6f, o = 4.6f, t = 0.6f;
        ScarfLayer.box(ps, vc, light, -o, y0, -o, o, y1, -o + t, r, g, b);
        ScarfLayer.box(ps, vc, light, -o, y0, o - t, o, y1, o, r, g, b);
        ScarfLayer.box(ps, vc, light, -o, y0, -o, -o + t, y1, o, r, g, b);
        ScarfLayer.box(ps, vc, light, o - t, y0, -o, o, y1, o, r, g, b);
    }

    private static void solar(PoseStack ps, VertexConsumer vc, int light, float age) {
        band(ps, vc, light, 0.95f, 0.72f, 0.2f);
        int glow = LightTexture.FULL_BRIGHT;
        // sun rays: tall in front, shorter toward the back
        float[][] rays = {{0, -4.6f, 3.2f}, {-2.3f, -4.6f, 2.4f}, {2.3f, -4.6f, 2.4f}, {-4.6f, -2.3f, 1.8f}, {4.6f, -2.3f, 1.8f},
                {-4.6f, 0.8f, 1.6f}, {4.6f, 0.8f, 1.6f}, {-4.6f, 3.6f, 1.4f}, {4.6f, 3.6f, 1.4f}, {-2.3f, 4.6f, 1.4f}, {2.3f, 4.6f, 1.4f}, {0, 4.6f, 1.6f}};
        for (float[] r : rays) {
            ps.pushPose();
            ps.translate(r[0], -9.2f, r[1]);
            ps.mulPose(Axis.YP.rotationDegrees(45));
            float w = 0.45f;
            ScarfLayer.box(ps, vc, light, -w, -r[2], -w, w, 0, w, 1f, 0.82f, 0.3f);
            ScarfLayer.box(ps, vc, glow, -w * 0.5f, -r[2] - 0.6f, -w * 0.5f, w * 0.5f, -r[2], w * 0.5f, 1f, 0.97f, 0.75f);
            ps.popPose();
        }
        // amber gem on the front, gently pulsing
        float pulse = 0.85f + 0.15f * (float) Math.sin(age * 0.15f);
        ScarfLayer.box(ps, vc, glow, -0.8f, -9.0f, -5.0f, 0.8f, -7.6f, -4.5f, 1f * pulse, 0.55f * pulse, 0.1f);
    }

    private static void voidCrown(PoseStack ps, VertexConsumer vc, int light, float age) {
        band(ps, vc, light, 0.1f, 0.07f, 0.13f);
        int glow = LightTexture.FULL_BRIGHT;
        // curved horns built from tilted segments, like Nightfall's guard
        for (int side = -1; side <= 1; side += 2) {
            for (float[] h : new float[][]{{3.2f, -3.4f, 1f}, {1.4f, -4.6f, 0.75f}, {4.6f, 0.6f, 0.6f}}) {
                ps.pushPose();
                ps.translate(side * h[0], -9.2f, h[1]);
                float s = h[2];
                float[][] seg = {{0, 0, 0, 1.2f, 2.2f, 10}, {0, -2.0f, 0, 1.0f, 2.0f, 28}, {0, -3.8f, 0, 0.8f, 1.8f, 50}, {0, -5.2f, 0, 0.55f, 1.4f, 72}};
                for (float[] g : seg) {
                    ps.pushPose();
                    ps.translate(side * g[3] * 0.4f * (g[5] / 30f), g[1] * s, 0);
                    ps.mulPose(Axis.ZP.rotationDegrees(-side * g[5] * 0.6f));
                    float w = g[3] / 2 * s;
                    ScarfLayer.box(ps, vc, light, -w, -g[4] * s, -w, w, 0, w, 0.16f, 0.12f, 0.2f);
                    ps.popPose();
                }
                ps.popPose();
            }
        }
        // violet gem and thin glowing trim
        float pulse = 0.8f + 0.2f * (float) Math.sin(age * 0.12f);
        ScarfLayer.box(ps, vc, glow, -0.9f, -9.1f, -5.0f, 0.9f, -7.5f, -4.5f, 0.75f * pulse, 0.3f * pulse, 1f * pulse);
        ScarfLayer.box(ps, vc, glow, -4.7f, -7.7f, -4.75f, 4.7f, -7.45f, -4.55f, 0.5f, 0.2f, 0.75f);
    }
}

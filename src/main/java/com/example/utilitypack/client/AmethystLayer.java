package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

/** Amethyst crystals: a cluster on each shoulder (chestplate) and a crystal crown (helmet). */
public class AmethystLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final float[][] COLORS = {{0.96f, 0.78f, 0.98f}, {0.75f, 0.45f, 0.95f}, {0.55f, 0.3f, 0.85f}, {1f, 0.92f, 1f}};

    public AmethystLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        if (p.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.AMETHYST_CHESTPLATE.get())) {
            ps.pushPose();
            getParentModel().rightArm.translateAndRotate(ps);
            ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            cluster(ps, vc, light, -1.5f, -2.6f, 0f, false);
            ps.popPose();
            ps.pushPose();
            getParentModel().leftArm.translateAndRotate(ps);
            ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            cluster(ps, vc, light, 1.5f, -2.6f, 0f, true);
            ps.popPose();
        }
        if (p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.AMETHYST_HELMET.get())) {
            ps.pushPose();
            getParentModel().head.translateAndRotate(ps);
            ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            crown(ps, vc, light);
            ps.popPose();
        }
    }

    /** A few crystals fanning up and out from the top of the shoulder. */
    private static void cluster(PoseStack ps, VertexConsumer vc, int light, float x, float y, float z, boolean left) {
        float s = left ? 1 : -1;
        float[][] crystals = {{0, 0, 0, 1.6f, 5.0f, 0}, {s * 1.4f, 0.3f, 1.0f, 1.2f, 3.6f, 25}, {-s * 0.8f, 0.3f, -1.1f, 1.1f, 3.2f, -20},
                {s * 1.0f, 0.2f, -1.2f, 0.9f, 2.6f, 35}};
        for (int i = 0; i < crystals.length; i++) {
            float[] c = crystals[i];
            ps.pushPose();
            ps.translate(x + c[0], y + c[1], z + c[2]);
            ps.mulPose(Axis.ZP.rotationDegrees(s * (12 + c[5])));
            ps.mulPose(Axis.XP.rotationDegrees(c[5] * 0.4f));
            ps.mulPose(Axis.YP.rotationDegrees(45));
            float w = c[3] / 2, h = c[4];
            float[] col = COLORS[i % COLORS.length];
            ScarfLayer.box(ps, vc, light, -w, -h, -w, w, 0, w, col[0], col[1], col[2]);
            ScarfLayer.box(ps, vc, light, -w * 0.5f, -h - 0.8f, -w * 0.5f, w * 0.5f, -h, w * 0.5f, 1f, 0.95f, 1f);
            ps.popPose();
        }
    }

    /** The crown of crystals on the helmet, like the reference. */
    private static void crown(PoseStack ps, VertexConsumer vc, int light) {
        float[][] crystals = {{0, -0.5f, 0, 2.4f, 7.5f, 0, 0}, {-2.4f, 0, 0.3f, 1.8f, 5.5f, -24, 0}, {2.4f, 0, 0.3f, 1.8f, 5.5f, 24, 0},
                {-1.2f, 0, -1.6f, 1.4f, 4.2f, -12, -18}, {1.3f, 0, -1.7f, 1.4f, 4.0f, 14, -18}, {0, 0, 2.0f, 1.6f, 4.6f, 0, 20},
                {-3.3f, 0.2f, -0.8f, 1.1f, 3.4f, -38, -10}, {3.3f, 0.2f, -0.8f, 1.1f, 3.4f, 38, -10}};
        for (int i = 0; i < crystals.length; i++) {
            float[] c = crystals[i];
            ps.pushPose();
            ps.translate(c[0], -8.4f + c[1], c[2]);
            ps.mulPose(Axis.ZP.rotationDegrees(c[5]));
            ps.mulPose(Axis.XP.rotationDegrees(c[6]));
            ps.mulPose(Axis.YP.rotationDegrees(45));
            float w = c[3] / 2, h = c[4];
            float[] col = COLORS[i % COLORS.length];
            ScarfLayer.box(ps, vc, light, -w, -h, -w, w, 0, w, col[0], col[1], col[2]);
            ScarfLayer.box(ps, vc, light, -w * 0.5f, -h - 1f, -w * 0.5f, w * 0.5f, -h, w * 0.5f, 1f, 0.95f, 1f);
            ps.popPose();
        }
        // front gem
        ps.pushPose();
        ps.translate(0, -7.0f, -4.3f);
        ps.mulPose(Axis.ZP.rotationDegrees(45));
        ScarfLayer.box(ps, vc, light, -1.2f, -1.2f, -0.4f, 1.2f, 1.2f, 0.3f, 0.95f, 0.65f, 0.9f);
        ScarfLayer.box(ps, vc, light, -0.6f, -0.6f, -0.6f, 0.6f, 0.6f, 0f, 0.5f, 0.3f, 0.85f);
        ps.popPose();
    }
}

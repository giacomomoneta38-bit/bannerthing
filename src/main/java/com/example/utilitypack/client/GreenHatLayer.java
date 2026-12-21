package com.example.utilitypack.client;

import com.example.utilitypack.item.delta.GreenHatItem;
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

/** The Green Hat: a wide soft brim with two little bumps, and a tall cone that droops slightly back. */
public class GreenHatLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public GreenHatLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbAmount, float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible() || !(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof GreenHatItem)) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
        float r = 0.36f, g = 0.78f, b = 0.58f;
        // brim: two crossed slabs make a rounded disc
        for (int k = 0; k < 2; k++) {
            ps.pushPose();
            ps.translate(0, -8.4f, 0);
            ps.mulPose(Axis.YP.rotationDegrees(k * 45));
            ScarfLayer.box(ps, vc, light, -7.5f, -0.6f, -7.5f, 7.5f, 0.4f, 7.5f, r * 0.92f, g * 0.92f, b * 0.92f);
            ps.popPose();
        }
        // the two bumps on the brim
        ScarfLayer.box(ps, vc, light, -7.0f, -9.8f, -1.2f, -5.2f, -8.6f, 0.8f, r, g, b);
        ScarfLayer.box(ps, vc, light, 3.6f, -9.6f, -6.4f, 5.2f, -8.6f, -4.8f, r, g, b);
        // the cone, leaning a touch back
        ps.pushPose();
        ps.translate(0, -8.8f, 0.4f);
        ps.mulPose(Axis.XP.rotationDegrees(-6));
        int layers = 11;
        for (int i = 0; i < layers; i++) {
            float w = 5.2f * (1 - i / (float) layers) + 0.3f;
            float shade = 1f - i * 0.015f;
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i % 2 == 0 ? 0 : 45));
            ScarfLayer.box(ps, vc, light, -w, -(i + 1) * 1.25f, -w, w, -i * 1.25f, w, r * shade, g * shade, b * shade);
            ps.popPose();
        }
        ps.popPose();
        ps.popPose();
    }
}

package com.example.utilitypack.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Mantis Blades on both forearms (third person), sliding out and back in. */
public class MantisLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public MantisLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        float ext = CyberClient.ext(p, partial);
        if (ext <= 0.01f) return;
        ps.pushPose();
        getParentModel().rightArm.translateAndRotate(ps);
        CyberClient.blade(ps, buffers, light, true, ext);
        ps.popPose();
        ps.pushPose();
        getParentModel().leftArm.translateAndRotate(ps);
        CyberClient.blade(ps, buffers, light, false, ext);
        ps.popPose();
    }

    static Minecraft mc() {
        return Minecraft.getInstance();
    }
}

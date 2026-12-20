package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws a worn Sandevistan down the player's spine (it lives in the head slot). Glows while running. */
public class SpineLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SpineLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack stack = player.getItemBySlot(EquipmentSlot.HEAD);
        if (stack.isEmpty() || !stack.is(ModItems.SANDEVISTAN.get())) return;
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        // middle of the back, just behind the torso
        ps.translate(0.0, 0.375, 0.2);
        ps.mulPose(Axis.YP.rotationDegrees(180f));
        ps.scale(0.75f, -0.75f, -0.75f);
        int l = ClientTimeSlow.isSlowOwner(player) ? 0xF000F0 : light;
        Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, ItemDisplayContext.NONE, false, ps, buffers,
                player.level(), l, OverlayTexture.NO_OVERLAY, player.getId());
        ps.popPose();
    }
}

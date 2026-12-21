package com.example.utilitypack.client;

import com.example.utilitypack.entity.ThrownScythe;
import com.example.utilitypack.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The Devilsknife spinning flat through the air. */
public class ThrownScytheRenderer extends EntityRenderer<ThrownScythe> {
    private final ItemRenderer items;
    private final ItemStack stack = new ItemStack(ModItems.DEVILSKNIFE.get());

    public ThrownScytheRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.items = ctx.getItemRenderer();
    }

    @Override
    public void render(ThrownScythe e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees((e.tickCount + partial) * 45f));
        ps.mulPose(Axis.XP.rotationDegrees(90));
        ps.scale(1.6f, 1.6f, 1.6f);
        items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buffers, e.level(), e.getId());
        ps.popPose();
        super.render(e, yaw, partial, ps, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(ThrownScythe e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

package com.example.bannerimages.client;

import com.example.bannerimages.BannerData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.PaintingRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws the normal painting, then lays the player's image over its front face. Because the
 * vanilla painting is still drawn underneath, a painting whose image hasn't arrived yet (or a
 * vanilla server) simply looks like the ordinary painting.
 */
@OnlyIn(Dist.CLIENT)
public class ImagePaintingRenderer extends PaintingRenderer {
    public ImagePaintingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(Painting painting, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int light) {
        super.render(painting, yaw, partialTick, poseStack, buffer, light);

        String id = painting.getPersistentData().getString(BannerData.KEY);
        if (id.isEmpty()) return;
        ResourceLocation texture = ClientImageCache.get(id);
        if (texture == null) return;

        PaintingVariant variant = painting.getVariant().value();
        float halfW = variant.getWidth() / 2.0F; // in 1/16 block units, same as vanilla's model space
        float halfH = variant.getHeight() / 2.0F;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.scale(0.0625F, 0.0625F, 0.0625F);

        PoseStack.Pose pose = poseStack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(texture));
        final float z = -0.52F; // vanilla's front face is at -0.5; sit just in front of it
        // Seen from the front, +x is on the viewer's left, so u runs from +x (0) to -x (1).
        vertex(vc, m, n, halfW, halfH, z, 0, 0, light);
        vertex(vc, m, n, -halfW, halfH, z, 1, 0, light);
        vertex(vc, m, n, -halfW, -halfH, z, 1, 1, light);
        vertex(vc, m, n, halfW, -halfH, z, 0, 1, light);

        poseStack.popPose();
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                               float u, float v, int light) {
        vc.vertex(m, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(n, 0.0F, 0.0F, -1.0F)
                .endVertex();
    }
}

package com.example.bannerimages.client;

import com.example.bannerimages.BannerData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Replaces the vanilla banner renderer. Banners without an image (or whose image hasn't arrived
 * yet) are drawn by the untouched vanilla renderer. Banners with an image get the vanilla pole and
 * crossbar plus a flag that shows the image, waving exactly like a normal banner.
 */
@OnlyIn(Dist.CLIENT)
public class ImageBannerRenderer implements BlockEntityRenderer<BannerBlockEntity> {
    private final BannerRenderer vanilla;
    private final ModelPart pole;
    private final ModelPart bar;

    public ImageBannerRenderer(BlockEntityRendererProvider.Context context) {
        this.vanilla = new BannerRenderer(context);
        ModelPart root = context.bakeLayer(ModelLayers.BANNER);
        this.pole = root.getChild("pole");
        this.bar = root.getChild("bar");
    }

    @Override
    public void render(BannerBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int light, int overlay) {
        ResourceLocation texture = null;
        if (be.getLevel() != null) { // null level = the item model in hand/inventory, which stays vanilla
            String id = be.getPersistentData().getString(BannerData.KEY);
            if (!id.isEmpty()) texture = ClientImageCache.get(id);
        }
        if (texture == null) {
            vanilla.render(be, partialTick, poseStack, buffer, light, overlay);
            return;
        }

        long time = be.getLevel().getGameTime();
        BlockState state = be.getBlockState();
        poseStack.pushPose();
        if (state.getBlock() instanceof BannerBlock) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            float degrees = -(state.getValue(BannerBlock.ROTATION) * 360.0F / 16.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(degrees));
            pole.visible = true;
        } else {
            poseStack.translate(0.5F, -0.16666667F, 0.5F);
            float degrees = -state.getValue(WallBannerBlock.FACING).toYRot();
            poseStack.mulPose(Axis.YP.rotationDegrees(degrees));
            poseStack.translate(0.0F, -0.3125F, -0.4375F);
            pole.visible = false;
        }

        poseStack.pushPose();
        poseStack.scale(0.6666667F, -0.6666667F, -0.6666667F);

        VertexConsumer base = ModelBakery.BANNER_BASE.buffer(buffer, RenderType::entitySolid);
        pole.render(poseStack, base, light, overlay);
        bar.render(poseStack, base, light, overlay);

        // Same sway formula as vanilla so image banners move in sync with normal ones.
        BlockPos pos = be.getBlockPos();
        float phase = ((float) Math.floorMod((long) (pos.getX() * 7 + pos.getY() * 9 + pos.getZ() * 13) + time, 100L)
                + partialTick) / 100.0F;
        float swing = (-0.0125F + 0.01F * Mth.cos((float) (Math.PI * 2.0) * phase)) * (float) Math.PI;

        poseStack.translate(0.0F, -32.0F / 16.0F, 0.0F); // flag pivots at its top edge
        poseStack.mulPose(Axis.XP.rotation(swing));
        drawFlag(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay);

        poseStack.popPose();
        poseStack.popPose();
    }

    /** The flag is a 20 x 40 pixel (1:2) cloth, 1 pixel thick; the image covers both faces. */
    private static void drawFlag(PoseStack poseStack, VertexConsumer vc, int light, int overlay) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        final float x0 = -10.0F / 16.0F;
        final float x1 = 10.0F / 16.0F;
        final float y0 = 0.0F;
        final float y1 = 40.0F / 16.0F;
        final float zFront = -2.0F / 16.0F;
        final float zBack = -1.0F / 16.0F;

        // Front: u grows with x, v grows downwards.
        vertex(vc, m, n, x0, y0, zFront, 0, 0, 0, 0, -1, light, overlay);
        vertex(vc, m, n, x1, y0, zFront, 1, 0, 0, 0, -1, light, overlay);
        vertex(vc, m, n, x1, y1, zFront, 1, 1, 0, 0, -1, light, overlay);
        vertex(vc, m, n, x0, y1, zFront, 0, 1, 0, 0, -1, light, overlay);
        // Back: mirrored in x so the image also reads correctly from behind.
        vertex(vc, m, n, x1, y0, zBack, 0, 0, 0, 0, 1, light, overlay);
        vertex(vc, m, n, x0, y0, zBack, 1, 0, 0, 0, 1, light, overlay);
        vertex(vc, m, n, x0, y1, zBack, 1, 1, 0, 0, 1, light, overlay);
        vertex(vc, m, n, x1, y1, zBack, 0, 1, 0, 0, 1, light, overlay);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                               float u, float v, float nx, float ny, float nz, int light, int overlay) {
        vc.vertex(m, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(n, nx, ny, nz)
                .endVertex();
    }
}

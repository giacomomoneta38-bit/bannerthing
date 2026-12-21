package com.example.bannerimages.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Vanilla bed, plus the custom image laid over the top. The blanket runs the whole foot block and
 * the first 10 px of the head block (26 px); a picture made with the pillow covered is 32 px long
 * and runs to the head end. Which one it is shows in the picture's shape (16:26 or 16:32).
 */
@OnlyIn(Dist.CLIENT)
public class ImageBedRenderer implements BlockEntityRenderer<BedBlockEntity> {
    private static final float BLANKET = 26f;        // px from the foot end to the pillow
    private static final float WHOLE = 32f;          // px from the foot end to the head end
    private static final float TOP = 9f / 16f + 0.002f; // just above the mattress top
    private final BedRenderer vanilla;

    public ImageBedRenderer(BlockEntityRendererProvider.Context context) {
        this.vanilla = new BedRenderer(context);
    }

    @Override
    public void render(BedBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        vanilla.render(be, partialTick, ps, buffers, light, overlay);
        if (be.getLevel() == null) return; // item in hand / inventory: plain bed
        String id = ClientHooks.BED_IMAGES.get(be.getBlockPos());
        if (id == null) return;
        ResourceLocation tex = ClientImageCache.get(id);
        if (tex == null) return;

        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof BedBlock)) return;
        Direction facing = state.getValue(BedBlock.FACING); // foot -> head
        boolean head = state.getValue(BedBlock.PART) == BedPart.HEAD;

        int[] size = ClientImageCache.size(id);
        float len = size != null && size[1] >= size[0] * 1.8f ? WHOLE : BLANKET;
        // a = px from the foot end of the whole bed; this half covers a0..a1 of the picture
        float a0 = head ? 16f : 0f;
        float a1 = head ? len : 16f;

        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-facing.toYRot())); // local +Z now points at the head
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));

        float zFrom = (a0 - (head ? 16f : 0f)) / 16f - 0.5f;
        float zTo = (a1 - (head ? 16f : 0f)) / 16f - 0.5f;
        float vFrom = (len - a0) / len; // v = 0 at the head end of the picture
        float vTo = (len - a1) / len;
        // u: left to right as seen from the foot looking at the pillow (+X is your left)
        vert(vc, m, n, 0.5f, zFrom, 0f, vFrom, light, overlay);
        vert(vc, m, n, -0.5f, zFrom, 1f, vFrom, light, overlay);
        vert(vc, m, n, -0.5f, zTo, 1f, vTo, light, overlay);
        vert(vc, m, n, 0.5f, zTo, 0f, vTo, light, overlay);
        ps.popPose();
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float z, float u, float v, int light, int overlay) {
        vc.vertex(m, x, TOP, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(overlay).uv2(light).normal(n, 0, 1, 0).endVertex();
    }
}

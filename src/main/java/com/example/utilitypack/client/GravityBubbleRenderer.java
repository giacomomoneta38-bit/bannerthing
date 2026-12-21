package com.example.utilitypack.client;

import com.example.utilitypack.gravity.GravityDisrupterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** The purple bubble: a see-through sphere with brighter rings that slowly drift. */
public class GravityBubbleRenderer implements BlockEntityRenderer<GravityDisrupterBlockEntity> {
    private static final int LAT = 16, LON = 32;

    public GravityBubbleRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(GravityDisrupterBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        float r = (float) be.radiusNow(partial);
        if (r < 0.2f) return;
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partial;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(Afterimages.white()));
        ps.pushPose();
        ps.translate(0.5, 0.5, 0.5);
        Matrix4f m = ps.last().pose();
        float drift = time * 0.01f;
        for (int i = 0; i < LAT; i++) {
            float t0 = (float) Math.PI * i / LAT, t1 = (float) Math.PI * (i + 1) / LAT;
            boolean ring = i % 4 == 0;
            for (int j = 0; j < LON; j++) {
                float p0 = (float) Math.PI * 2 * j / LON + drift, p1 = (float) Math.PI * 2 * (j + 1) / LON + drift;
                float shimmer = 0.5f + 0.5f * Mth.sin(time * 0.05f + i * 0.7f + j * 0.4f);
                float a = ring ? 0.22f : 0.08f + 0.04f * shimmer;
                float cr = 0.62f, cg = 0.3f + 0.1f * shimmer, cb = 0.95f;
                v(vc, m, r, t0, p0, cr, cg, cb, a);
                v(vc, m, r, t1, p0, cr, cg, cb, a);
                v(vc, m, r, t1, p1, cr, cg, cb, a);
                v(vc, m, r, t0, p1, cr, cg, cb, a);
            }
        }
        ps.popPose();
    }

    private static void v(VertexConsumer vc, Matrix4f m, float r, float theta, float phi, float cr, float cg, float cb, float a) {
        float x = Mth.sin(theta) * Mth.cos(phi), y = Mth.cos(theta), z = Mth.sin(theta) * Mth.sin(phi);
        vc.vertex(m, x * r, y * r, z * r).color(cr, cg, cb, a).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(x, y, z).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(GravityDisrupterBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}

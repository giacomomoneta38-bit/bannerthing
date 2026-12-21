package com.example.utilitypack.client;

import com.example.utilitypack.entity.LancerBike;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Lancer's bike: dark blue frame, red grips, a white spade on the front. Built from boxes, in pixels. */
public class LancerBikeRenderer extends EntityRenderer<LancerBike> {
    private static final float[] FRAME = {0.14f, 0.18f, 0.48f}, FRAME_HI = {0.24f, 0.3f, 0.66f}, TIRE = {0.07f, 0.07f, 0.09f},
            RIM = {0.72f, 0.72f, 0.78f}, GRIP = {0.85f, 0.14f, 0.2f}, SEAT = {0.13f, 0.13f, 0.16f}, WHITE = {0.95f, 0.95f, 0.98f};

    public LancerBikeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.5f;
    }

    @Override
    public void render(LancerBike e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, e.yRotO, e.getYRot())));
        ps.scale(1.15f / 16f, 1.15f / 16f, 1.15f / 16f);
        float spin = Mth.lerp(partial, e.prevWheel, e.wheel) * 57.3f;
        wheel(ps, vc, light, -10, spin);  // front (-Z is forward)
        wheel(ps, vc, light, 10, spin);
        // frame tubes (y, z)
        tube(ps, vc, light, 4, 0, 13, 3.5f, 1.4f, FRAME);       // seat tube
        tube(ps, vc, light, 13, 3.5f, 13.5f, -7, 1.3f, FRAME_HI); // top tube
        tube(ps, vc, light, 4, 0, 10, -8, 1.5f, FRAME);         // down tube
        tube(ps, vc, light, 4, 0, 5, 10, 1.0f, FRAME);          // chain stay
        tube(ps, vc, light, 13, 3.5f, 5, 10, 0.9f, FRAME);      // seat stay
        tube(ps, vc, light, 14, -7.4f, 9, -8.6f, 1.6f, FRAME_HI); // head tube
        tube(ps, vc, light, 9, -8.6f, 5, -10, 1.0f, RIM);       // fork
        tube(ps, vc, light, 14, -7.4f, 16, -6.6f, 0.9f, RIM);   // stem
        // handlebars and grips
        ScarfLayer.box(ps, vc, light, -5, 15.6f, -7.1f, 5, 16.5f, -6.2f, RIM[0], RIM[1], RIM[2]);
        ScarfLayer.box(ps, vc, light, -6.5f, 15.4f, -7.3f, -4.5f, 16.7f, -6f, GRIP[0], GRIP[1], GRIP[2]);
        ScarfLayer.box(ps, vc, light, 4.5f, 15.4f, -7.3f, 6.5f, 16.7f, -6f, GRIP[0], GRIP[1], GRIP[2]);
        // seat
        ScarfLayer.box(ps, vc, light, -1.6f, 13.2f, 1.6f, 1.6f, 14.4f, 6.4f, SEAT[0], SEAT[1], SEAT[2]);
        ScarfLayer.box(ps, vc, light, -0.7f, 13.2f, 0.8f, 0.7f, 14.2f, 2f, SEAT[0], SEAT[1], SEAT[2]);
        // pedals and crank
        float crank = spin * 0.5f;
        ps.pushPose();
        ps.translate(0, 4, 0);
        ps.mulPose(Axis.XP.rotationDegrees(crank));
        ScarfLayer.box(ps, vc, light, -2.6f, -0.4f, -0.4f, 2.6f, 0.4f, 0.4f, RIM[0], RIM[1], RIM[2]);
        ScarfLayer.box(ps, vc, light, 2.6f, -3.2f, -0.4f, 3.2f, 0.4f, 0.4f, RIM[0], RIM[1], RIM[2]);
        ScarfLayer.box(ps, vc, light, -3.2f, -0.4f, -0.4f, -2.6f, 3.2f, 0.4f, RIM[0], RIM[1], RIM[2]);
        ScarfLayer.box(ps, vc, light, 3.2f, -3.6f, -1.2f, 5.2f, -2.9f, 1.2f, SEAT[0], SEAT[1], SEAT[2]);
        ScarfLayer.box(ps, vc, light, -5.2f, 2.9f, -1.2f, -3.2f, 3.6f, 1.2f, SEAT[0], SEAT[1], SEAT[2]);
        ps.popPose();
        // a white spade on the front plate and on both sides of the frame
        ScarfLayer.box(ps, vc, light, -1.6f, 10.4f, -9.9f, 1.6f, 13.4f, -9.4f, FRAME[0], FRAME[1], FRAME[2]);
        spade(ps, vc, light, 0, 11.9f, -10.0f, 0);
        spade(ps, vc, light, 0.9f, 9.2f, -2.4f, 1);
        spade(ps, vc, light, -0.9f, 9.2f, -2.4f, -1);
        ps.popPose();
        super.render(e, yaw, partial, ps, buffers, light);
    }

    /** A little pixel spade. side 0 = facing forward, ±1 = on the side of the frame. */
    private static void spade(PoseStack ps, VertexConsumer vc, int light, float x, float y, float z, int side) {
        ps.pushPose();
        ps.translate(x, y, z);
        if (side != 0) ps.mulPose(Axis.YP.rotationDegrees(side * 90f));
        float d = 0.15f;
        float[][] px = {{-0.25f, 0.75f, 0.25f, 1.25f}, {-0.75f, 0.25f, 0.75f, 0.75f}, {-1.25f, -0.5f, 1.25f, 0.25f},
                {-0.75f, -0.75f, -0.25f, -0.5f}, {0.25f, -0.75f, 0.75f, -0.5f}, {-0.25f, -1.25f, 0.25f, -0.5f}, {-0.6f, -1.4f, 0.6f, -1.15f}};
        for (float[] p : px) ScarfLayer.box(ps, vc, light, p[0], p[1], -d, p[2], p[3], d, WHITE[0], WHITE[1], WHITE[2]);
        ps.popPose();
    }

    private static void tube(PoseStack ps, VertexConsumer vc, int light, float y0, float z0, float y1, float z1, float t, float[] c) {
        float dy = y1 - y0, dz = z1 - z0;
        float len = Mth.sqrt(dy * dy + dz * dz);
        ps.pushPose();
        ps.translate(0, y0, z0);
        ps.mulPose(Axis.XP.rotation((float) Math.atan2(dz, dy)));
        ScarfLayer.box(ps, vc, light, -t / 2, 0, -t / 2, t / 2, len, t / 2, c[0], c[1], c[2]);
        ps.popPose();
    }

    private static void wheel(PoseStack ps, VertexConsumer vc, int light, float z, float spin) {
        ps.pushPose();
        ps.translate(0, 5, z);
        ps.mulPose(Axis.XP.rotationDegrees(spin));
        int n = 12;
        float r = 4.6f;
        float seg = (float) (2 * Math.PI * r / n) / 2 + 0.25f;
        for (int i = 0; i < n; i++) {
            ps.pushPose();
            ps.mulPose(Axis.XP.rotationDegrees(i * 360f / n));
            ScarfLayer.box(ps, vc, light, -0.8f, r - 0.2f, -seg, 0.8f, r + 1.1f, seg, TIRE[0], TIRE[1], TIRE[2]);
            ScarfLayer.box(ps, vc, light, -0.5f, r - 0.9f, -seg * 0.9f, 0.5f, r - 0.2f, seg * 0.9f, RIM[0], RIM[1], RIM[2]);
            if (i % 2 == 0) ScarfLayer.box(ps, vc, light, -0.15f, 0, -0.15f, 0.15f, r - 0.8f, 0.15f, RIM[0], RIM[1], RIM[2]);
            ps.popPose();
        }
        ScarfLayer.box(ps, vc, light, -1f, -0.8f, -0.8f, 1f, 0.8f, 0.8f, FRAME[0], FRAME[1], FRAME[2]);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(LancerBike e) {
        return Afterimages.white();
    }
}

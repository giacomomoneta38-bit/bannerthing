package com.example.utilitypack.client;

import com.example.utilitypack.entity.IceCoffin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A tall six-sided ice crystal, pointed at both ends, with a dark blue shadow of the victim frozen inside.
 */
public class IceCoffinRenderer extends EntityRenderer<IceCoffin> {
    public IceCoffinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(IceCoffin e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        float w = e.victimWidth(), h = e.victimHeight();
        float age = e.tickCount + partial;
        float grow = Math.min(1f, age / 6f);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
        // the victim's shadow (a person-shaped silhouette scaled to them)
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(Afterimages.white()));
        float s = h / 1.8f;
        float sw = Math.max(1f, w / 0.6f) * s;
        float[] sh = {0.16f, 0.36f, 0.78f};
        // while the real body is still in there (alive or falling), don't draw a second one over it
        net.minecraft.world.phys.AABB inside = new net.minecraft.world.phys.AABB(e.getX() - w / 2, e.getY(), e.getZ() - w / 2, e.getX() + w / 2, e.getY() + h, e.getZ() + w / 2);
        boolean body = !e.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, inside, le -> !le.isSpectator()).isEmpty();
        float a = body ? 0f : 0.9f;
        if (a > 0) {
        box(ps, vc, -0.25f * sw, 1.5f * s, -0.25f * s, 0.25f * sw, 1.78f * s, 0.25f * s, sh, a);       // head
        box(ps, vc, -0.26f * sw, 0.72f * s, -0.14f * s, 0.26f * sw, 1.5f * s, 0.14f * s, sh, a);       // body
        box(ps, vc, -0.42f * sw, 0.85f * s, -0.12f * s, -0.26f * sw, 1.48f * s, 0.12f * s, sh, a);     // arms, raised a little in shock
        box(ps, vc, 0.26f * sw, 0.95f * s, -0.12f * s, 0.44f * sw, 1.6f * s, 0.12f * s, sh, a);
        box(ps, vc, -0.25f * sw, 0.02f * s, -0.12f * s, -0.02f * sw, 0.72f * s, 0.12f * s, sh, a);     // legs, mid-step
        box(ps, vc, 0.02f * sw, 0.06f * s, -0.12f * s, 0.25f * sw, 0.72f * s, 0.2f * s, sh, a);
        }

        // the crystal
        float r = (Math.max(w, 0.6f) * 0.5f + 0.35f) * grow;
        float yBot = -0.25f, y0 = h * 0.12f, y1 = h * 0.92f, yTop = h + 0.45f;
        float[] face = {0.45f, 0.8f, 1f}, edge = {0.75f, 0.95f, 1f};
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float bright = 0.85f + 0.15f * (float) Math.sin(age * 0.15f);
        for (int i = 0; i < 6; i++) {
            double a0 = i * Math.PI / 3 + Math.PI / 6, a1 = (i + 1) * Math.PI / 3 + Math.PI / 6;
            float x0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r, x1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            float nx = (float) Math.cos((a0 + a1) / 2), nz = (float) Math.sin((a0 + a1) / 2);
            float[] c = i % 2 == 0 ? face : edge;
            float k = bright * (0.8f + 0.2f * (i % 3) / 2f);
            quad(vc, m, n, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, c, k, 0.42f, nx, 0, nz);
            quad(vc, m, n, x0, y1, z0, x1, y1, z1, 0, yTop, 0, 0, yTop, 0, edge, k, 0.48f, nx, 0.5f, nz);
            quad(vc, m, n, x1, y0, z1, x0, y0, z0, 0, yBot, 0, 0, yBot, 0, face, k * 0.8f, 0.48f, nx, -0.5f, nz);
        }
        ps.popPose();
        super.render(e, yaw, partial, ps, buffers, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float[] col, float k, float alpha,
                             float nx, float ny, float nz) {
        float[][] p = {{ax, ay, az}, {bx, by, bz}, {cx, cy, cz}, {dx, dy, dz}};
        for (float[] v : p) {
            vc.vertex(m, v[0], v[1], v[2]).color(col[0] * k, col[1] * k, col[2] * k, alpha).uv(0.5f, 0.5f)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, nx, ny, nz).endVertex();
        }
    }

    private static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float[] c, float a) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float[][] f = {
                {x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1},
                {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1},
                {x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0},
                {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0},
                {x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0},
                {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0}};
        for (float[] q : f) quad(vc, m, n, q[0], q[1], q[2], q[3], q[4], q[5], q[6], q[7], q[8], q[9], q[10], q[11], c, 1f, a, q[12], q[13], q[14]);
    }

    @Override
    public ResourceLocation getTextureLocation(IceCoffin e) {
        return Afterimages.white();
    }

    @Override
    public boolean shouldRender(IceCoffin e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        return true;
    }
}

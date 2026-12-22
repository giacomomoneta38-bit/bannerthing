package com.example.kickoff.client;

import com.example.kickoff.BallPhysics;
import com.example.kickoff.Kickoff;
import com.example.kickoff.SoccerBall;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A classic black-and-white ball (12 black patches), rolling as it moves. */
public class BallRenderer extends EntityRenderer<SoccerBall> {
    private static final ResourceLocation WHITE = new ResourceLocation(Kickoff.MODID, "textures/entity/white.png");
    private static final int LAT = 14, LON = 24;
    private static final Vector3f[] PATCHES;
    private static final boolean[][] BLACK = new boolean[LAT][LON];

    static {
        float phi = (1 + Mth.sqrt(5)) / 2;
        float[][] v = {{0, 1, phi}, {0, 1, -phi}, {0, -1, phi}, {0, -1, -phi}, {1, phi, 0}, {1, -phi, 0}, {-1, phi, 0}, {-1, -phi, 0},
                {phi, 0, 1}, {phi, 0, -1}, {-phi, 0, 1}, {-phi, 0, -1}};
        PATCHES = new Vector3f[12];
        for (int i = 0; i < 12; i++) PATCHES[i] = new Vector3f(v[i][0], v[i][1], v[i][2]).normalize();
        for (int i = 0; i < LAT; i++)
            for (int j = 0; j < LON; j++) {
                Vector3f d = dir((i + 0.5f) / LAT, (j + 0.5f) / LON);
                float best = -1;
                for (Vector3f p : PATCHES) best = Math.max(best, d.dot(p));
                BLACK[i][j] = best > 0.93f;
            }
    }

    public BallRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.25f;
        shadowStrength = 0.8f;
    }

    private static Vector3f dir(float u, float v) {
        float t = u * Mth.PI, p = v * Mth.TWO_PI;
        return new Vector3f(Mth.sin(t) * Mth.cos(p), Mth.cos(t), Mth.sin(t) * Mth.sin(p));
    }

    @Override
    public void render(SoccerBall ball, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        float r = (float) BallPhysics.R;
        ps.translate(0, r, 0);
        Quaternionf q = new Quaternionf(ball.prevOrient).slerp(ball.orient, partial);
        ps.mulPose(q);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        boolean strong = ball.strong();
        // the Strong Ball: black with fiery patches, and it glows when it's flying hot
        int lit = strong && ball.trail() >= 2 ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light;
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                boolean patch = BLACK[i][j];
                float cr, cg, cb;
                if (strong) {
                    cr = patch ? 1f : 0.12f;
                    cg = patch ? 0.5f : 0.1f;
                    cb = patch ? 0.08f : 0.12f;
                } else {
                    cr = cg = cb = patch ? 0.09f : 0.96f;
                }
                Vector3f a = dir(i / (float) LAT, j / (float) LON), b = dir((i + 1) / (float) LAT, j / (float) LON),
                        cc = dir((i + 1) / (float) LAT, (j + 1) / (float) LON), d = dir(i / (float) LAT, (j + 1) / (float) LON);
                for (Vector3f p : new Vector3f[]{a, b, cc, d}) {
                    vc.vertex(m, p.x() * r, p.y() * r, p.z() * r).color(cr, cg, cb, 1f).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(lit).normal(n, p.x(), p.y(), p.z()).endVertex();
                }
            }
        }
        ps.popPose();
        super.render(ball, yaw, partial, ps, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SoccerBall ball) {
        return WHITE;
    }
}

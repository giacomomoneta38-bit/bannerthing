package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.FirstSovereign;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/** Kaelor: a huge armored king with ember cracks, glowing eyes and a spiked crown. Sits until he wakes. */
public class SovereignRenderer extends HumanoidMobRenderer<FirstSovereign, SovereignRenderer.Model> {
    private static final ResourceLocation TEX = new ResourceLocation(UtilityPack.MODID, "textures/entity/first_sovereign.png");
    private static final ResourceLocation GLOW = new ResourceLocation(UtilityPack.MODID, "textures/entity/first_sovereign_glow.png");
    private static final float SCALE = 2.8f;

    public SovereignRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(ModelLayers.ZOMBIE)), 1.4f * SCALE / 2);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return RenderType.eyes(GLOW);
            }
        });
        addLayer(new Crown(this));
    }

    @Override
    public ResourceLocation getTextureLocation(FirstSovereign e) {
        return TEX;
    }

    @Override
    protected void scale(FirstSovereign e, PoseStack ps, float partial) {
        ps.scale(SCALE, SCALE, SCALE);
    }

    public static class Model extends HumanoidModel<FirstSovereign> {
        public Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(FirstSovereign e, float limbSwing, float limbAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(e, limbSwing, limbAmount, age, headYaw, headPitch);
            if (!e.isAwake()) {
                // seated on the throne, hands on his knees, head bowed
                rightLeg.xRot = -1.41f;
                rightLeg.yRot = 0.2f;
                leftLeg.xRot = -1.41f;
                leftLeg.yRot = -0.2f;
                rightArm.xRot = -0.75f;
                leftArm.xRot = -0.75f;
                rightArm.zRot = 0.05f;
                leftArm.zRot = -0.05f;
                head.xRot = 0.35f + 0.03f * (float) Math.sin(age * 0.05f);
                hat.copyFrom(head);
            }
        }
    }

    /** A blackened spiked crown with a faint ember glow at the tips. */
    static class Crown extends RenderLayer<FirstSovereign, Model> {
        Crown(RenderLayerParent<FirstSovereign, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buffers, int light, FirstSovereign e, float limbSwing, float limbAmount,
                           float partial, float age, float headYaw, float headPitch) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
            ps.pushPose();
            getParentModel().head.translateAndRotate(ps);
            ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            float o = 4.4f;
            ScarfLayer.box(ps, vc, light, -o, -9.4f, -o, o, -8.0f, o, 0.12f, 0.1f, 0.1f);
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI * 2 / 12;
                float x = (float) Math.cos(a) * 4.2f, z = (float) Math.sin(a) * 4.2f;
                float h = (i % 3 == 0 ? 5.5f : 3.4f) + (i == 9 ? 2f : 0);
                ps.pushPose();
                ps.translate(x, -9.4f, z);
                ps.mulPose(Axis.YP.rotation((float) -a));
                ps.mulPose(Axis.ZP.rotationDegrees(8));
                ScarfLayer.box(ps, vc, light, -0.45f, -h, -0.45f, 0.45f, 0, 0.45f, 0.16f, 0.13f, 0.12f);
                ScarfLayer.box(ps, vc, LightTexture.FULL_BRIGHT, -0.25f, -h - 0.7f, -0.25f, 0.25f, -h, 0.25f, 1f, 0.45f, 0.12f);
                ps.popPose();
            }
            ps.popPose();
        }
    }
}

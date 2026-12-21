package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.roaring.RoaringMob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.PhantomRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Phantom;

/** Renderers for the Roaring's creatures. */
public final class RoaringRenderers {
    private static final ResourceLocation HUSK = new ResourceLocation(UtilityPack.MODID, "textures/entity/darkner_husk.png");
    private static final ResourceLocation HUSK_EYES = new ResourceLocation(UtilityPack.MODID, "textures/entity/darkner_husk_eyes.png");
    private static final ResourceLocation HERALD = new ResourceLocation(UtilityPack.MODID, "textures/entity/titans_herald.png");
    private static final ResourceLocation WING = new ResourceLocation(UtilityPack.MODID, "textures/entity/roaring_wing.png");

    private RoaringRenderers() {}

    public static class Husk extends HumanoidMobRenderer<RoaringMob, HumanoidModel<RoaringMob>> {
        private final float scale;
        private final ResourceLocation tex;

        public Husk(EntityRendererProvider.Context ctx, float scale, ResourceLocation tex) {
            super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5f * scale);
            this.scale = scale;
            this.tex = tex;
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return RenderType.eyes(HUSK_EYES);
                }
            });
        }

        public static Husk husk(EntityRendererProvider.Context ctx) {
            return new Husk(ctx, 1.05f, HUSK);
        }

        public static Husk herald(EntityRendererProvider.Context ctx) {
            return new Husk(ctx, 2.2f, HERALD);
        }

        @Override
        protected void scale(RoaringMob e, PoseStack ps, float partial) {
            ps.scale(scale, scale, scale);
            if (!e.isHerald()) {
                // a faint shudder in their outline
                float j = (float) Math.sin((e.tickCount + partial) * 1.7f + e.getId()) * 0.03f;
                ps.scale(1 + j, 1 - j, 1 + j);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(RoaringMob e) {
            return tex;
        }
    }

    public static class Wing extends PhantomRenderer {
        public Wing(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public ResourceLocation getTextureLocation(Phantom e) {
            return WING;
        }
    }
}

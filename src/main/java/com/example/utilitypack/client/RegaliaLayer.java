package com.example.utilitypack.client;

import com.example.utilitypack.item.sword.RegaliaArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The sculpted parts of Dawnguard and Duskborne that a flat armor texture can't do.
 * Dawnguard: a turning halo, a crest of sun rays, layered sunburst pauldrons and wings of light.
 * Duskborne: swept horns with violet eyes, crescent-spike pauldrons, a spined back and a tattered void cape.
 */
public class RegaliaLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int GLOW = LightTexture.FULL_BRIGHT;

    public RegaliaLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static int kind(ItemStack s) {
        return s.getItem() instanceof RegaliaArmor r ? (r.dawn() ? 1 : 2) : 0;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limbSwing, float limbAmount, float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        int head = kind(p.getItemBySlot(EquipmentSlot.HEAD)), chest = kind(p.getItemBySlot(EquipmentSlot.CHEST));
        int legs = kind(p.getItemBySlot(EquipmentSlot.LEGS)), feet = kind(p.getItemBySlot(EquipmentSlot.FEET));
        if (head + chest + legs + feet == 0) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        if (head == 1) part(ps, m.head, () -> dawnHelm(ps, vc, light, age));
        if (head == 2) part(ps, m.head, () -> duskHelm(ps, vc, light, age));
        if (chest == 1) {
            part(ps, m.rightArm, () -> dawnPauldron(ps, vc, light, -1));
            part(ps, m.leftArm, () -> dawnPauldron(ps, vc, light, 1));
            part(ps, m.body, () -> dawnWings(ps, vc, age, limbAmount));
        }
        if (chest == 2) {
            part(ps, m.rightArm, () -> duskPauldron(ps, vc, light, -1));
            part(ps, m.leftArm, () -> duskPauldron(ps, vc, light, 1));
            part(ps, m.body, () -> duskBack(ps, vc, light, age, limbAmount));
        }
        if (legs != 0) {
            final int k = legs;
            part(ps, m.rightLeg, () -> knee(ps, vc, light, k));
            part(ps, m.leftLeg, () -> knee(ps, vc, light, k));
        }
        if (feet != 0) {
            final int k = feet;
            part(ps, m.rightLeg, () -> boot(ps, vc, light, k, -1));
            part(ps, m.leftLeg, () -> boot(ps, vc, light, k, 1));
        }
    }

    private static void part(PoseStack ps, ModelPart part, Runnable draw) {
        ps.pushPose();
        part.translateAndRotate(ps);
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
        draw.run();
        ps.popPose();
    }

    private static void box(PoseStack ps, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1, float[] c) {
        ScarfLayer.box(ps, vc, light, x0, y0, z0, x1, y1, z1, c[0], c[1], c[2]);
    }

    // ------------------------------------------------------------------ Dawnguard
    private static final float[] GOLD = {0.96f, 0.74f, 0.25f}, PALE = {1f, 0.93f, 0.72f}, WHITE = {1f, 0.98f, 0.9f}, DEEP = {0.78f, 0.52f, 0.16f};

    private static void dawnHelm(PoseStack ps, VertexConsumer vc, int light, float age) {
        // crest of sun rays fanning up from the crown
        for (int i = -3; i <= 3; i++) {
            float len = 3.5f + (3 - Math.abs(i)) * 1.3f;
            ps.pushPose();
            ps.translate(0, -8.6f, 1.2f);
            ps.mulPose(Axis.ZP.rotationDegrees(i * 17));
            box(ps, vc, light, -0.45f, -len, -0.35f, 0.45f, 0, 0.35f, i % 2 == 0 ? GOLD : DEEP);
            box(ps, vc, GLOW, -0.3f, -len - 1.2f, -0.25f, 0.3f, -len, 0.25f, WHITE);
            ps.popPose();
        }
        // cheek guards and brow
        box(ps, vc, light, -4.9f, -5.5f, -4.9f, -4.3f, -1.0f, -1.5f, GOLD);
        box(ps, vc, light, 4.3f, -5.5f, -4.9f, 4.9f, -1.0f, -1.5f, GOLD);
        box(ps, vc, light, -4.6f, -7.0f, -5.0f, 4.6f, -6.2f, -4.4f, DEEP);
        box(ps, vc, GLOW, -0.6f, -7.6f, -5.2f, 0.6f, -6.0f, -4.6f, WHITE);
        // the halo, slowly turning behind the head
        ps.pushPose();
        ps.translate(0, -5.5f, 5.6f);
        ps.mulPose(Axis.ZP.rotationDegrees(age * 1.5f));
        int n = 20;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            float x = (float) Math.cos(a) * 6.2f, y = (float) Math.sin(a) * 6.2f;
            float s = i % 5 == 0 ? 0.9f : 0.5f;
            box(ps, vc, GLOW, x - s, y - s, -0.2f, x + s, y + s, 0.2f, i % 5 == 0 ? WHITE : PALE);
        }
        ps.popPose();
    }

    private static void dawnPauldron(PoseStack ps, VertexConsumer vc, int light, int side) {
        float cx = side * 1.0f;
        box(ps, vc, light, cx - 3.2f, -3.0f, -2.9f, cx + 3.2f, -1.6f, 2.9f, GOLD);
        box(ps, vc, light, cx - 2.6f, -4.0f, -2.4f, cx + 2.6f, -3.0f, 2.4f, DEEP);
        box(ps, vc, light, cx - 3.4f, -1.6f, -3.0f, cx + 3.4f, -0.8f, 3.0f, PALE);
        // three short rays off the shoulder
        for (int i = 0; i < 3; i++) {
            ps.pushPose();
            ps.translate(cx + side * 1.5f, -3.6f, -1.5f + i * 1.5f);
            ps.mulPose(Axis.ZP.rotationDegrees(side * (25 + i * 10)));
            box(ps, vc, light, -0.35f, -3.2f, -0.35f, 0.35f, 0, 0.35f, GOLD);
            box(ps, vc, GLOW, -0.25f, -4.0f, -0.25f, 0.25f, -3.2f, 0.25f, WHITE);
            ps.popPose();
        }
        box(ps, vc, GLOW, cx - 0.7f, -2.8f, -3.1f, cx + 0.7f, -1.8f, -2.8f, WHITE);
    }

    private static void dawnWings(PoseStack ps, VertexConsumer vc, float age, float moving) {
        float flap = (float) Math.sin(age * 0.12f) * 4f + moving * 6f;
        for (int side = -1; side <= 1; side += 2) {
            for (int f = 0; f < 4; f++) {
                ps.pushPose();
                ps.translate(side * 1.5f, 2.5f, 2.6f);
                ps.mulPose(Axis.YP.rotationDegrees(side * (20 + flap)));
                ps.mulPose(Axis.ZP.rotationDegrees(side * (55 + f * 18)));
                float len = 9 - f * 1.4f;
                box(ps, vc, GLOW, -0.5f, -len, -0.2f, 0.5f, 0, 0.2f, f % 2 == 0 ? PALE : WHITE);
                ps.popPose();
            }
        }
        box(ps, vc, GLOW, -1.0f, 1.5f, 2.3f, 1.0f, 3.5f, 2.9f, WHITE); // core between the wings
    }

    // ------------------------------------------------------------------ Duskborne
    private static final float[] BLACK = {0.1f, 0.08f, 0.13f}, STEEL = {0.24f, 0.21f, 0.3f}, VIOLET = {0.72f, 0.4f, 1f}, DARKV = {0.36f, 0.16f, 0.55f};

    private static void duskHelm(PoseStack ps, VertexConsumer vc, int light, float age) {
        // swept horns: four segments each, curling back and up
        for (int side = -1; side <= 1; side += 2) {
            ps.pushPose();
            ps.translate(side * 3.8f, -7.0f, -1.0f);
            float[][] seg = {{1.5f, 2.6f, 35}, {1.2f, 2.4f, 25}, {0.95f, 2.2f, 15}, {0.7f, 2.0f, 0}};
            for (int i = 0; i < seg.length; i++) {
                float w = seg[i][0] / 2;
                ps.mulPose(Axis.ZP.rotationDegrees(side * seg[i][2]));
                ps.mulPose(Axis.XP.rotationDegrees(-18));
                box(ps, vc, light, -w, -seg[i][1], -w, w, 0, w, i % 2 == 0 ? BLACK : STEEL);
                ps.translate(0, -seg[i][1] + 0.2f, 0);
            }
            box(ps, vc, GLOW, -0.3f, -1.0f, -0.3f, 0.3f, 0, 0.3f, VIOLET);
            ps.popPose();
        }
        // spined crest
        for (int i = 0; i < 3; i++) box(ps, vc, light, -0.35f, -10.0f + i * 0.6f, -2.5f + i * 2.6f, 0.35f, -8.4f, -1.5f + i * 2.6f, STEEL);
        // glowing eyes behind a dark faceplate
        box(ps, vc, light, -4.6f, -4.6f, -4.95f, 4.6f, -3.2f, -4.55f, BLACK);
        float pulse = 0.75f + 0.25f * (float) Math.sin(age * 0.2f);
        float[] eye = {VIOLET[0] * pulse, VIOLET[1] * pulse, VIOLET[2] * pulse};
        box(ps, vc, GLOW, -3.0f, -4.4f, -5.05f, -1.2f, -3.6f, -4.85f, eye);
        box(ps, vc, GLOW, 1.2f, -4.4f, -5.05f, 3.0f, -3.6f, -4.85f, eye);
    }

    private static void duskPauldron(PoseStack ps, VertexConsumer vc, int light, int side) {
        float cx = side * 1.0f;
        box(ps, vc, light, cx - 3.3f, -3.2f, -3.0f, cx + 3.3f, -1.4f, 3.0f, BLACK);
        box(ps, vc, light, cx - 3.5f, -1.4f, -3.1f, cx + 3.5f, -0.9f, 3.1f, DARKV);
        // a crescent of spikes arcing over the shoulder
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.translate(cx + side * 1.2f, -3.0f, -2.2f + i * 1.45f);
            ps.mulPose(Axis.ZP.rotationDegrees(side * (15 + i * 12)));
            ps.mulPose(Axis.XP.rotationDegrees(-20 + i * 13));
            float len = i == 1 || i == 2 ? 5.0f : 3.4f;
            box(ps, vc, light, -0.45f, -len, -0.45f, 0.45f, 0, 0.45f, STEEL);
            box(ps, vc, GLOW, -0.22f, -len - 0.9f, -0.22f, 0.22f, -len, 0.22f, VIOLET);
            ps.popPose();
        }
    }

    private static void duskBack(PoseStack ps, VertexConsumer vc, int light, float age, float moving) {
        // spine of the void
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.translate(0, 1.5f + i * 2.6f, 2.4f);
            ps.mulPose(Axis.XP.rotationDegrees(-55));
            box(ps, vc, light, -0.5f, -2.6f + i * 0.3f, -0.5f, 0.5f, 0, 0.5f, BLACK);
            box(ps, vc, GLOW, -0.25f, -3.2f + i * 0.3f, -0.25f, 0.25f, -2.6f + i * 0.3f, 0.25f, VIOLET);
            ps.popPose();
        }
        // tattered cape strips that trail and sway
        float sway = (float) Math.sin(age * 0.09f) * 6f + moving * 35f;
        for (int k = -3; k <= 3; k++) {
            ps.pushPose();
            ps.translate(k * 1.15f, 0.2f, 2.5f);
            ps.mulPose(Axis.XP.rotationDegrees(8 + sway * (0.7f + 0.1f * Math.abs(k)) + (float) Math.sin(age * 0.13f + k) * 3f));
            float len = 17 - Math.abs(k) * 1.2f - ((k * 7 + 3) % 3);
            box(ps, vc, light, -0.55f, 0, -0.12f, 0.55f, len, 0.12f, k % 2 == 0 ? BLACK : DARKV);
            box(ps, vc, GLOW, -0.4f, len, -0.1f, 0.4f, len + 0.6f, 0.1f, VIOLET);
            ps.popPose();
        }
    }

    // ------------------------------------------------------------------ both
    private static void knee(PoseStack ps, VertexConsumer vc, int light, int kind) {
        float[] main = kind == 1 ? GOLD : BLACK, edge = kind == 1 ? WHITE : VIOLET;
        box(ps, vc, light, -2.4f, 4.6f, -2.75f, 2.4f, 7.2f, -2.25f, main);
        if (kind == 1) box(ps, vc, GLOW, -0.6f, 5.3f, -2.95f, 0.6f, 6.5f, -2.65f, edge);
        else {
            ps.pushPose();
            ps.translate(0, 5.6f, -2.6f);
            ps.mulPose(Axis.XP.rotationDegrees(60));
            box(ps, vc, light, -0.4f, -2.2f, -0.4f, 0.4f, 0, 0.4f, STEEL);
            ps.popPose();
        }
    }

    private static void boot(PoseStack ps, VertexConsumer vc, int light, int kind, int side) {
        if (kind == 1) {
            box(ps, vc, light, -2.4f, 10.4f, -3.2f, 2.4f, 12.1f, -2.0f, GOLD);
            // little heel wings
            ps.pushPose();
            ps.translate(side * 2.3f, 9.5f, 1.2f);
            ps.mulPose(Axis.ZP.rotationDegrees(side * 50));
            box(ps, vc, GLOW, -0.25f, -3.0f, -0.15f, 0.25f, 0, 0.15f, PALE);
            ps.popPose();
        } else {
            for (int t = -1; t <= 1; t++) {
                ps.pushPose();
                ps.translate(t * 1.3f, 11.6f, -2.4f);
                ps.mulPose(Axis.XP.rotationDegrees(-70));
                box(ps, vc, light, -0.35f, -1.8f, -0.35f, 0.35f, 0, 0.35f, STEEL);
                ps.popPose();
            }
            box(ps, vc, GLOW, -2.3f, 9.6f, -2.5f, 2.3f, 9.9f, -2.3f, VIOLET);
        }
    }
}

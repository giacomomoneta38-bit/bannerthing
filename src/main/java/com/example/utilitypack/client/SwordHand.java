package com.example.utilitypack.client;

import com.example.utilitypack.item.sword.LegendSword;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * First-person feel for the legendary swords: the blade grows out of light/shadow when you
 * equip it instead of rising into view, and each sword has its own swing (Dawnwalker sweeps,
 * Nightfall chops; awakened forms get a spin and a big cleave).
 * Every swing curve starts and ends at rest so nothing snaps.
 */
public class SwordHand implements IClientItemExtensions {
    private final boolean dawn;

    public SwordHand(boolean dawn) {
        this.dawn = dawn;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        ps.translate(i * 0.56f, -0.52f, -0.72f);

        // materialize
        float grow = 1f - equipProcess;
        float g = 1f - (1f - grow) * (1f - grow) * (1f - grow);
        if (g < 0.999f) {
            ps.translate(0, -0.1f * (1 - g), 0);
            ps.mulPose(Axis.YP.rotationDegrees(i * 120f * (1 - g)));
            float s = Math.max(0.02f, g);
            ps.scale(s, s, s);
        }

        if (swingProcess > 0) {
            float s = swingProcess;
            float w = (float) Math.sin(Math.PI * s);
            boolean awake = LegendSword.isAwake(stack);
            if (dawn) {
                ps.translate(-i * 0.3f * w * s, 0.1f * w, -0.15f * w);
                ps.mulPose(Axis.YP.rotationDegrees(i * w * (80 - 180 * s)));
                ps.mulPose(Axis.XP.rotationDegrees(-45 * w));
                ps.mulPose(Axis.ZP.rotationDegrees(-i * 55 * w));
                if (awake) {
                    // Solstice: the blade spins a full turn through the sweep
                    float e = s * s * (3 - 2 * s);
                    ps.mulPose(Axis.YP.rotationDegrees(i * 360 * e));
                }
            } else if (!awake) {
                // a heavy overhead chop
                ps.translate(0, -0.25f * w * s, -0.1f * w);
                ps.mulPose(Axis.XP.rotationDegrees(w * (50 - 170 * s)));
                ps.mulPose(Axis.ZP.rotationDegrees(-i * 15 * w));
            } else {
                // Eternal Night: a huge diagonal cleave
                ps.translate(-i * 0.25f * w * s, -0.3f * w * s, -0.2f * w);
                ps.mulPose(Axis.XP.rotationDegrees(w * (70 - 220 * s)));
                ps.mulPose(Axis.YP.rotationDegrees(i * w * (30 - 60 * s)));
                ps.mulPose(Axis.ZP.rotationDegrees(-i * 40 * w));
            }
        }
        return true;
    }
}

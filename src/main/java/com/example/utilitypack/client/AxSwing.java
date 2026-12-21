package com.example.utilitypack.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * The Mane Ax swings like it weighs a ton: it hauls back over the shoulder, then comes down in a big
 * overhead chop that slams past the centre, alternating a slight lean left and right.
 */
public class AxSwing implements IClientItemExtensions {
    private static int swings;
    private static float lastSwing;

    @Override
    public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        ps.translate(i * 0.56f, -0.52f + equipProcess * -0.6f, -0.72f);
        if (swingProcess > 0) {
            if (swingProcess < lastSwing) swings++;
            float s = swingProcess;
            float lean = (swings % 2 == 0 ? 1 : -1) * i;
            float w = (float) Math.sin(Math.PI * s);
            // wind-up for the first third, then the drop
            float arc = s < 0.3f ? (s / 0.3f) * 60f : 60f - ((s - 0.3f) / 0.7f) * 175f;
            ps.translate(-i * 0.15f * w, 0.15f * w - 0.35f * Math.max(0, s - 0.3f) * w, -0.2f * w);
            ps.mulPose(Axis.XP.rotationDegrees(arc * w));
            ps.mulPose(Axis.ZP.rotationDegrees(lean * 25f * w));
            ps.mulPose(Axis.YP.rotationDegrees(-i * 20f * w));
        }
        lastSwing = swingProcess;
        return true;
    }
}

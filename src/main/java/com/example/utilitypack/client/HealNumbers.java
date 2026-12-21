package com.example.utilitypack.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Deltarune-style green heal numbers that pop up over the healed player and float away. */
public final class HealNumbers {
    private static final int LIFE = 30;

    private static final class Num {
        final int entityId;
        final String text;
        int age;

        Num(int entityId, String text) {
            this.entityId = entityId;
            this.text = text;
        }
    }

    private static final List<Num> NUMS = new ArrayList<>();

    private HealNumbers() {}

    public static void add(int entityId, float amount) {
        NUMS.add(new Num(entityId, String.valueOf(Math.max(1, Math.round(amount)))));
    }

    public static void tick() {
        Iterator<Num> it = NUMS.iterator();
        while (it.hasNext()) if (++it.next().age > LIFE) it.remove();
    }

    public static void clear() {
        NUMS.clear();
    }

    public static void render(PoseStack ps, Camera cam, float partial) {
        if (NUMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Font font = mc.font;
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Num n : NUMS) {
            Entity e = mc.level.getEntity(n.entityId);
            if (e == null) continue;
            float t = n.age + partial;
            // quick pop up, then a slow drift
            double rise = 0.55 * (1 - Math.pow(1 - Math.min(1, t / 8f), 3)) + t * 0.008;
            float fade = Math.min(1f, (LIFE - t) / 8f);
            if (fade <= 0) continue;
            float pop = 1f + 0.5f * Math.max(0f, 1f - t / 5f);
            ps.pushPose();
            ps.translate(e.getX() - cp.x, e.getY() + e.getBbHeight() + 0.35 + rise - cp.y, e.getZ() - cp.z);
            ps.mulPose(cam.rotation());
            float s = 0.04f * pop;
            ps.scale(-s, -s, s);
            FormattedCharSequence seq = Component.literal(n.text).getVisualOrderText();
            int a = Math.max(4, (int) (fade * 255));
            font.drawInBatch8xOutline(seq, -font.width(seq) / 2f, 0, (a << 24) | 0x3CFF3C, (a << 24) | 0x0B3A10,
                    ps.last().pose(), buffers, 0xF000F0);
            ps.popPose();
        }
        buffers.endBatch();
    }
}

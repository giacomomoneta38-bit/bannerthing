package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** The /howcute screen: a soft pink frame, hearts drifting up the screen, and "BEST FRIENDS <3". */
public final class HowCuteClient {
    private static final String HEART = "\u2764";
    private static final int[] PINKS = {0xFF7EB6, 0xFF4F9A, 0xFFB3D1, 0xE83E8C, 0xFF8FC7};

    private static final class Heart {
        float x, y, vy, sway, phase, scale;
        int color;
    }

    private static final List<Heart> HEARTS = new ArrayList<>();
    private static final RandomSource RNG = RandomSource.create();
    private static String names = "";
    private static int age, total;
    private static SoundInstance song;

    private HowCuteClient() {}

    public static void show(String a, String b, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        names = a + " & " + b;
        age = 0;
        total = ticks;
        HEARTS.clear();
        if (song != null) mc.getSoundManager().stop(song);
        song = SimpleSoundInstance.forUI(ModSounds.HOW_CUTE.get(), 1.0f, 1.0f);
        mc.getSoundManager().play(song);
    }

    public static void clear() {
        total = 0;
        HEARTS.clear();
    }

    public static void tick() {
        if (total <= 0) return;
        if (++age > total) {
            clear();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        if (age < total - 20 && RNG.nextInt(3) != 0) {
            Heart ht = new Heart();
            ht.x = RNG.nextFloat() * w;
            ht.y = h + 10;
            ht.vy = 0.8f + RNG.nextFloat() * 1.4f;
            ht.sway = 6 + RNG.nextFloat() * 14;
            ht.phase = RNG.nextFloat() * 6.28f;
            ht.scale = 1.2f + RNG.nextFloat() * 2.2f;
            ht.color = PINKS[RNG.nextInt(PINKS.length)];
            HEARTS.add(ht);
        }
        Iterator<Heart> it = HEARTS.iterator();
        while (it.hasNext()) {
            Heart ht = it.next();
            ht.y -= ht.vy;
            ht.phase += 0.06f;
            if (ht.y < -20) it.remove();
        }
    }

    public static void render(GuiGraphics g, int w, int h, float partial) {
        if (total <= 0) return;
        Font font = Minecraft.getInstance().font;
        float t = age + partial;
        float a = Math.min(Mth.clamp(t / 15f, 0, 1), Mth.clamp((total - t) / 20f, 0, 1));
        float pulse = 0.75f + 0.25f * Mth.sin(t * 0.15f);

        // pink frame: a few layers fading inward
        for (int i = 0; i < 10; i++) {
            int al = (int) (a * pulse * (150 - i * 14));
            if (al <= 0) continue;
            int c = (al << 24) | 0xFF6FAE;
            g.fill(i, i, w - i, i + 1, c);
            g.fill(i, h - i - 1, w - i, h - i, c);
            g.fill(i, i + 1, i + 1, h - i - 1, c);
            g.fill(w - i - 1, i + 1, w - i, h - i - 1, c);
        }
        g.fill(0, 0, w, h, ((int) (a * 28) << 24) | 0xFF9AC8); // soft pink wash

        var pose = g.pose();
        for (Heart ht : HEARTS) {
            float x = ht.x + Mth.sin(ht.phase) * ht.sway;
            float y = ht.y - ht.vy * partial;
            pose.pushPose();
            pose.translate(x, y, 0);
            pose.scale(ht.scale, ht.scale, 1f);
            int al = Math.max(4, (int) (a * 230));
            g.drawString(font, HEART, -font.width(HEART) / 2, -4, (al << 24) | ht.color, false);
            pose.popPose();
        }

        // title with a little bounce
        float bounce = Mth.sin(t * 0.2f) * 3f;
        float scale = Math.max(2.5f, Math.min(4f, w / 130f));
        MutableComponent title = Fonts.bigShot("BEST FRIENDS <3", 0xFF4F9A);
        int tw = font.width(title);
        int al = Math.max(4, (int) (a * 255));
        pose.pushPose();
        pose.translate(w / 2f, h * 0.18f + bounce, 0);
        pose.scale(scale, scale, 1f);
        g.drawString(font, Fonts.bigShot("BEST FRIENDS <3", 0xFFFFFF), -tw / 2 + 1, 1, (al << 24) | 0xFFFFFF, false);
        g.drawString(font, title, -tw / 2, 0, (al << 24) | 0xFFFFFF, false);
        pose.popPose();

        pose.pushPose();
        pose.translate(w / 2f, h * 0.18f + 12 * scale + bounce * 0.5f, 0);
        pose.scale(1.6f, 1.6f, 1f);
        g.drawString(font, names, -font.width(names) / 2, 0, (al << 24) | 0xFFE3F0, true);
        pose.popPose();
    }
}

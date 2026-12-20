package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;

/**
 * Cyberpunk 2077-style holo message: a red neon panel top-left with the caller's name,
 * a live waveform, and the message. Slides in, plays the holo sound, fades out.
 */
public final class HoloMessages {
    private static final int RED = 0xFF3B4F;      // neon red
    private static final int RED_DIM = 0x7A1A26;
    private static final int BG = 0x0A0405;
    private static final int TEXT = 0xE9F6F8;
    private static final int W = 190;
    private static final int BARS = 46;

    private record Msg(String from, String text, int life) {}

    private static final ArrayDeque<Msg> QUEUE = new ArrayDeque<>();
    private static Msg current;
    private static int age;
    private static final float[] wave = new float[BARS];
    private static final float[] prevWave = new float[BARS];
    private static final java.util.Random RNG = new java.util.Random();

    private HoloMessages() {}

    public static void show(String from, String text) {
        int life = Mth.clamp(100 + text.length() * 3, 100, 400);
        QUEUE.addLast(new Msg(from, text, life));
    }

    public static void clear() {
        QUEUE.clear();
        current = null;
    }

    public static void tick() {
        if (current == null || age >= current.life()) {
            current = QUEUE.pollFirst();
            age = 0;
            if (current != null) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HOLOMESSAGE.get(), 1.0f, 1.0f));
            }
            return;
        }
        age++;
        // waveform: lively while "talking" (first ~60 % of the time), then settles to a flat line
        float talk = age < current.life() * 0.6f ? 1f : 0.12f;
        for (int i = 0; i < BARS; i++) {
            prevWave[i] = wave[i];
            float env = (float) Math.sin(Math.PI * (i + 0.5) / BARS);
            float target = talk * env * (0.25f + RNG.nextFloat() * 0.75f);
            wave[i] = wave[i] + (target - wave[i]) * 0.6f;
        }
    }

    public static void render(GuiGraphics g, float partial) {
        if (current == null) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float t = age + partial;
        float slide = Math.min(1f, t / 6f);
        slide = 1f - (1f - slide) * (1f - slide);
        float fade = Math.min(1f, (current.life() - t) / 12f);
        if (fade <= 0f) return;
        int a = Math.max(4, (int) (fade * 255));

        List<FormattedCharSequence> lines = font.split(Component.literal(current.text()), W - 12);
        int x = 8, y = 8;
        int headH = 14, waveH = 22, bodyH = lines.size() * 10 + 8;
        int h = headH + waveH + bodyH + 4;

        var pose = g.pose();
        pose.pushPose();
        pose.translate((slide - 1f) * (W + 20), 0, 0);

        // panel
        g.fill(x, y, x + W, y + h, argb((int) (a * 0.88f), BG));
        outline(g, x, y, W, h, argb(a, RED));
        // corner notch
        g.fill(x + W - 10, y + h - 2, x + W, y + h, argb(a, RED));
        g.fill(x, y, x + 10, y + 2, argb(a, RED));

        // header: caller name + tag
        g.fill(x + 2, y + 2, x + W - 2, y + headH, argb((int) (a * 0.35f), RED_DIM));
        g.drawString(font, current.from().toUpperCase(Locale.ROOT), x + 5, y + 4, argb(a, RED), false);
        String tag = "HOLO";
        int tw = font.width(tag);
        g.fill(x + W - tw - 10, y + 3, x + W - 4, y + headH - 1, argb(a, RED));
        g.drawString(font, tag, x + W - tw - 7, y + 4, argb(a, BG), false);

        // waveform
        int wy = y + headH + 3, wx = x + 6, mid = wy + waveH / 2 - 1;
        g.fill(x + 4, wy - 1, x + W - 4, wy + waveH - 1, argb((int) (a * 0.5f), 0x1A0709));
        int bw = (W - 12) / BARS;
        for (int i = 0; i < BARS; i++) {
            float v = prevWave[i] + (wave[i] - prevWave[i]) * partial;
            int bh = Math.max(1, (int) (v * (waveH / 2f - 2)));
            g.fill(wx + i * bw, mid - bh, wx + i * bw + bw - 1, mid + bh + 1, argb(a, RED));
        }

        // message
        int ty = wy + waveH + 4;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x + 6, ty, argb(a, TEXT), false);
            ty += 10;
        }
        pose.popPose();
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    private static int argb(int a, int rgb) {
        return (Mth.clamp(a, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }
}

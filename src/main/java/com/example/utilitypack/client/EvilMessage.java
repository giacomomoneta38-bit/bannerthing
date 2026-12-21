package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The Deltarune "... don't forget, Kris..." look: the screen sinks into a dark teal haze and big
 * white letters spell the message out slowly in the middle, trembling a little, then it all fades.
 */
public final class EvilMessage {
    private static final int TICKS_PER_CHAR = 3;
    private static final int HOLD = 70, FADE_IN = 15, FADE_OUT = 25;
    private static final int LINE_CHARS = 14;

    private static List<String> lines;
    private static int total, age;

    private EvilMessage() {}

    public static void show(String text) {
        lines = wrap(text);
        int chars = 0;
        for (String l : lines) chars += l.length();
        total = FADE_IN + chars * TICKS_PER_CHAR + HOLD + FADE_OUT;
        age = 0;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.EVIL_MESSAGE.get(), 1.0f, 1.0f));
    }

    /** Short lines, broken at spaces, like the game's narrow text column. */
    private static List<String> wrap(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > LINE_CHARS) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    public static void tick() {
        if (lines != null && ++age > total) lines = null;
    }

    public static void clear() {
        lines = null;
    }

    public static void render(GuiGraphics g, int w, int h, float partial) {
        if (lines == null) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float t = age + partial;
        float in = Mth.clamp(t / FADE_IN, 0, 1);
        float out = Mth.clamp((total - t) / FADE_OUT, 0, 1);
        float a = Math.min(in, out);

        // dark teal haze with a deeper middle
        g.fill(0, 0, w, h, ((int) (a * 150) << 24) | 0x061416);
        g.fill(0, h / 6, w, h - h / 6, ((int) (a * 90) << 24) | 0x0A2A2E);

        int shown = (int) Math.max(0, (t - FADE_IN) / TICKS_PER_CHAR);
        float scale = Math.max(2f, Math.min(3f, w / 160f));
        int lineH = (int) (11 * scale);
        int top = (int) (h / 2f - lines.size() * lineH / 2f);
        int alpha = Math.max(4, (int) (a * 255));
        var pose = g.pose();
        int counted = 0;
        for (int li = 0; li < lines.size(); li++) {
            String line = lines.get(li);
            int visible = Mth.clamp(shown - counted, 0, line.length());
            counted += line.length();
            if (visible <= 0) continue;
            // left edge fixed so letters appear in place, like the game
            float lineW = font.width(line) * scale;
            float x = w / 2f - lineW / 2f;
            float cx = x;
            for (int i = 0; i < visible; i++) {
                String ch = String.valueOf(line.charAt(i));
                long seed = (long) li * 131 + i * 31 + age / 2;
                float jx = (float) Math.sin(seed * 12.9898) * 0.5f, jy = (float) Math.cos(seed * 78.233) * 0.5f;
                pose.pushPose();
                pose.translate(cx + jx * scale * 0.4f, top + li * lineH + jy * scale * 0.4f, 0);
                pose.scale(scale, scale, 1f);
                g.drawString(font, ch, 0, 0, (alpha << 24) | 0xFFFFFF, false);
                pose.popPose();
                cx += font.width(ch) * scale;
            }
        }
    }
}

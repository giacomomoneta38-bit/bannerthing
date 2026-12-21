package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Sing-along lyrics for "Raise Up Your Bat!" whenever you can hear it (music disc or ambience block):
 * a band across the bottom of the screen, purple for the shouted chorus, blue for the verses.
 */
@Mod.EventBusSubscriber(modid = UtilityPack.MODID, value = Dist.CLIENT)
public final class SongLyrics {
    private static final double[] TIMES = {16.17, 18.21, 20.94, 24.46, 26.57, 29.35, 33.49, 37.55, 58.65, 61.00, 62.94, 67.01, 69.34, 71.27, 74.55, 75.34, 77.70, 79.59, 83.70, 86.04, 87.98, 91.80, 107.99, 110.03, 112.73, 116.30, 118.33, 121.09, 125.31, 129.37};
    private static final String[] LINES = {"WHEN THE DEMON HEART IS CRYING", "AND THE BLOOD IS GUSHING BRIGHT", "RAISE UP YOUR BAT FOR THE BURNING FIGHT!", "WHEN YOUR HOPE IS SLOWLY DYING", "AND YOUR FUTURE'S LOST ITS RIGHTS", "RAISE UP YOUR BAT AND FACE THE FRIGHT!", "LET'S KNOCK 'EM DEAD INTO THE NIGHT!", "", "Come follow me into the dark", "With your heart as the ark", "Which shall shine you the way", "Because I'm with you in the dark", "With your heart as my mark", "Which shall guide you the way", "(Through the waves)", "Come follow me into the dark", "With your heart as the ark", "Which shall shine you the way", "Because I'm with you in the dark", "With your heart as my mark", "Which shall guide you the way", "", "WHEN THE DEMON HEART IS CRYING", "AND THE BLOOD IS GUSHING BRIGHT", "RAISE UP YOUR BAT FOR THE BURNING FIGHT!", "WHEN YOUR HOPE IS SLOWLY DYING", "AND YOUR FUTURE'S LOST ITS RIGHTS", "RAISE UP YOUR BAT AND FACE THE FRIGHT!", "LET'S KNOCK 'EM DEAD INTO THE NIGHT!", ""};

    private record Playing(SoundInstance sound, long startNanos) {}

    private static final List<Playing> PLAYING = new ArrayList<>();

    private SongLyrics() {}

    @SubscribeEvent
    public static void onPlay(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null || !s.getLocation().getNamespace().equals(UtilityPack.MODID) || !s.getLocation().getPath().equals("raise_up_your_bat")) return;
        PLAYING.add(new Playing(s, System.nanoTime()));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        PLAYING.removeIf(p -> (System.nanoTime() - p.startNanos()) > 2_000_000_000L && !mc.getSoundManager().isActive(p.sound()));
        if (mc.level == null) PLAYING.clear();
    }

    /** The song you're hearing best right now, if any. */
    private static Playing heard() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        Playing best = null;
        double bestD = Double.MAX_VALUE;
        for (Playing p : PLAYING) {
            SoundInstance s = p.sound();
            double d = 0;
            if (!s.isRelative() && s.getAttenuation() != SoundInstance.Attenuation.NONE) {
                d = mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(s.getX(), s.getY(), s.getZ()));
                float range = 16f * Math.max(1f, s.getVolume());
                if (d > range) continue;
            }
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    public static void render(GuiGraphics g, int w, int h) {
        Playing p = heard();
        if (p == null) return;
        double t = (System.nanoTime() - p.startNanos()) / 1e9;
        int cur = -1;
        for (int i = 0; i < TIMES.length; i++) if (t >= TIMES[i]) cur = i;
        if (cur < 0 || LINES[cur].isEmpty()) return;
        String line = LINES[cur];
        Minecraft mc = Minecraft.getInstance();
        boolean chorus = line.equals(line.toUpperCase()) && !line.startsWith("(");
        float in = (float) Math.min(1, (t - TIMES[cur]) / 0.15);
        int bandH = 26;
        int y = h - 74;
        int a = (int) (in * 230);
        int base = chorus ? 0x5A4892 : 0x34508E, light = chorus ? 0x8A78C8 : 0x5C7CC4, dark = chorus ? 0x2E2252 : 0x1C2C52;
        g.fill(0, y, w, y + bandH, (a << 24) | base);
        g.fill(0, y, w, y + 3, (a << 24) | light);
        g.fill(0, y + bandH - 3, w, y + bandH, (a << 24) | dark);
        g.fill(0, y + 9, w, y + 10, ((a / 3) << 24) | light);
        g.fill(0, y + 16, w, y + 17, ((a / 3) << 24) | dark);
        int ta = Math.max(5, (int) (in * 255));
        g.pose().pushPose();
        g.pose().translate(w / 2f, y + 5, 0);
        g.pose().scale(2f, 2f, 1);
        // a hard dark outline, then the white text
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                if (dx != 0 || dy != 0) g.drawString(mc.font, line, -mc.font.width(line) / 2 + dx, dy, (ta << 24) | 0x101018, false);
        g.drawString(mc.font, line, -mc.font.width(line) / 2, 0, (ta << 24) | 0xF4F4F4, false);
        g.pose().popPose();
    }
}

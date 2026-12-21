package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Juggernaut health bars (icon + long bar, top of the screen) and their music, for everyone. */
public final class JuggernautClient {
    private static final class Jugg {
        String display = "";
        int color = 0xE53935;
        byte iconMode;
        ResourceLocation icon;
        String music = "";
        boolean loop;
        float hp = 1, max = 1;
        float shown = 1, chip = 1, prevShown = 1, prevChip = 1;
        SoundInstance sound;
    }

    private static final Map<UUID, Jugg> JUGGS = new LinkedHashMap<>();

    private JuggernautClient() {}

    /** Draws the bar's icon box contents. */
    public interface IconDrawer {
        void draw(GuiGraphics g, int x, int y, int size);
    }

    // ------------------------------------------------------------------ packets

    public static void state(Net.JuggState m) {
        Minecraft mc = Minecraft.getInstance();
        Jugg j = JUGGS.computeIfAbsent(m.id(), k -> new Jugg());
        boolean musicChanged = !m.music().equals(j.music) || m.loop() != j.loop || j.sound == null;
        j.display = m.display();
        j.color = m.color();
        j.iconMode = m.iconMode();
        ResourceLocation rl = new ResourceLocation(UtilityPack.MODID, "jugg/" + m.id().toString().replace("-", ""));
        mc.getTextureManager().release(rl);
        j.icon = null;
        if (m.iconMode() == 2 && m.icon().length > 0) {
            try {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(m.icon()));
                mc.getTextureManager().register(rl, new DynamicTexture(img));
                j.icon = rl;
            } catch (Exception e) {
                UtilityPack.LOGGER.warn("Bad Juggernaut icon", e);
            }
        }
        j.music = m.music();
        j.loop = m.loop();
        if (musicChanged) playMusic(j);
    }

    public static void health(UUID id, float hp, float max) {
        Jugg j = JUGGS.get(id);
        if (j == null) return;
        boolean first = j.max == 1 && j.hp == 1;
        j.hp = hp;
        j.max = Math.max(1, max);
        if (first) j.shown = j.chip = j.prevShown = j.prevChip = j.hp / j.max;
    }

    public static void remove(UUID id) {
        Jugg j = JUGGS.remove(id);
        if (j == null) return;
        if (j.sound != null) Minecraft.getInstance().getSoundManager().stop(j.sound);
        if (j.icon != null) Minecraft.getInstance().getTextureManager().release(j.icon);
    }

    public static void clear() {
        for (UUID id : JUGGS.keySet().toArray(new UUID[0])) remove(id);
    }

    // ------------------------------------------------------------------ music

    private static void playMusic(Jugg j) {
        Minecraft mc = Minecraft.getInstance();
        if (j.sound != null) mc.getSoundManager().stop(j.sound);
        j.sound = null;
        if (j.music.isEmpty()) return;
        ResourceLocation id = ResourceLocation.tryParse(j.music);
        if (id == null) return;
        j.sound = new SimpleSoundInstance(id, SoundSource.RECORDS, 1.0f, 1.0f, RandomSource.create(), j.loop, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(j.sound);
    }

    /** After a cinematic cut every sound. */
    public static void restartMusic() {
        for (Jugg j : JUGGS.values()) if (j.loop) playMusic(j);
    }

    public static boolean musicPlaying() {
        for (Jugg j : JUGGS.values()) {
            if (j.sound != null && Minecraft.getInstance().getSoundManager().isActive(j.sound)) return true;
        }
        return false;
    }

    public static void tick() {
        boolean anyMusic = false;
        for (Jugg j : JUGGS.values()) {
            float target = Mth.clamp(j.hp / j.max, 0, 1);
            j.prevShown = j.shown;
            j.prevChip = j.chip;
            j.shown += (target - j.shown) * 0.45f;
            if (j.chip > j.shown) j.chip = Math.max(j.shown, j.chip - 0.012f);
            else j.chip = j.shown;
            if (j.sound != null && Minecraft.getInstance().getSoundManager().isActive(j.sound)) anyMusic = true;
        }
        if (anyMusic) Minecraft.getInstance().getMusicManager().stopPlaying(); // no vanilla music over the boss music
    }

    // ------------------------------------------------------------------ HUD

    public static void render(GuiGraphics g, int screenW, float partial) {
        if (JUGGS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        int barW = Math.min(220, screenW - 90);
        int y = 4 + vanillaBossBars() * 19;
        for (Map.Entry<UUID, Jugg> en : JUGGS.entrySet()) {
            Jugg j = en.getValue();
            int x = (screenW - (32 + barW)) / 2;
            float frac = Mth.lerp(partial, j.prevShown, j.shown);
            float chip = Mth.lerp(partial, j.prevChip, j.chip);
            UUID id = en.getKey();
            drawBar(g, mc.font, x, y, barW, j.display, j.color, frac, chip, j.hp, j.max, (gg, ix, iy, s) -> {
                if (j.iconMode == 1) face(gg, id, ix, iy, s);
                else if (j.iconMode == 2 && j.icon != null) gg.blit(j.icon, ix, iy, s, s, 0, 0, 64, 64, 64, 64);
            });
            y += 38;
        }
    }

    public static void face(GuiGraphics g, UUID id, int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
        if (info != null) PlayerFaceRenderer.draw(g, info.getSkinLocation(), x, y, size);
    }

    /** The bar from the sketch: a square icon box with a long bar coming off its right side. */
    public static void drawBar(GuiGraphics g, Font font, int x, int y, int barW, String name, int color, float frac,
                               float chip, float hp, float max, IconDrawer icon) {
        int box = 32;
        int bx = x + box - 1, by = y + 10, bh = 14;
        // bar frame + background
        g.fill(bx, by - 2, bx + barW + 2, by + bh + 2, 0xFF0A0A0A);
        g.fill(bx, by, bx + barW, by + bh, 0xFF2A2A2A);
        int fw = (int) (barW * Mth.clamp(frac, 0, 1));
        int cw = (int) (barW * Mth.clamp(chip, 0, 1));
        if (cw > fw) g.fill(bx + fw, by, bx + cw, by + bh, 0xFFF2F2F2);          // damage just taken
        if (fw > 0) {
            int c = 0xFF000000 | color;
            g.fill(bx, by, bx + fw, by + bh, c);
            g.fill(bx, by, bx + fw, by + 4, 0x40FFFFFF);                           // shine
            g.fill(bx, by + bh - 3, bx + fw, by + bh, 0x40000000);                 // shade
        }
        // icon box (drawn after so it overlaps the bar's start, like the sketch)
        g.fill(x - 2, y - 2, x + box + 2, y + box + 2, 0xFF0A0A0A);
        g.fill(x, y, x + box, y + box, 0xFF1C1C1C);
        icon.draw(g, x + 2, y + 2, box - 4);
        g.fill(x, y, x + box, y + 1, 0x60FFFFFF);
        // name above the bar, HP inside it
        g.drawString(font, name, bx + 4, y, 0xFFFFFFFF, true);
        String hpText = Math.round(Math.max(0, hp)) + " / " + Math.round(max);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(bx + barW - 3, by + 4, 0);
        pose.scale(0.75f, 0.75f, 1f);
        g.drawString(font, hpText, -font.width(hpText), 0, 0xFFFFFFFF, true);
        pose.popPose();
    }

    private static Field bossMap;

    private static int vanillaBossBars() {
        try {
            Object overlay = Minecraft.getInstance().gui.getBossOverlay();
            if (bossMap == null) {
                for (Field f : overlay.getClass().getDeclaredFields()) {
                    if (Map.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        bossMap = f;
                        break;
                    }
                }
            }
            return bossMap == null ? 0 : Math.min(4, ((Map<?, ?>) bossMap.get(overlay)).size());
        } catch (Exception e) {
            return 0;
        }
    }
}

package com.example.utilitypack.client;

import com.example.utilitypack.core.Cine;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.Arrays;
import java.util.List;

/**
 * Jarona cinematics on this client:
 * - FINISHER: every sound cut, black screen, the finisher sfx.
 * - QTE: the Last Jarona counter bar (press jump when the marker is in the box).
 * - DIALOGUE: fade to white, then Deltarune-style text boxes on black, typed out in Big Shot.
 * - OMEGA_SUB: "Omega [name]!!!" in rainbow Big Shot while the shout plays.
 * While any of the first three run, your own player is held still.
 */
public final class Cinematics {
    private enum Mode { NONE, FINISHER, QTE, DIALOGUE, HUSH }

    private static Mode mode = Mode.NONE;
    private static int age;
    private static List<String> lines = List.of();
    private static boolean qteSent;
    private static int qteResultAge = -1;
    private static boolean qteSuccess;

    private static net.minecraft.client.resources.sounds.SoundInstance clashLoop;

    private static void startClash() {
        Minecraft mc = Minecraft.getInstance();
        stopClash();
        clashLoop = new SimpleSoundInstance(ModSounds.LAST_JARONA_CLASH_LOOP.getId(), net.minecraft.sounds.SoundSource.MASTER,
                1.0f, 1.0f, net.minecraft.util.RandomSource.create(), true, 0,
                net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(clashLoop);
    }

    private static void stopClash() {
        if (clashLoop != null) Minecraft.getInstance().getSoundManager().stop(clashLoop);
        clashLoop = null;
    }

    private static String sub;
    private static int subAge, subTicks;

    private Cinematics() {}

    public static boolean active() {
        return mode != Mode.NONE;
    }

    /** Finisher: only its own sound. Last Jarona (clash, dialogue): only this mod's sounds. */
    public static boolean blocksSound(ResourceLocation id) {
        return switch (mode) {
            case FINISHER -> !id.equals(ModSounds.JARONA_FINISHER.getId());
            case QTE, DIALOGUE, HUSH -> !id.getNamespace().equals(com.example.utilitypack.UtilityPack.MODID);
            default -> false;
        };
    }

    public static void packet(Net.CineFx m) {
        Minecraft mc = Minecraft.getInstance();
        switch (m.type()) {
            case Net.CineFx.FINISHER -> {
                mode = Mode.FINISHER;
                age = 0;
                mc.getSoundManager().stop(); // every sound, music included
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.JARONA_FINISHER.get(), 1.0f, 1.0f));
            }
            case Net.CineFx.HUSH -> {
                mode = Mode.HUSH;
                age = 0;
                mc.getSoundManager().stop();
                startClash();
            }
            case Net.CineFx.QTE -> {
                mc.getSoundManager().stop();
                startClash();
                mode = Mode.QTE;
                age = 0;
                qteSent = false;
                qteResultAge = -1;
                while (mc.options.keyJump.consumeClick()) { } // ignore presses from before the prompt
            }
            case Net.CineFx.DIALOGUE -> {
                stopClash();
                mode = Mode.DIALOGUE;
                age = 0;
                lines = Arrays.asList(m.text().split("\n"));
            }
            case Net.CineFx.OMEGA_SUB -> {
                sub = "Omega " + m.text() + "!!!";
                subAge = 0;
                subTicks = Math.max(20, m.ticks());
            }
            default -> {
                stopClash();
                boolean wasActive = mode != Mode.NONE;
                mode = Mode.NONE;
                lines = List.of();
                if (wasActive) {
                    MusicClient.restart();
                    JuggernautClient.restartMusic();
                    // the finisher cut everything: bring back the long-running sounds
                    OmegaClient.restartSounds();
                    for (int id : ClientTimeSlow.owners()) SandevistanLoop.start(id);
                }
            }
        }
    }

    public static void tick() {
        if (sub != null && ++subAge > subTicks) sub = null;
        if (mode == Mode.NONE) return;
        age++;
        if (mode == Mode.QTE && !qteSent) {
            Minecraft mc = Minecraft.getInstance();
            boolean pressed = false;
            while (mc.options.keyJump.consumeClick()) pressed = true;
            if (pressed || age > Cine.QTE_TICKS + 2) {
                qteSent = true;
                qteSuccess = pressed && Cine.qteHit(age);
                qteResultAge = age;
                Net.CHANNEL.sendToServer(new Net.QteResult(qteSuccess));
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void render(GuiGraphics g, int w, int h, float partial) {
        renderSub(g, w, h, partial);
        switch (mode) {
            case FINISHER -> g.fill(0, 0, w, h, 0xFF000000);
            case QTE -> renderQte(g, w, h, partial);
            case DIALOGUE -> renderDialogue(g, w, h, partial);
            default -> { }
        }
    }

    private static void renderSub(GuiGraphics g, int w, int h, float partial) {
        if (sub == null) return;
        Minecraft mc = Minecraft.getInstance();
        float t = subAge + partial;
        float in = Math.min(1f, t / 6f);
        float out = Math.min(1f, (subTicks - t) / 10f);
        float scale = 2.2f * (1.25f - 0.25f * in);
        MutableComponent text = Fonts.rainbow(sub, t * 0.03f);
        int tw = mc.font.width(text);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(w / 2f, h * 0.70f, 400);
        pose.scale(scale, scale, 1f);
        int a = Math.max(4, (int) (Math.min(in, out) * 255));
        // dark outline for readability, then the rainbow text
        MutableComponent shadow = Fonts.bigShot(sub, 0x000000);
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
            if (dx != 0 || dy != 0) g.drawString(mc.font, shadow, -tw / 2 + dx, dy, (a << 24), false);
        }
        g.drawString(mc.font, text, -tw / 2, 0, (a << 24) | 0xFFFFFF, false);
        pose.popPose();
    }

    private static void renderQte(GuiGraphics g, int w, int h, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        g.fill(0, 0, w, h, 0x66000000);
        int bw = Math.min(260, w - 40), bh = 14;
        int x0 = (w - bw) / 2, y0 = (int) (h * 0.62f);
        // frame
        g.fill(x0 - 3, y0 - 3, x0 + bw + 3, y0 + bh + 3, 0xFFFFFFFF);
        g.fill(x0 - 1, y0 - 1, x0 + bw + 1, y0 + bh + 1, 0xFF000000);
        // target box (orange, like the dash SOUL)
        int zx0 = x0 + (int) (bw * Cine.QTE_ZONE_START), zx1 = x0 + (int) (bw * Cine.QTE_ZONE_END);
        g.fill(zx0, y0, zx1, y0 + bh, 0xFFFF8A1E);
        // marker
        float t = qteSent ? qteResultAge : age + partial;
        int mx = x0 + (int) (bw * Cine.qtePos(t));
        g.fill(mx - 1, y0 - 5, mx + 2, y0 + bh + 5, 0xFFFFFFFF);

        String label = !qteSent ? "COUNTER! [" + mc.options.keyJump.getTranslatedKeyMessage().getString() + "]"
                : (qteSuccess ? "!!!" : "...");
        MutableComponent c = Fonts.bigShot(label, qteSent && qteSuccess ? 0xFFD23C : 0xFFFFFF);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(w / 2f, y0 - 30, 0);
        pose.scale(1.6f, 1.6f, 1f);
        g.drawString(font, c, -font.width(c) / 2, 0, 0xFFFFFFFF, false);
        pose.popPose();
    }

    private static void renderDialogue(GuiGraphics g, int w, int h, float partial) {
        float t = age + partial;
        if (t < Cine.WHITE_FADE) {
            int a = (int) (Math.min(1f, t / Cine.WHITE_FADE) * 255);
            g.fill(0, 0, w, h, (a << 24) | 0xFFFFFF);
            return;
        }
        g.fill(0, 0, w, h, 0xFF000000);
        float lt = t - Cine.WHITE_FADE - Cine.BLACK_GAP;
        if (lt < 0) return;
        String line = null;
        float into = 0;
        for (String l : lines) {
            int d = Cine.lineTicks(l);
            if (lt < d) {
                line = l;
                into = lt;
                break;
            }
            lt -= d;
        }
        if (line == null) return;
        drawBox(g, w, h, line, (int) Math.floor(into * Cine.CHARS_PER_TICK));
    }

    /** A Deltarune text box: black, thick white border, "* " and typed-out text. */
    private static void drawBox(GuiGraphics g, int w, int h, String line, int shown) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float scale = 1.5f;
        int bw = Math.min(w - 20, 360), bh = 74;
        int x0 = (w - bw) / 2, y0 = h - bh - 14;
        g.fill(x0 - 4, y0 - 4, x0 + bw + 4, y0 + bh + 4, 0xFFFFFFFF);
        g.fill(x0, y0, x0 + bw, y0 + bh, 0xFF000000);

        String typed = line.substring(0, Math.min(line.length(), Math.max(0, shown)));
        int textW = (int) ((bw - 34) / scale);
        List<FormattedCharSequence> wrapped = font.split(Fonts.bigShot(typed, 0xFFFFFF), textW);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x0 + 10, y0 + 10, 0);
        pose.scale(scale, scale, 1f);
        g.drawString(font, Fonts.bigShot("*", 0xFFFFFF), 0, 0, 0xFFFFFFFF, false);
        int y = 0;
        for (FormattedCharSequence seq : wrapped) {
            g.drawString(font, seq, 12, y, 0xFFFFFFFF, false);
            y += 13;
        }
        pose.popPose();
    }

    public static void reset() {
        stopClash();
        mode = Mode.NONE;
        lines = List.of();
        sub = null;
    }
}

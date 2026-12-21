package com.example.utilitypack.client;

import com.example.utilitypack.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * The party on your screen: everyone else's health, armor and hunger stacked on the far right,
 * plus little Deltarune-style text boxes above the hotbar ("* Susie joined your party.").
 */
public final class PartyClient {
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
    /** Outline colours, one per member, like the Deltarune party (Kris, Susie, Ralsei, Noelle...). */
    private static final int[] COLORS = {0xFF00C2FF, 0xFFEA79C8, 0xFF5DD36B, 0xFFFFD84A, 0xFFFF8A3D, 0xFFB57BFF};

    private static String party = "";
    private static UUID leader;
    private static boolean hud = true;
    private static List<Net.PartyState.Member> members = List.of();

    private static final Deque<String> QUEUE = new ArrayDeque<>();
    private static String box;
    private static int boxAge;

    private PartyClient() {}

    public static void state(Net.PartyState m) {
        party = m.name();
        try {
            leader = m.leader().isEmpty() ? null : UUID.fromString(m.leader());
        } catch (IllegalArgumentException e) {
            leader = null;
        }
        hud = m.hud();
        members = m.members();
    }

    public static void openMenu(Net.PartyList m) {
        Minecraft.getInstance().setScreen(new PartyMenuScreen(m));
    }

    public static void textBox(String text) {
        if (QUEUE.size() < 8) QUEUE.add(text);
    }

    public static void reset() {
        party = "";
        members = List.of();
        QUEUE.clear();
        box = null;
    }

    private static int typed() {
        return box == null ? 0 : Math.min(box.length(), boxAge * 2);
    }

    public static void tick() {
        if (box == null) {
            if (QUEUE.isEmpty()) return;
            box = QUEUE.poll();
            boxAge = 0;
        }
        int before = typed();
        boxAge++;
        int after = typed();
        Minecraft mc = Minecraft.getInstance();
        if (after > before && after < box.length() && mc.player != null && boxAge % 2 == 0 && box.charAt(after - 1) != ' ')
            mc.player.playSound(SoundEvents.NOTE_BLOCK_HAT.get(), 0.25f, 1.9f);
        int done = (box.length() + 1) / 2;
        if (boxAge > done + 70) box = null;
    }

    public static void renderHud(GuiGraphics g, int w, int h, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        if (hud && !party.isEmpty()) bars(g, mc, w);
        if (box != null) textBox(g, mc, w, h, partial);
    }

    private static void bars(GuiGraphics g, Minecraft mc, int w) {
        int x = w - 104, y = 34, i = 0;
        for (Net.PartyState.Member m : members) {
            int color = COLORS[i++ % COLORS.length];
            if (m.id().equals(mc.player.getUUID())) continue; // you can already see your own
            int dim = m.online() ? 0xFF : 0x70;
            g.fill(x, y, x + 100, y + 42, 0xC0000000);
            outline(g, x, y, 100, 42, m.online() ? color : 0xFF555555);
            String name = (m.id().equals(leader) ? "\u2605 " : "") + m.name();
            g.drawString(mc.font, name, x + 4, y + 3, m.online() ? 0xFFFFFFFF : 0xFF888888, true);
            if (!m.online()) {
                g.drawString(mc.font, "offline", x + 4, y + 17, 0xFF777777, false);
            } else {
                float max = Math.max(1, m.maxHp());
                row(g, mc, x + 4, y + 13, 52, 0, m.hp() / max, 0xFFE02020, Mth.ceil(m.hp()) + "/" + Mth.ceil(max), m.absorb() / max);
                row(g, mc, x + 4, y + 22, 34, 9, m.armor() / 20f, 0xFFB8C4D0, String.valueOf(m.armor()), 0);
                row(g, mc, x + 4, y + 31, 52, 27, m.food() / 20f, 0xFFD98A2B, String.valueOf(m.food()), 0);
            }
            y += 46;
            if (y > mc.getWindow().getGuiScaledHeight() - 60) break;
        }
    }

    private static void row(GuiGraphics g, Minecraft mc, int x, int y, int u, int v, float frac, int col, String label, float extra) {
        g.blit(ICONS, x, y - 1, u, v, 9, 9);
        int bx = x + 12, bw = 58;
        g.fill(bx, y + 1, bx + bw, y + 6, 0xFF202020);
        g.fill(bx, y + 1, bx + (int) (bw * Mth.clamp(frac, 0, 1)), y + 6, col);
        if (extra > 0) g.fill(bx, y + 1, bx + (int) (bw * Mth.clamp(extra, 0, 1)), y + 3, 0xFFFFD700);
        g.pose().pushPose();
        g.pose().translate(bx + bw + 3, y + 1.5f, 0);
        g.pose().scale(0.6f, 0.6f, 1);
        g.drawString(mc.font, label, 0, 0, 0xFFE0E0E0, false);
        g.pose().popPose();
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    /** "* text" in a black box with a white frame, sitting just above the hotbar. */
    private static void textBox(GuiGraphics g, Minecraft mc, int w, int h, float partial) {
        String shown = "* " + box.substring(0, typed());
        int bw = Math.min(w - 20, Math.max(180, mc.font.width("* " + box) + 20));
        int bh = 26;
        int x = (w - bw) / 2, y = h - 62 - bh;
        int done = (box.length() + 1) / 2;
        float fade = Mth.clamp((done + 70 - boxAge - partial) / 10f, 0, 1);
        int a = (int) (fade * 255);
        if (a < 5) return;
        g.fill(x, y, x + bw, y + bh, (a << 24));
        int white = (a << 24) | 0xFFFFFF;
        g.fill(x, y, x + bw, y + 2, white);
        g.fill(x, y + bh - 2, x + bw, y + bh, white);
        g.fill(x, y, x + 2, y + bh, white);
        g.fill(x + bw - 2, y, x + bw, y + bh, white);
        g.drawString(mc.font, shown, x + 9, y + 9, white, false);
    }
}

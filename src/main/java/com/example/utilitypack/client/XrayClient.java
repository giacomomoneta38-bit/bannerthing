package com.example.utilitypack.client;

import com.example.utilitypack.item.XrayGogglesItem;
import com.example.utilitypack.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** X-Ray Goggles on your head: outlines through walls, a green night-vision overlay and the battery. */
public final class XrayClient {
    private static final double RANGE = 48;

    private XrayClient() {}

    private static ItemStack goggles() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return ItemStack.EMPTY;
        ItemStack s = mc.player.getItemBySlot(EquipmentSlot.HEAD);
        return s.is(ModItems.XRAY_GOGGLES.get()) ? s : ItemStack.EMPTY;
    }

    public static boolean active() {
        ItemStack s = goggles();
        return !s.isEmpty() && XrayGogglesItem.active(s);
    }

    public static boolean sees(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e instanceof LivingEntity && e != mc.player && active() && e.distanceToSqr(mc.player) <= RANGE * RANGE;
    }

    public static void render(GuiGraphics g, int w, int h, float partial) {
        ItemStack s = goggles();
        if (s.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        boolean on = XrayGogglesItem.active(s);
        int pct = s.hasTag() && s.getTag().contains("Pct") ? s.getTag().getInt("Pct") : 100;
        if (on) {
            long t = mc.level == null ? 0 : mc.level.getGameTime();
            g.fill(0, 0, w, h, 0x2A10FF50);                            // green tint
            for (int y = (int) (t % 4); y < h; y += 4) g.fill(0, y, w, y + 1, 0x14000000); // scanlines
            int sweep = (int) ((t * 3 + partial * 3) % (h + 40)) - 20;   // a slow bright sweep
            g.fill(0, sweep, w, sweep + 2, 0x2840FF90);
            // goggle frame: dark rounded vignette at the edges
            for (int i = 0; i < 14; i++) {
                int a = (int) (110 * (1 - i / 14f)) << 24;
                g.fill(0, i, w, i + 1, a);
                g.fill(0, h - i - 1, w, h - i, a);
                g.fill(i, 0, i + 1, h, a);
                g.fill(w - i - 1, 0, w - i, h, a);
            }
            g.drawString(mc.font, "X-RAY", 8, 8, 0xFF60FF90, false);
        }
        // battery bar (top right)
        int bw = 50, bx = w - bw - 10, by = 8;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF0A0A0A);
        int fill = (int) (bw * pct / 100f);
        int col = XrayGogglesItem.flat(s) ? 0xFFE04040 : (pct < 25 ? 0xFFFFB030 : 0xFF50FF80);
        g.fill(bx, by, bx + fill, by + 6, col);
        g.fill(bx + bw + 1, by + 1, bx + bw + 3, by + 5, 0xFF0A0A0A);
        String label = XrayGogglesItem.flat(s) ? "RECHARGING " + pct + "%" : pct + "%";
        g.drawString(mc.font, label, bx - mc.font.width(label) - 4, by - 1, col, false);
    }
}

package com.example.utilitypack.client;

import com.example.utilitypack.gravity.GravityDisrupterBlockEntity;
import com.example.utilitypack.gravity.GravityDisrupterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Fuel slot, how much burn is left, and the big on/off switch. */
public class GravityDisrupterScreen extends AbstractContainerScreen<GravityDisrupterMenu> {
    private Button toggle;

    public GravityDisrupterScreen(GravityDisrupterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        toggle = addRenderableWidget(Button.builder(Component.literal("Turn on"), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
        }).bounds(leftPos + 106, topPos + 44, 60, 20).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        toggle.setMessage(Component.literal(menu.enabled() ? "Turn off" : "Turn on"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1C1426);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF2A1E3A);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + 2, 0xFF6D4C9E);
        // the fuel slot
        slot(g, x + 79, y + 46);
        // the player's inventory
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) slot(g, x + 7 + c * 18, y + 83 + r * 18);
        for (int c = 0; c < 9; c++) slot(g, x + 7 + c * 18, y + 141);
        // burn left (a purple flame bar above the slot)
        int total = Math.max(1, menu.burnTotal());
        int h = menu.burn() > 0 ? Math.max(1, 14 * menu.burn() / total) : 0;
        g.fill(x + 81, y + 24, x + 95, y + 38, 0xFF140E1C);
        if (h > 0) g.fill(x + 81, y + 38 - h, x + 95, y + 38, menu.enabled() ? 0xFFB05CFF : 0xFF6A4A8A);
        // status light
        boolean on = menu.enabled() && menu.burn() > 0;
        g.fill(x + 20, y + 44, x + 30, y + 54, on ? 0xFFC77DFF : menu.enabled() ? 0xFF7A3A3A : 0xFF3A3346);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0xFFE6D6FF, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFB8A8D0, false);
        boolean on = menu.enabled() && menu.burn() > 0;
        String status = on ? "Active" : menu.enabled() ? "No fuel" : "Off";
        g.drawString(font, status, 34, 45, on ? 0xFFD9B8FF : 0xFF9A8AB0, false);
        g.drawString(font, "Range " + GravityDisrupterBlockEntity.RADIUS, 8, 62, 0xFF8A7AA0, false);
    }

    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF120C18);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF3C2E50);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}

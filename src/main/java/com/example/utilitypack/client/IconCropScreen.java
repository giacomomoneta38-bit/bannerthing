package com.example.utilitypack.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Juggernaut icon editor (like the banner editor): drag to move the picture, scroll to zoom, and
 * the square shows exactly what ends up in the icon. Same maths as the server's render.
 */
public class IconCropScreen extends Screen {
    private final JuggernautScreen parent;
    private int frame, fx, fy;
    private boolean dragging;

    IconCropScreen(JuggernautScreen parent) {
        super(Component.literal("Icon editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        frame = Math.max(64, Math.min(height - 96, 200));
        fx = (width - frame) / 2;
        fy = 30;
        int by = fy + frame + 10, bw = 60;
        int x = width / 2 - (bw * 4 + 12) / 2;
        addRenderableWidget(Button.builder(Component.literal("Fit"), b -> { parent.zoom = 1; parent.cx = parent.cy = 0.5; })
                .bounds(x, by, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Fill"), b -> {
            parent.zoom = Math.max(parent.imgW, parent.imgH) / (double) Math.min(parent.imgW, parent.imgH);
            parent.cx = parent.cy = 0.5;
        }).bounds(x + bw + 4, by, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Zoom -"), b -> zoomBy(1 / 1.25)).bounds(x + (bw + 4) * 2, by, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Zoom +"), b -> zoomBy(1.25)).bounds(x + (bw + 4) * 3, by, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width / 2 - 50, by + 24, 100, 20).build());
    }

    private void zoomBy(double f) {
        parent.zoom = Mth.clamp(parent.zoom * f, 0.05, 16);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** Draws the image as it will appear in a size x size icon at (x, y). */
    static void drawCropped(GuiGraphics g, JuggernautScreen s, int x, int y, int size) {
        if (!s.hasImage) return;
        double fit = size / (double) Math.max(s.imgW, s.imgH);
        double dw = s.imgW * fit * s.zoom, dh = s.imgH * fit * s.zoom;
        int dx = (int) Math.round(x + size / 2.0 - s.cx * dw);
        int dy = (int) Math.round(y + size / 2.0 - s.cy * dh);
        g.enableScissor(x, y, x + size, y + size);
        g.fill(x, y, x + size, y + size, 0xFF101010);
        g.blit(JuggernautScreen.EDIT_TEX, dx, dy, (int) Math.round(dw), (int) Math.round(dh), 0, 0, s.imgW, s.imgH, s.imgW, s.imgH);
        g.disableScissor();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, "Icon editor: drag to move, scroll to zoom", width / 2, 12, 0xFFFFFFFF);
        // the whole picture faintly, then the icon area at full strength
        double fit = frame / (double) Math.max(parent.imgW, parent.imgH);
        double dw = parent.imgW * fit * parent.zoom, dh = parent.imgH * fit * parent.zoom;
        int dx = (int) Math.round(fx + frame / 2.0 - parent.cx * dw);
        int dy = (int) Math.round(fy + frame / 2.0 - parent.cy * dh);
        g.blit(JuggernautScreen.EDIT_TEX, dx, dy, (int) Math.round(dw), (int) Math.round(dh), 0, 0, parent.imgW, parent.imgH, parent.imgW, parent.imgH);
        // dim everything outside the square
        g.fill(0, 0, width, fy, 0xB0000000);
        g.fill(0, fy + frame, width, height, 0xB0000000);
        g.fill(0, fy, fx, fy + frame, 0xB0000000);
        g.fill(fx + frame, fy, width, fy + frame, 0xB0000000);
        drawCropped(g, parent, fx, fy, frame);
        g.fill(fx - 2, fy - 2, fx + frame + 2, fy, 0xFFFFFFFF);
        g.fill(fx - 2, fy + frame, fx + frame + 2, fy + frame + 2, 0xFFFFFFFF);
        g.fill(fx - 2, fy, fx, fy + frame, 0xFFFFFFFF);
        g.fill(fx + frame, fy, fx + frame + 2, fy + frame, 0xFFFFFFFF);
        g.drawString(font, "Zoom " + Math.round(parent.zoom * 100) + "%", fx + frame + 8, fy, 0xFFAAAAAA);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= fx && mx < fx + frame && my >= fy && my < fy + frame) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double ddx, double ddy) {
        if (!dragging) return super.mouseDragged(mx, my, button, ddx, ddy);
        double fit = frame / (double) Math.max(parent.imgW, parent.imgH);
        double dw = parent.imgW * fit * parent.zoom, dh = parent.imgH * fit * parent.zoom;
        parent.cx = Mth.clamp(parent.cx - ddx / dw, 0, 1);
        parent.cy = Mth.clamp(parent.cy - ddy / dh, 0, 1);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        zoomBy(Math.pow(1.1, delta));
        return true;
    }
}
